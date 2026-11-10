package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.auth.domain.testUser
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerContact
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.database.migrate
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class PostgresCustomerRepositoriesTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val customers = PostgresCustomerRepository(database)
    private val installations = PostgresInstallationRepository(database)
    private val now = Instant.parse("2026-11-10T10:00:00Z")
    private val user = testUser().also { PostgresUserRepository(database).create(it, now) }
    private val audit = AuditInfo(now, user.id, now, user.id)

    @AfterTest
    fun closeDataSource() = dataSource.close()

    private fun customer(number: String, name: String, city: String? = null, taxNumber: String? = null, status: CustomerStatus = CustomerStatus.ACTIVE) =
        Customer(
            id = UUID.randomUUID(), number = number, name = name, taxNumber = taxNumber,
            billingAddress = Address("Rua 1", "4000-001", city, "Porto", "Porto"),
            mainContact = MainContact("Rui", "910", "rui@x.pt"),
            additionalContacts = listOf(CustomerContact("Maria", "Contabilidade", "911", "maria@x.pt"), CustomerContact("João")),
            status = status, adminNotes = "Notas", reportEmailConsent = true, dataProcessingConsent = false, audit = audit,
        ).also(customers::create)

    private fun installation(customerId: UUID, name: String) = Installation(
        id = UUID.randomUUID(), customerId = customerId, name = name, address = Address("Rua 2", null, "Gaia", null, null),
        building = "A", block = "1", floor = "2", zone = "Z", latitude = 41.1, longitude = -8.6,
        accessInstructions = "Portaria", siteContactName = "Ana", siteContactPhone = "220",
        periodicity = MaintenancePeriodicity.SEMIANNUAL, plannedMonth = 3, usualTechnicianId = user.id,
        status = InstallationStatus.ACTIVE, technicalNotes = "Notas", audit = audit,
    ).also(installations::create)

    @Test
    fun customers_roundTripWithContactsInOrder() {
        val customer = customer("1042", "Silva")

        assertEquals(customer, customers.findById(customer.id))
        assertEquals(customer, customers.findByNumber("1042"))
        assertNull(customers.findById(UUID.randomUUID()))
    }

    @Test
    fun update_replacesContacts() {
        val customer = customer("1042", "Silva")
        val changed = customer.copy(
            name = "Silva & Filhos",
            additionalContacts = listOf(CustomerContact("Pedro")),
            audit = audit.copy(updatedAt = now.plusSeconds(60)),
        )

        customers.update(changed)

        assertEquals(changed, customers.findById(customer.id))
    }

    @Test
    fun numberIsUniqueIgnoringCase() {
        customer("AB-1", "Silva")

        assertEquals("Silva", customers.findByNumber("ab-1")?.name)
        assertFails { customer("ab-1", "Other") }
    }

    @Test
    fun search_byNameNumberTaxNumberOrCity_withStatusAndPages() {
        val alfa = customer("1", "Alfa Lda", city = "Porto", taxNumber = "123456789")
        customer("2", "beta SA", city = "Lisboa")
        customer("3", "Gama", city = "Braga", status = CustomerStatus.BLOCKED)
        installation(alfa.id, "Sede")
        installation(alfa.id, "Armazém")

        assertEquals(listOf("Alfa Lda", "beta SA", "Gama"), customers.search(null, null, 50, 0).items.map { it.name })
        assertEquals(listOf("beta SA"), customers.search("BETA", null, 50, 0).items.map { it.name })
        assertEquals(listOf("Alfa Lda"), customers.search("3456", null, 50, 0).items.map { it.name })
        assertEquals(listOf("Gama"), customers.search("braga", null, 50, 0).items.map { it.name })
        assertEquals(listOf("Gama"), customers.search(null, CustomerStatus.BLOCKED, 50, 0).items.map { it.name })
        assertEquals(2, customers.search("1", null, 50, 0).items.first { it.id == alfa.id }.installationCount)

        val page = customers.search(null, null, 1, 1)
        assertEquals(listOf("beta SA"), page.items.map { it.name })
        assertEquals(3, page.total)
    }

    @Test
    fun search_treatsWildcardsAndInjectionAsText() {
        customer("1", "Alfa")

        assertEquals(0, customers.search("%", null, 50, 0).total)
        assertEquals(0, customers.search("_", null, 50, 0).total)
        assertEquals(0, customers.search("' OR '1'='1", null, 50, 0).total)
        assertEquals(1, customers.search(null, null, 50, 0).total)
    }

    @Test
    fun installations_roundTripAndListByName() {
        val customer = customer("1", "Alfa")
        val second = installation(customer.id, "Sede")
        val first = installation(customer.id, "armazém")

        assertEquals(second, installations.findById(second.id))
        assertEquals(listOf(first, second), installations.findByCustomer(customer.id))

        val changed = second.copy(name = "Sede Nova", latitude = null, longitude = null, usualTechnicianId = null, status = InstallationStatus.INACTIVE)
        installations.update(changed)
        assertEquals(changed, installations.findById(second.id))
    }
}
