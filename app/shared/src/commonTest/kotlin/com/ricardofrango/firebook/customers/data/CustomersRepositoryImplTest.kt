package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.ContactDto
import com.ricardofrango.firebook.customers.api.CustomerPageResponse
import com.ricardofrango.firebook.customers.api.CustomerRefDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.CustomerSummaryResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.customers.api.TechnicianResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.CustomerDraft
import com.ricardofrango.firebook.customers.domain.InstallationDraft
import com.ricardofrango.firebook.customers.domain.SaveError
import com.ricardofrango.firebook.customers.domain.SaveResult
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class CustomersRepositoryImplTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { error("No response set") }

    private fun repository(): CustomersRepositoryImpl {
        val sessionStore = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return CustomersRepositoryImpl(createHttpClient(AppConfig(Environment.DEV, "http://api.test"), sessionStore, AppSession("app"), engine))
    }

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private val ana = UserRefDto("u1", "Ana")
    private val customerResponse = CustomerResponse(
        id = "c1", number = "1042", name = "Silva", taxNumber = "123456789",
        billingAddress = AddressDto("Rua 1", "4000-001", "Porto", null, null),
        mainContact = MainContactDto("Rui", "910", null), additionalContacts = listOf(ContactDto("Maria", "Contabilidade")),
        status = CustomerStatus.BLOCKED, adminNotes = null, reportEmailConsent = true, dataProcessingConsent = false,
        createdAt = "2026-11-10T10:00:00Z", createdBy = ana, updatedAt = "2026-11-11T10:00:00Z", updatedBy = ana, installations = emptyList(),
    )

    @Test
    fun search_sendsQueryAndStatus() = runTest {
        handler = {
            json(HttpStatusCode.OK, ApiJson.encodeToString(CustomerPageResponse(listOf(CustomerSummaryResponse("c1", "1042", "Silva", null, "Porto", CustomerStatus.ACTIVE, 2)), 1)))
        }

        val page = assertIs<LoadResult.Loaded<*>>(repository().search("silva", CustomerStatus.ACTIVE)).value

        val url = requests.single().url
        assertEquals("/customers", url.encodedPath)
        assertEquals("silva", url.parameters["query"])
        assertEquals("active", url.parameters["status"])
        assertEquals(1L, (page as com.ricardofrango.firebook.customers.domain.CustomerPage).total)
        assertEquals(2, page.items.single().installationCount)
    }

    @Test
    fun customer_mapsTheResponse() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(customerResponse)) }

        val customer = assertIs<LoadResult.Loaded<com.ricardofrango.firebook.customers.domain.Customer>>(repository().customer("c1")).value

        assertEquals(CustomerStatus.BLOCKED, customer.status)
        assertEquals(listOf(Contact("Maria", "Contabilidade")), customer.additionalContacts)
        assertEquals(Instant.parse("2026-11-11T10:00:00Z"), customer.audit.updatedAt)
    }

    @Test
    fun load_failures() = runTest {
        handler = { json(HttpStatusCode.NotFound, ApiJson.encodeToString(ErrorResponse(ErrorCodes.NOT_FOUND, "x"))) }
        assertEquals(LoadResult.NotFound, repository().customer("c1"))
        handler = { throw RuntimeException("offline") }
        assertEquals(LoadResult.NoConnection, repository().installation("i1"))
    }

    @Test
    fun saveCustomer_postsANewOne_andPutsAnExistingOne_withBlankFieldsAsNull() = runTest {
        handler = { json(HttpStatusCode.Created, ApiJson.encodeToString(customerResponse)) }
        val draft = CustomerDraft(number = " 1042 ", name = "Silva", taxNumber = " ", billingAddress = Address(city = "Porto", street = " "), additionalContacts = listOf(Contact(" Maria ")))

        assertIs<SaveResult.Saved<*>>(repository().saveCustomer(null, draft))
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(customerResponse)) }
        assertIs<SaveResult.Saved<*>>(repository().saveCustomer("c1", draft))

        assertEquals(HttpMethod.Post, requests[0].method)
        assertEquals("/customers", requests[0].url.encodedPath)
        assertEquals(HttpMethod.Put, requests[1].method)
        assertEquals("/customers/c1", requests[1].url.encodedPath)
        val body = ApiJson.decodeFromString<CustomerRequest>(requests[0].body.toByteArray().decodeToString())
        assertEquals("1042", body.number)
        assertEquals(null, body.taxNumber)
        assertEquals(AddressDto(city = "Porto"), body.billingAddress)
        assertEquals(listOf(ContactDto("Maria")), body.additionalContacts)
    }

    @Test
    fun save_errorCodes() = runTest {
        val cases = mapOf(
            ErrorCodes.CUSTOMER_NUMBER_IN_USE to SaveError.NUMBER_IN_USE,
            ErrorCodes.INVALID_TAX_NUMBER to SaveError.INVALID_TAX_NUMBER,
            ErrorCodes.INVALID_COORDINATES to SaveError.INVALID_COORDINATES,
            ErrorCodes.INVALID_TECHNICIAN to SaveError.INVALID_TECHNICIAN,
            ErrorCodes.FORBIDDEN to SaveError.UNEXPECTED,
        )
        cases.forEach { (code, expected) ->
            handler = { json(HttpStatusCode.BadRequest, ApiJson.encodeToString(ErrorResponse(code, "x"))) }
            assertEquals(SaveResult.Failed(expected), repository().saveCustomer(null, CustomerDraft(number = "1", name = "A")), code)
        }
        handler = { throw RuntimeException("offline") }
        assertEquals(SaveResult.Failed(SaveError.NO_CONNECTION), repository().saveCustomer(null, CustomerDraft(number = "1", name = "A")))
    }

    @Test
    fun saveInstallation_sendsCoordinates() = runTest {
        val response = InstallationResponse(
            id = "i1", customer = CustomerRefDto("c1", "1042", "Silva", CustomerStatus.BLOCKED), name = "A", address = AddressDto(),
            building = null, block = null, floor = null, zone = null, latitude = 41.1, longitude = -8.6, accessInstructions = null,
            siteContactName = null, siteContactPhone = null, periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 3,
            usualTechnician = UserRefDto("t1", "Bruno"), status = InstallationStatus.ACTIVE, technicalNotes = null,
            createdAt = "2026-11-10T10:00:00Z", createdBy = ana, updatedAt = "2026-11-10T10:00:00Z", updatedBy = ana,
        )
        handler = { json(HttpStatusCode.Created, ApiJson.encodeToString(response)) }

        val saved = assertIs<SaveResult.Saved<com.ricardofrango.firebook.customers.domain.Installation>>(
            repository().saveInstallation("c1", null, InstallationDraft(name = " A ", plannedMonth = 3, usualTechnicianId = "t1"), 41.1 to -8.6),
        ).value

        assertEquals("Silva", saved.customerName)
        assertEquals(CustomerStatus.BLOCKED, saved.customerStatus)
        assertEquals("/customers/c1/installations", requests.single().url.encodedPath)
        val body = ApiJson.decodeFromString<InstallationRequest>(requests.single().body.toByteArray().decodeToString())
        assertEquals("A", body.name)
        assertEquals(41.1, body.latitude)
        assertEquals("t1", body.usualTechnicianId)
    }

    @Test
    fun technicians() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(listOf(
            // An older server sends only the single role
            TechnicianResponse("t1", "Bruno", Role.MAINTENANCE_TECHNICIAN),
            TechnicianResponse("t2", "Rita", Role.COORDINATOR_TECHNICIAN, roles = setOf(Role.TECHNICIAN_IN_CHARGE)),
        ))) }

        val technicians = assertIs<LoadResult.Loaded<List<com.ricardofrango.firebook.customers.domain.Technician>>>(repository().technicians()).value
        assertEquals(listOf("Bruno", "Rita"), technicians.map { it.name })
        assertEquals(listOf(setOf(Role.MAINTENANCE_TECHNICIAN), setOf(Role.TECHNICIAN_IN_CHARGE)), technicians.map { it.roles })
    }
}
