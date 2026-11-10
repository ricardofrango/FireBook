package com.ricardofrango.firebook.planning.data

import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.auth.domain.testUser
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.data.PostgresCustomerRepository
import com.ricardofrango.firebook.customers.data.PostgresInstallationRepository
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.database.migrate
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.data.PostgresExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

class PostgresPlanningRepositoryTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val customers = PostgresCustomerRepository(database)
    private val installations = PostgresInstallationRepository(database)
    private val extinguishers = PostgresExtinguisherRepository(database)
    private val planning = PostgresPlanningRepository(database)
    private val now = Instant.parse("2026-11-10T10:00:00Z")
    private val user = testUser().also { PostgresUserRepository(database).create(it, now) }
    private val audit = AuditInfo(now, user.id, now, user.id)

    @AfterTest
    fun closeDataSource() = dataSource.close()

    private fun customer(number: String, status: CustomerStatus) = Customer(
        id = UUID.randomUUID(), number = number, name = "Cliente $number", taxNumber = null, billingAddress = Address(),
        mainContact = MainContact(null, null, null), additionalContacts = emptyList(), status = status, adminNotes = null,
        reportEmailConsent = false, dataProcessingConsent = false, audit = audit,
    ).also(customers::create)

    private fun installation(customer: Customer, name: String, status: InstallationStatus = InstallationStatus.ACTIVE) = Installation(
        id = UUID.randomUUID(), customerId = customer.id, name = name, address = Address(city = "Porto"),
        building = null, block = null, floor = null, zone = null, latitude = null, longitude = null,
        accessInstructions = null, siteContactName = null, siteContactPhone = null,
        periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 9, usualTechnicianId = user.id,
        status = status, technicalNotes = null, audit = audit, lastMaintenanceOn = LocalDate.parse("2025-09-15"),
    ).also(installations::create)

    private fun extinguisher(installation: Installation, number: String, status: RegistryStatus) = Extinguisher(
        id = UUID.randomUUID(), installationId = installation.id, number = number, registryNumber = null, serialNumber = null, brand = null,
        agent = ExtinguisherAgent.CO2, agentDescription = null, capacity = null, capacityUnit = null, pressureBar = null, tareKg = null,
        nominalChargeKg = null, expectedWeightKg = null, manufacturedOn = null, inServiceOn = null, lastHydraulicTestOn = null, lastChargeOn = null,
        building = null, block = null, floor = null, zone = null, locationDetail = null, notes = null,
        status = status, replacesId = null, replacedById = null, audit = audit,
    ).also(extinguishers::create)

    @Test
    fun plannable_activeInstallationsOfCustomersThatAreNotInactive_withActiveExtinguishers() {
        val active = customer("1", CustomerStatus.ACTIVE)
        val blocked = customer("2", CustomerStatus.BLOCKED)
        val gone = customer("3", CustomerStatus.INACTIVE)
        val warehouse = installation(active, "Armazém")
        installation(active, "Fechada", InstallationStatus.INACTIVE)
        installation(blocked, "Padaria")
        installation(gone, "Antiga")
        extinguisher(warehouse, "1", RegistryStatus.ACTIVE)
        extinguisher(warehouse, "2", RegistryStatus.ACTIVE)
        extinguisher(warehouse, "3", RegistryStatus.REMOVED)

        val plannable = planning.plannable().associateBy { it.installation.name }

        assertEquals(setOf("Armazém", "Padaria"), plannable.keys)
        assertEquals(2, plannable.getValue("Armazém").activeExtinguishers)
        assertEquals(0, plannable.getValue("Padaria").activeExtinguishers)
        assertEquals(CustomerStatus.BLOCKED, plannable.getValue("Padaria").customerStatus)
        assertEquals("1", plannable.getValue("Armazém").customerNumber)
        assertEquals(LocalDate.parse("2025-09-15"), plannable.getValue("Armazém").installation.lastMaintenanceOn)
        assertEquals(listOf("1", "2"), extinguishers.findActive().map { it.number }.sorted())
    }
}
