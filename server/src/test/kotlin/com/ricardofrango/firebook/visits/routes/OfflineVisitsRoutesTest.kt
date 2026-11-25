package com.ricardofrango.firebook.visits.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.*

/** Visit writes from the Android app's outbox: device IDs and dates, repeats that change nothing, and version checks. */
class OfflineVisitsRoutesTest {

    private class Fixture(val client: HttpClient, val admin: String, val technician: String, val installationId: String, val extinguisherIds: List<String>, val workshopId: String)

    private fun offlineTest(block: suspend Fixture.() -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf("firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL, "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD),
            )
        }
        application { module() }
        startApplication()
        val client = createClient { install(ContentNegotiation) { json() } }
        val admin = client.token()
        val technician = client.userToken(admin)
        val (installationId, ids) = client.setUp(admin)
        val workshopId = client.get("/installations/$installationId/visit-preparation") { bearerAuth(technician) }
            .body<VisitPreparationResponse>().workshops.first().id
        Fixture(client, admin, technician, installationId, ids, workshopId).block()
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.body<AuthResponse>().accessToken

    private suspend fun HttpClient.userToken(admin: String): String {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, "Ana Mendes", Role.MAINTENANCE_TECHNICIAN))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return token(email, "user-password-123")
    }

    /** An installation with two extinguishers. */
    private suspend fun HttpClient.setUp(admin: String): Pair<String, List<String>> {
        val customer = post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Padaria Sol Nascente", mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }.body<CustomerResponse>()
        val installation = post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = "Padaria — Forno", address = AddressDto(city = "Lisboa")))
        }.body<InstallationResponse>().id
        suspend fun extinguisher(number: String, serial: String) = post("/installations/$installation/extinguishers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(
                ExtinguisherRequest(
                    number = number, serialNumber = serial, agent = ExtinguisherAgent.POWDER_ABC, capacity = 6.0, capacityUnit = CapacityUnit.KG,
                    manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12", lastChargeOn = "2025-01-01",
                ),
            )
        }.body<ExtinguisherResponse>().id
        return installation to listOf(extinguisher("01", "SN-1"), extinguisher("02", "SN-2"))
    }

    private suspend fun Fixture.open(visitId: String? = null, visitDate: String? = null) = client.post("/installations/$installationId/visits") {
        bearerAuth(technician)
        contentType(ContentType.Application.Json)
        setBody(OpenVisitRequest(workshopId, contactsConfirmed = true, visitId = visitId, visitDate = visitDate))
    }

    private suspend fun Fixture.save(visitId: String, extinguisherId: String, record: VisitRecordDto, version: Int? = null) =
        client.put("/visits/$visitId/extinguishers/$extinguisherId") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            version?.let { header(HttpHeaders.IfMatch, it.toString()) }
            setBody(record)
        }

    private suspend fun HttpResponse.errorCode() = body<ErrorResponse>().code

    private val lisbonToday get() = LocalDate.now(ZoneId.of("Europe/Lisbon"))

    @Test
    fun open_withClientId_twice_returnsTheSameVisit() = offlineTest {
        val visitId = UUID.randomUUID().toString()
        val first = open(visitId)
        assertEquals(HttpStatusCode.Created, first.status)
        assertEquals(visitId, first.body<VisitResponse>().id)

        val again = open(visitId)
        assertEquals(HttpStatusCode.Created, again.status)
        assertEquals(visitId, again.body<VisitResponse>().id)
        assertEquals(visitId, client.get("/installations/$installationId/visit") { bearerAuth(admin) }.body<VisitResponse>().id)
    }

    @Test
    fun openWithClientId_whenAnotherIsInProgress_conflicts() = offlineTest {
        val online = open().body<VisitResponse>()
        val offline = open(UUID.randomUUID().toString())
        assertEquals(HttpStatusCode.Conflict, offline.status)
        assertEquals(ErrorCodes.VISIT_IN_PROGRESS, offline.errorCode())
        assertEquals(online.id, client.get("/installations/$installationId/visit") { bearerAuth(admin) }.body<VisitResponse>().id)
    }

    @Test
    fun open_keepsTheDateSentByTheDevice() = offlineTest {
        val yesterday = lisbonToday.minusDays(1).toString()
        val visit = open(UUID.randomUUID().toString(), visitDate = yesterday).body<VisitResponse>()
        assertEquals(yesterday, visit.visitDate)
    }

    @Test
    fun open_withAFutureDate_isRefused() = offlineTest {
        val response = open(UUID.randomUUID().toString(), visitDate = lisbonToday.plusDays(1).toString())
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(ErrorCodes.INVALID_REQUEST, response.errorCode())
        assertEquals(HttpStatusCode.NotFound, client.get("/installations/$installationId/visit") { bearerAuth(admin) }.status)
        // A malformed date too
        assertEquals(ErrorCodes.INVALID_REQUEST, open(UUID.randomUUID().toString(), visitDate = "25/11/2026").errorCode())
    }

    @Test
    fun resendingTheSameSave_isANoOp() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val extinguisherId = extinguisherIds[0]
        assertEquals(0, visit.extinguishers.first { it.id == extinguisherId }.version)
        val record = VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE, observations = " Porta fechada ")

        val saved = save(visit.id, extinguisherId, record, version = 0)
        assertEquals(HttpStatusCode.OK, saved.status)
        assertEquals(1, saved.body<VisitResponse>().extinguishers.first { it.id == extinguisherId }.version)

        val resent = save(visit.id, extinguisherId, record, version = 0)
        assertEquals(HttpStatusCode.OK, resent.status)
        val row = resent.body<VisitResponse>().extinguishers.first { it.id == extinguisherId }
        assertEquals(1, row.version)
        assertEquals("Porta fechada", row.record.observations)
    }

    @Test
    fun save_onAStaleVersion_conflicts() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val extinguisherId = extinguisherIds[0]
        save(visit.id, extinguisherId, VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE), version = 0)

        val stale = save(visit.id, extinguisherId, VisitRecordDto(outcome = QuickOutcome.NOT_FOUND), version = 0)
        assertEquals(HttpStatusCode.Conflict, stale.status)
        assertEquals(ErrorCodes.VISIT_CHANGED, stale.errorCode())

        // Without If-Match the save goes through, as before
        val online = save(visit.id, extinguisherId, VisitRecordDto(outcome = QuickOutcome.NOT_FOUND))
        assertEquals(HttpStatusCode.OK, online.status)
        val row = online.body<VisitResponse>().extinguishers.first { it.id == extinguisherId }
        assertEquals(QuickOutcome.NOT_FOUND, row.record.outcome)
        assertEquals(2, row.version)
    }

    @Test
    fun addExtinguisher_withClientId_twice_addsOnce() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val newId = UUID.randomUUID().toString()
        suspend fun add() = client.post("/visits/${visit.id}/extinguishers?extinguisherId=$newId") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(ExtinguisherRequest(number = "03", serialNumber = "SN-3", agent = ExtinguisherAgent.CO2, capacity = 5.0, capacityUnit = CapacityUnit.KG))
        }

        val first = add()
        assertEquals(HttpStatusCode.OK, first.status)
        assertEquals(1, first.body<VisitResponse>().extinguishers.count { it.id == newId })

        val again = add()
        assertEquals(HttpStatusCode.OK, again.status)
        val extinguishers = again.body<VisitResponse>().extinguishers
        assertEquals(3, extinguishers.size)
        assertEquals(1, extinguishers.count { it.id == newId && it.addedOnSite })
    }

    @Test
    fun submit_twice_isAccepted() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        extinguisherIds.forEach { save(visit.id, it, VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)) }
        val signatures = VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")
        suspend fun submit(body: VisitSignaturesDto) = client.post("/visits/${visit.id}/submit") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(body))
        }

        val first = submit(signatures)
        assertEquals(HttpStatusCode.OK, first.status)
        val submittedAt = first.body<VisitResponse>().submittedAt

        val again = submit(signatures)
        assertEquals(HttpStatusCode.OK, again.status)
        val resubmitted = again.body<VisitResponse>()
        assertEquals(VisitStatus.SUBMITTED, resubmitted.status)
        assertEquals(submittedAt, resubmitted.submittedAt)

        val different = submit(signatures.copy(customerName = "Outra Pessoa"))
        assertEquals(HttpStatusCode.Conflict, different.status)
        assertEquals(ErrorCodes.VISIT_NOT_IN_PROGRESS, different.errorCode())
    }

    /** Sends [count] copies of the same request at once, as an outbox retrying before the first answer arrives. */
    private suspend fun <T> atOnce(count: Int = RACE_COPIES, request: suspend () -> T): List<T> =
        coroutineScope { (1..count).map { async(Dispatchers.IO) { request() } }.awaitAll() }

    @Test
    fun identicalSaves_atTheSameTime_allSucceedOnce() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val extinguisherId = extinguisherIds[0]
        val record = VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)

        val responses = atOnce { save(visit.id, extinguisherId, record, version = 0) }
        assertEquals(List(RACE_COPIES) { HttpStatusCode.OK }, responses.map { it.status })
        val row = client.get("/visits/${visit.id}") { bearerAuth(admin) }.body<VisitResponse>().extinguishers.first { it.id == extinguisherId }
        assertEquals(1, row.version)
        assertEquals(QuickOutcome.INACCESSIBLE, row.record.outcome)
    }

    @Test
    fun identicalReplacements_atTheSameTime_replaceOnce() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val (old, new) = extinguisherIds
        val record = VisitRecordDto(outcome = QuickOutcome.REPLACED, replacedById = new)

        val responses = atOnce { save(visit.id, old, record, version = 0) }
        assertEquals(List(RACE_COPIES) { HttpStatusCode.OK }, responses.map { it.status })
        val row = client.get("/visits/${visit.id}") { bearerAuth(admin) }.body<VisitResponse>().extinguishers.first { it.id == old }
        assertEquals(1, row.version)
        val registry = client.get("/extinguishers/$old") { bearerAuth(admin) }.body<ExtinguisherResponse>()
        assertEquals(ExtinguisherStatus.REPLACED, registry.status)
        assertEquals(new, registry.replacedBy?.id)
    }

    @Test
    fun identicalAdds_atTheSameTime_addOnce() = offlineTest {
        val visit = open(UUID.randomUUID().toString()).body<VisitResponse>()
        val newId = UUID.randomUUID().toString()
        val responses = atOnce {
            client.post("/visits/${visit.id}/extinguishers?extinguisherId=$newId") {
                bearerAuth(technician)
                contentType(ContentType.Application.Json)
                setBody(ExtinguisherRequest(number = "03", serialNumber = "SN-3", agent = ExtinguisherAgent.CO2, capacity = 5.0, capacityUnit = CapacityUnit.KG))
            }
        }
        assertEquals(List(RACE_COPIES) { HttpStatusCode.OK }, responses.map { it.status })
        val extinguishers = client.get("/visits/${visit.id}") { bearerAuth(admin) }.body<VisitResponse>().extinguishers
        assertEquals(3, extinguishers.size)
        assertEquals(1, extinguishers.count { it.id == newId })
    }

    private companion object {
        const val RACE_COPIES = 8
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
