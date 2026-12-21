package com.ricardofrango.firebook.extinguishers.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationOptionResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherSummaryResponse
import com.ricardofrango.firebook.extinguishers.api.ReplaceRequest
import com.ricardofrango.firebook.extinguishers.api.StatusReasonRequest
import com.ricardofrango.firebook.extinguishers.api.TransferRequest
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.util.UUID
import kotlin.test.*

class ExtinguishersRoutesTest {

    private fun extinguishersTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf(
                    "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                    "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                ),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.body<AuthResponse>().accessToken

    /** Creates a user with [role] and returns a token for them, after replacing the temporary password. */
    private suspend fun HttpClient.userToken(admin: String, role: Role): String {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, "User", role, nif = "501964843".takeIf { role == Role.TECHNICIAN_IN_CHARGE }))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return token
    }

    /** Creates a customer with two installations and returns their ids. */
    private suspend fun HttpClient.installations(admin: String): Pair<String, String> {
        val customer = post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Armazéns Silva", billingAddress = AddressDto()))
        }.body<CustomerResponse>()
        suspend fun installation(name: String) = post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = name, address = AddressDto(city = "Lisboa")))
        }.body<InstallationResponse>().id
        return installation("Armazém A") to installation("Padaria")
    }

    private suspend fun HttpClient.create(token: String, installationId: String, request: ExtinguisherRequest = extinguisherRequest()) =
        post("/installations/$installationId/extinguishers") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }

    private suspend fun HttpClient.action(token: String, id: String, action: String, body: Any? = null) = post("/extinguishers/$id/$action") {
        bearerAuth(token)
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    private suspend fun HttpClient.list(token: String, installationId: String, parameters: String = "") =
        get("/installations/$installationId/extinguishers$parameters") { bearerAuth(token) }.body<List<ExtinguisherSummaryResponse>>()

    private suspend fun HttpResponse.errorCode() = body<ErrorResponse>().code

    private fun extinguisherRequest(number: String = "07", serialNumber: String? = "SN-447921") = ExtinguisherRequest(
        number = number, serialNumber = serialNumber, brand = "Sintex", agent = ExtinguisherAgent.POWDER_ABC,
        capacity = 6.0, capacityUnit = CapacityUnit.KG, manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12",
        lastChargeOn = "2020-01-01", floor = "0", locationDetail = "À esquerda da porta",
    )

    @Test
    fun extinguisher_createGetEditAndList() = extinguishersTest { client ->
        val admin = client.token()
        val (warehouse, _) = client.installations(admin)

        val created = client.create(admin, warehouse)
        assertEquals(HttpStatusCode.Created, created.status)
        val extinguisher = created.body<ExtinguisherResponse>()
        assertEquals("07", extinguisher.number)
        assertEquals("Armazém A", extinguisher.installation.name)
        assertEquals("Armazéns Silva", extinguisher.installation.customerName)
        assertEquals(ExtinguisherStatus.ACTIVE, extinguisher.status)
        assertEquals("2032-01-12", extinguisher.nextHydraulicTest.date)
        assertEquals("2025-01-01", extinguisher.nextCharge.date)
        assertEquals(DueStatus.OVERDUE, extinguisher.nextCharge.status)
        assertEquals("Administrator", extinguisher.createdBy.name)

        assertEquals(extinguisher, client.get("/extinguishers/${extinguisher.id}") { bearerAuth(admin) }.body<ExtinguisherResponse>())

        val edited = client.put("/extinguishers/${extinguisher.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(extinguisherRequest().copy(capacity = 9.0, notes = "Verificar o manómetro"))
        }.body<ExtinguisherResponse>()
        assertEquals(9.0, edited.capacity)
        assertEquals("Verificar o manómetro", edited.notes)

        assertEquals(listOf("07"), client.list(admin, warehouse).map { it.number })
        assertEquals(DueStatus.OVERDUE, client.list(admin, warehouse).single().nextCharge.status)
        assertTrue(client.list(admin, warehouse, "?query=xyz").isEmpty())
        assertEquals(HttpStatusCode.BadRequest, client.get("/installations/$warehouse/extinguishers?filter=x") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/installations/${UUID.randomUUID()}/extinguishers") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/extinguishers/${UUID.randomUUID()}") { bearerAuth(admin) }.status)
    }

    @Test
    fun extinguisher_errors() = extinguishersTest { client ->
        val admin = client.token()
        val (warehouse, bakery) = client.installations(admin)
        client.create(admin, warehouse)

        val duplicate = client.create(admin, warehouse, extinguisherRequest(serialNumber = null))
        assertEquals(HttpStatusCode.Conflict, duplicate.status)
        assertEquals(ErrorCodes.EXTINGUISHER_NUMBER_IN_USE, duplicate.errorCode())
        assertEquals(ErrorCodes.SERIAL_NUMBER_IN_USE, client.create(admin, bakery, extinguisherRequest()).errorCode())
        assertEquals(ErrorCodes.INVALID_EXTINGUISHER_NUMBER, client.create(admin, warehouse, extinguisherRequest(number = "")).errorCode())
        assertEquals(
            ErrorCodes.INVALID_DATE,
            client.create(admin, warehouse, extinguisherRequest(number = "1", serialNumber = null).copy(manufacturedOn = "2031-03-14")).errorCode(),
        )
        assertEquals(
            ErrorCodes.DATE_BEFORE_MANUFACTURE,
            client.create(admin, warehouse, extinguisherRequest(number = "1", serialNumber = null).copy(lastHydraulicTestOn = "2018-02-10")).errorCode(),
        )
        assertEquals(
            ErrorCodes.MISSING_AGENT_DESCRIPTION,
            client.create(admin, warehouse, extinguisherRequest(number = "1", serialNumber = null).copy(agent = ExtinguisherAgent.OTHER)).errorCode(),
        )
    }

    @Test
    fun statusChanges() = extinguishersTest { client ->
        val admin = client.token()
        val (warehouse, bakery) = client.installations(admin)
        val old = client.create(admin, warehouse).body<ExtinguisherResponse>()
        val new = client.create(admin, warehouse, extinguisherRequest(number = "09", serialNumber = "SN-552103")).body<ExtinguisherResponse>()

        val removed = client.action(admin, old.id, "remove", StatusReasonRequest("Avaria no manómetro")).body<ExtinguisherResponse>()
        assertEquals(ExtinguisherStatus.REMOVED, removed.status)
        assertEquals("Avaria no manómetro", removed.lastEvent?.reason)
        assertEquals(ExtinguisherEventType.REMOVED, removed.lastEvent?.type)
        assertEquals("Administrator", removed.lastEvent?.occurredBy?.name)
        assertEquals("Avaria no manómetro", removed.statusEvent?.reason)
        assertEquals(ExtinguisherStatus.ACTIVE, client.action(admin, old.id, "reactivate").body<ExtinguisherResponse>().status)
        assertEquals(ErrorCodes.INVALID_STATUS_CHANGE, client.action(admin, old.id, "reactivate").errorCode())

        assertEquals(ErrorCodes.MISSING_REASON, client.action(admin, old.id, "scrap", StatusReasonRequest()).errorCode())

        val replaced = client.action(admin, old.id, "replace", ReplaceRequest(new.id)).body<ExtinguisherResponse>()
        assertEquals(ExtinguisherStatus.REPLACED, replaced.status)
        assertEquals("09", replaced.replacedBy?.number)
        assertEquals("09", replaced.lastEvent?.relatedExtinguisher?.number)
        assertEquals("07", client.get("/extinguishers/${new.id}") { bearerAuth(admin) }.body<ExtinguisherResponse>().replaces?.number)
        assertEquals(ErrorCodes.INVALID_REPLACEMENT, client.action(admin, new.id, "replace", ReplaceRequest("not-an-id")).errorCode())

        val transferred = client.action(admin, new.id, "transfer", TransferRequest(bakery)).body<ExtinguisherResponse>()
        assertEquals("Padaria", transferred.installation.name)
        assertEquals("Padaria", transferred.lastEvent?.toInstallation?.name)
        val inWarehouse = client.list(admin, warehouse).associateBy { it.number }
        assertEquals(ExtinguisherStatus.REPLACED, inWarehouse.getValue("07").status)
        assertEquals(ExtinguisherStatus.TRANSFERRED, inWarehouse.getValue("09").status)
        assertEquals("Padaria", inWarehouse.getValue("09").transferredTo?.name)
        assertEquals(listOf("09"), client.list(admin, bakery, "?filter=active").map { it.number })
        assertEquals(ErrorCodes.INVALID_DESTINATION, client.action(admin, new.id, "transfer", TransferRequest(bakery)).errorCode())

        // A removed extinguisher that is then transferred keeps showing why it was removed
        client.action(admin, new.id, "remove", StatusReasonRequest("A aguardar peça"))
        val movedBack = client.action(admin, new.id, "transfer", TransferRequest(warehouse)).body<ExtinguisherResponse>()
        assertEquals(ExtinguisherEventType.TRANSFERRED, movedBack.lastEvent?.type)
        assertEquals("A aguardar peça", movedBack.statusEvent?.reason)

        val scrapped = client.action(admin, new.id, "scrap", StatusReasonRequest("Corrosão no cilindro")).body<ExtinguisherResponse>()
        assertEquals(ExtinguisherStatus.SCRAPPED, scrapped.status)
        assertEquals("Corrosão no cilindro", scrapped.statusEvent?.reason)
    }

    @Test
    fun installationSearch_findsTransferDestinations() = extinguishersTest { client ->
        val admin = client.token()
        val (_, bakery) = client.installations(admin)

        val found = client.get("/installations?query=padaria") { bearerAuth(admin) }.body<List<InstallationOptionResponse>>()
        assertEquals(listOf(bakery), found.map { it.id })
        assertEquals("Armazéns Silva", found.single().customerName)
        assertEquals("Lisboa", found.single().address.city)
        assertEquals(2, client.get("/installations?query=silva") { bearerAuth(admin) }.body<List<InstallationOptionResponse>>().size)
        assertTrue(client.get("/installations") { bearerAuth(admin) }.body<List<InstallationOptionResponse>>().isEmpty())
    }

    @Test
    fun roles_onlyAdministratorsAndCoordinatorsManage() = extinguishersTest { client ->
        val admin = client.token()
        val (warehouse, _) = client.installations(admin)
        val extinguisher = client.create(admin, warehouse).body<ExtinguisherResponse>()

        for (role in listOf(Role.MAINTENANCE_TECHNICIAN, Role.ADMINISTRATIVE)) {
            val token = client.userToken(admin, role)
            assertEquals(listOf("07"), client.list(token, warehouse).map { it.number })
            assertEquals(HttpStatusCode.OK, client.get("/extinguishers/${extinguisher.id}") { bearerAuth(token) }.status)
            assertEquals(HttpStatusCode.Forbidden, client.create(token, warehouse, extinguisherRequest(number = "1", serialNumber = null)).status)
            assertEquals(HttpStatusCode.Forbidden, client.action(token, extinguisher.id, "remove", StatusReasonRequest()).status)
        }

        val coordinator = client.userToken(admin, Role.COORDINATOR_TECHNICIAN)
        assertEquals(HttpStatusCode.Created, client.create(coordinator, warehouse, extinguisherRequest(number = "1", serialNumber = null)).status)
        val inCharge = client.userToken(admin, Role.TECHNICIAN_IN_CHARGE)
        assertEquals(HttpStatusCode.Created, client.create(inCharge, warehouse, extinguisherRequest(number = "2", serialNumber = null)).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/extinguishers/${extinguisher.id}").status)
    }

    @Test
    fun photos_uploadViewReplaceAndDelete() = extinguishersTest { client ->
        val admin = client.token()
        val (warehouse, _) = client.installations(admin)
        val extinguisher = client.create(admin, warehouse).body<ExtinguisherResponse>()
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9)
        suspend fun upload(token: String, bytes: ByteArray, kind: String = "equipment") = client.put("/extinguishers/${extinguisher.id}/photos/$kind") {
            bearerAuth(token)
            contentType(ContentType.Image.JPEG)
            setBody(bytes)
        }

        val uploaded = upload(admin, jpeg)
        assertEquals(HttpStatusCode.OK, uploaded.status)
        val photo = uploaded.body<ExtinguisherResponse>().photos.single()
        assertEquals(PhotoKind.EQUIPMENT, photo.kind)
        assertEquals("image/jpeg", photo.contentType)
        assertEquals("Administrator", photo.uploadedBy.name)

        val image = client.get("/extinguishers/${extinguisher.id}/photos/equipment") { bearerAuth(admin) }
        assertEquals(ContentType.Image.JPEG, image.contentType()?.withoutParameters())
        assertContentEquals(jpeg, image.body<ByteArray>())
        assertEquals("\"${photo.id}\"", image.headers[HttpHeaders.ETag])
        assertTrue(image.headers[HttpHeaders.CacheControl].orEmpty().startsWith("private"))

        // The client's Content-Type does not matter: the bytes are a PNG
        val replaced = upload(admin, png).body<ExtinguisherResponse>().photos.single()
        assertEquals("image/png", replaced.contentType)
        assertNotEquals(photo.id, replaced.id)

        assertEquals(HttpStatusCode.UnsupportedMediaType, upload(admin, "%PDF-1.7".encodeToByteArray()).status)
        assertEquals(ErrorCodes.FILE_TOO_LARGE, upload(admin, jpeg + ByteArray(10 * 1024 * 1024)).errorCode())
        assertEquals(HttpStatusCode.NotFound, upload(admin, jpeg, kind = "roof").status)

        val technician = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN)
        assertEquals(HttpStatusCode.Forbidden, upload(technician, jpeg).status)
        assertEquals(HttpStatusCode.OK, client.get("/extinguishers/${extinguisher.id}/photos/equipment") { bearerAuth(technician) }.status)

        val deleted = client.delete("/extinguishers/${extinguisher.id}/photos/equipment") { bearerAuth(admin) }
        assertTrue(deleted.body<ExtinguisherResponse>().photos.isEmpty())
        assertEquals(HttpStatusCode.NotFound, client.get("/extinguishers/${extinguisher.id}/photos/equipment") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.NotFound, client.delete("/extinguishers/${extinguisher.id}/photos/equipment") { bearerAuth(admin) }.status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
