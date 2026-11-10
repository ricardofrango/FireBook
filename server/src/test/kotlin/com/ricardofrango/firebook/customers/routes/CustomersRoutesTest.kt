package com.ricardofrango.firebook.customers.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.ContactDto
import com.ricardofrango.firebook.customers.api.CustomerPageResponse
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.TechnicianResponse
import com.ricardofrango.firebook.database.TestDatabase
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

class CustomersRoutesTest {

    private fun customersTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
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
    private suspend fun HttpClient.userToken(admin: String, role: Role, name: String = "User"): Pair<String, String> {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, name, role))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return token to created.user.id
    }

    private suspend fun HttpClient.createCustomer(token: String, request: CustomerRequest = customerRequest()) = post("/customers") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(request)
    }

    private suspend fun HttpResponse.errorCode() = body<ErrorResponse>().code

    private fun customerRequest(number: String = "1042", name: String = "Armazéns Silva", taxNumber: String? = "123456789") = CustomerRequest(
        number = number,
        name = name,
        taxNumber = taxNumber,
        billingAddress = AddressDto("Rua das Flores, 10", "4000-123", "Porto", "Porto", "Porto"),
        additionalContacts = listOf(ContactDto("Maria", "Contabilidade", "911", "maria@silva.pt")),
        reportEmailConsent = true,
    )

    @Test
    fun customer_createGetAndEdit() = customersTest { client ->
        val admin = client.token()
        val created = client.createCustomer(admin)
        assertEquals(HttpStatusCode.Created, created.status)
        val customer = created.body<CustomerResponse>()
        assertEquals("1042", customer.number)
        assertEquals("Administrator", customer.createdBy.name)
        assertEquals(listOf(ContactDto("Maria", "Contabilidade", "911", "maria@silva.pt")), customer.additionalContacts)

        assertEquals(customer, client.get("/customers/${customer.id}") { bearerAuth(admin) }.body<CustomerResponse>())

        val edited = client.put("/customers/${customer.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(customerRequest(name = "Silva & Filhos").copy(status = CustomerStatus.BLOCKED, additionalContacts = emptyList()))
        }.body<CustomerResponse>()
        assertEquals("Silva & Filhos", edited.name)
        assertEquals(CustomerStatus.BLOCKED, edited.status)
        assertTrue(edited.additionalContacts.isEmpty())
    }

    @Test
    fun customer_errors() = customersTest { client ->
        val admin = client.token()
        client.createCustomer(admin)

        assertEquals(ErrorCodes.CUSTOMER_NUMBER_IN_USE, client.createCustomer(admin, customerRequest()).errorCode())
        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.createCustomer(admin, customerRequest(number = "2", taxNumber = "123456780")).errorCode())
        assertEquals(ErrorCodes.INVALID_NAME, client.createCustomer(admin, customerRequest(number = "3", name = " ")).errorCode())
        assertEquals(ErrorCodes.INVALID_CUSTOMER_NUMBER, client.createCustomer(admin, customerRequest(number = "")).errorCode())
        assertEquals(HttpStatusCode.NotFound, client.get("/customers/${UUID.randomUUID()}") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/customers/not-a-uuid") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/customers?status=gone") { bearerAuth(admin) }.status)
    }

    @Test
    fun list_searchesAndPages() = customersTest { client ->
        val admin = client.token()
        client.createCustomer(admin, customerRequest(number = "1", name = "Alfa"))
        client.createCustomer(admin, customerRequest(number = "2", name = "Beta"))

        val all = client.get("/customers") { bearerAuth(admin) }.body<CustomerPageResponse>()
        assertEquals(listOf("Alfa", "Beta"), all.items.map { it.name })
        assertEquals(2, all.total)
        assertEquals(listOf("Beta"), client.get("/customers?query=bet") { bearerAuth(admin) }.body<CustomerPageResponse>().items.map { it.name })
        val page = client.get("/customers?limit=1&offset=1") { bearerAuth(admin) }.body<CustomerPageResponse>()
        assertEquals(listOf("Beta"), page.items.map { it.name })
        assertEquals(2, page.total)
    }

    @Test
    fun installations_createGetEditAndShowOnCustomer() = customersTest { client ->
        val admin = client.token()
        val (_, technicianId) = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN, name = "Bruno")
        val customer = client.createCustomer(admin).body<CustomerResponse>()

        val created = client.post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = "Armazém", latitude = 41.1, longitude = -8.6, plannedMonth = 3, usualTechnicianId = technicianId))
        }
        assertEquals(HttpStatusCode.Created, created.status)
        val installation = created.body<InstallationResponse>()
        assertEquals("Bruno", installation.usualTechnician?.name)
        assertEquals(customer.id, installation.customer.id)

        val edited = client.put("/installations/${installation.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = "Armazém Norte", floor = "0", zone = "Cargas", periodicity = MaintenancePeriodicity.SEMIANNUAL))
        }.body<InstallationResponse>()
        assertEquals("Armazém Norte", edited.name)
        assertNull(edited.usualTechnician)
        assertEquals(edited, client.get("/installations/${installation.id}") { bearerAuth(admin) }.body<InstallationResponse>())

        val withInstallation = client.get("/customers/${customer.id}") { bearerAuth(admin) }.body<CustomerResponse>()
        assertEquals(listOf("Armazém Norte"), withInstallation.installations.map { it.name })
        assertEquals(CustomerStatus.ACTIVE, edited.customer.status)
        assertEquals("0" to "Cargas", withInstallation.installations.single().let { it.floor to it.zone })
        assertEquals(1, client.get("/customers") { bearerAuth(admin) }.body<CustomerPageResponse>().items.single().installationCount)
    }

    @Test
    fun installations_errors() = customersTest { client ->
        val admin = client.token()
        val customer = client.createCustomer(admin).body<CustomerResponse>()
        suspend fun create(request: InstallationRequest, customerId: String = customer.id) = client.post("/customers/$customerId/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        assertEquals(ErrorCodes.INVALID_COORDINATES, create(InstallationRequest(name = "A", latitude = 41.0)).errorCode())
        assertEquals(ErrorCodes.INVALID_MONTH, create(InstallationRequest(name = "A", plannedMonth = 0)).errorCode())
        assertEquals(ErrorCodes.INVALID_TECHNICIAN, create(InstallationRequest(name = "A", usualTechnicianId = "nope")).errorCode())
        assertEquals(ErrorCodes.INVALID_TECHNICIAN, create(InstallationRequest(name = "A", usualTechnicianId = UUID.randomUUID().toString())).errorCode())
        assertEquals(HttpStatusCode.NotFound, create(InstallationRequest(name = "A"), customerId = UUID.randomUUID().toString()).status)
    }

    @Test
    fun maintenanceTechnicians_canReadButNotWrite() = customersTest { client ->
        val admin = client.token()
        val customer = client.createCustomer(admin).body<CustomerResponse>()
        val (technician, _) = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN)

        assertEquals(HttpStatusCode.OK, client.get("/customers") { bearerAuth(technician) }.status)
        assertEquals(HttpStatusCode.OK, client.get("/customers/${customer.id}") { bearerAuth(technician) }.status)
        assertEquals(HttpStatusCode.OK, client.get("/technicians") { bearerAuth(technician) }.status)
        val refused = client.createCustomer(technician, customerRequest(number = "9"))
        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertEquals(ErrorCodes.FORBIDDEN, refused.errorCode())
        assertEquals(HttpStatusCode.Forbidden, client.put("/customers/${customer.id}") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(customerRequest())
        }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/customers").status)
    }

    @Test
    fun administrativeAndCoordinators_canWrite() = customersTest { client ->
        val admin = client.token()
        val (administrative, _) = client.userToken(admin, Role.ADMINISTRATIVE)
        val (coordinator, _) = client.userToken(admin, Role.COORDINATOR_TECHNICIAN, name = "Ana")

        assertEquals(HttpStatusCode.Created, client.createCustomer(administrative, customerRequest(number = "1")).status)
        assertEquals(HttpStatusCode.Created, client.createCustomer(coordinator, customerRequest(number = "2")).status)
        assertEquals(listOf("Ana"), client.get("/technicians") { bearerAuth(administrative) }.body<List<TechnicianResponse>>().map { it.name })
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
