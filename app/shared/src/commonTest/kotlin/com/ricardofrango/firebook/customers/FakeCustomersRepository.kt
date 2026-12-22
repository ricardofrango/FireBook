package com.ricardofrango.firebook.customers

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerDraft
import com.ricardofrango.firebook.customers.domain.CustomerPage
import com.ricardofrango.firebook.customers.domain.CustomerSummary
import com.ricardofrango.firebook.customers.domain.CustomersRepository
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDraft
import com.ricardofrango.firebook.customers.domain.SaveResult
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.customers.domain.UserRef
import kotlin.time.Instant

val testAudit = AuditInfo(Instant.parse("2026-11-10T10:00:00Z"), UserRef("u1", "Ana"), Instant.parse("2026-11-10T10:00:00Z"), UserRef("u1", "Ana"))

fun testCustomer(id: String = "c1", name: String = "Armazéns Silva", status: CustomerStatus = CustomerStatus.ACTIVE) = Customer(
    id = id, number = "1042", name = name, taxNumber = "123456789",
    billingAddress = Address("Rua 1", "4000-001", "Porto"), mainContact = Contact("Rui", null, "910", "rui@x.pt"),
    additionalContacts = emptyList(), status = status, adminNotes = null, reportEmailConsent = true, dataProcessingConsent = false,
    audit = testAudit, installations = emptyList(),
)

fun testInstallation(id: String = "i1", technician: UserRef? = null) = Installation(
    id = id, customerId = "c1", customerName = "Armazéns Silva", customerStatus = CustomerStatus.ACTIVE, name = "Armazém A", address = Address("Rua 2"),
    building = "A", block = null, floor = "0", zone = null, latitude = 41.1, longitude = -8.6, accessInstructions = null,
    siteContactName = null, siteContactPhone = null, periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 3,
    usualTechnician = technician, status = InstallationStatus.ACTIVE, technicalNotes = null, audit = testAudit,
)

fun summary(id: String, name: String) = CustomerSummary(id, id, name, null, "Porto", CustomerStatus.ACTIVE, 0)

class FakeCustomersRepository : CustomersRepository {
    var searchResult: LoadResult<CustomerPage> = LoadResult.Loaded(CustomerPage(emptyList(), 0))
    var customerResult: LoadResult<Customer> = LoadResult.Loaded(testCustomer())
    var installationResult: LoadResult<Installation> = LoadResult.Loaded(testInstallation())
    var techniciansResult: LoadResult<List<Technician>> = LoadResult.Loaded(listOf(Technician("t1", "Bruno", setOf(Role.MAINTENANCE_TECHNICIAN))))
    var saveCustomerResult: SaveResult<Customer>? = null
    var saveInstallationResult: SaveResult<Installation>? = null
    val searches = mutableListOf<Pair<String, CustomerStatus?>>()
    val savedCustomers = mutableListOf<Pair<String?, CustomerDraft>>()
    val savedInstallations = mutableListOf<Triple<String?, InstallationDraft, Pair<Double, Double>?>>()

    override suspend fun search(query: String, status: CustomerStatus?): LoadResult<CustomerPage> {
        searches += query to status
        return searchResult
    }

    override suspend fun customer(id: String) = customerResult

    override suspend fun saveCustomer(id: String?, draft: CustomerDraft): SaveResult<Customer> {
        savedCustomers += id to draft
        return saveCustomerResult ?: SaveResult.Saved(testCustomer(id ?: "new", draft.name))
    }

    override suspend fun installation(id: String) = installationResult

    val savedLastMaintenance = mutableListOf<CalendarDate?>()

    override suspend fun saveInstallation(
        customerId: String,
        id: String?,
        draft: InstallationDraft,
        coordinates: Pair<Double, Double>?,
        lastMaintenanceOn: CalendarDate?,
    ): SaveResult<Installation> {
        savedInstallations += Triple(id, draft, coordinates)
        savedLastMaintenance += lastMaintenanceOn
        return saveInstallationResult ?: SaveResult.Saved(testInstallation(id ?: "new"))
    }

    override suspend fun technicians() = techniciansResult
}
