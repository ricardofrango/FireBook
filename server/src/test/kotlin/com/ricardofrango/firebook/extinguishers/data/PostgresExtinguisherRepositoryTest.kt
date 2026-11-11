package com.ricardofrango.firebook.extinguishers.data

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
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.Photo
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherEvent
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import java.time.Instant
import java.time.LocalDate
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.util.UUID
import kotlin.test.*

class PostgresExtinguisherRepositoryTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val installations = PostgresInstallationRepository(database)
    private val customers = PostgresCustomerRepository(database)
    private val extinguishers = PostgresExtinguisherRepository(database)
    private val now = Instant.parse("2026-11-10T10:00:00Z")
    private val user = testUser().also { PostgresUserRepository(database).create(it, now) }
    private val audit = AuditInfo(now, user.id, now, user.id)
    private val customer = Customer(
        id = UUID.randomUUID(), number = "1042", name = "Silva", taxNumber = null,
        billingAddress = Address(null, null, null, null, null), mainContact = MainContact(null, null, null),
        additionalContacts = emptyList(), status = CustomerStatus.ACTIVE, adminNotes = null,
        reportEmailConsent = false, dataProcessingConsent = false, audit = audit,
    ).also(customers::create)
    private val warehouse = installation("Armazém A")
    private val bakery = installation("Padaria")

    @AfterTest
    fun closeDataSource() = dataSource.close()

    private fun installation(name: String, status: InstallationStatus = InstallationStatus.ACTIVE) = Installation(
        id = UUID.randomUUID(), customerId = customer.id, name = name, address = Address("Rua 2", null, "Gaia", null, null),
        building = null, block = null, floor = null, zone = null, latitude = null, longitude = null,
        accessInstructions = null, siteContactName = null, siteContactPhone = null,
        periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = null, usualTechnicianId = null,
        status = status, technicalNotes = null, audit = audit,
    ).also(installations::create)

    private fun extinguisher(number: String, installationId: UUID = warehouse.id, serial: String? = null, status: RegistryStatus = RegistryStatus.ACTIVE) =
        Extinguisher(
            id = UUID.randomUUID(), installationId = installationId, number = number, registryNumber = "EX-1", serialNumber = serial,
            brand = "Sintex", agent = ExtinguisherAgent.CO2, agentDescription = null, capacity = 5.0, capacityUnit = CapacityUnit.KG,
            pressureBar = 12.5, tareKg = 9.8, nominalChargeKg = 5.0, expectedWeightKg = 14.8,
            manufacturedOn = LocalDate.parse("2019-03-14"), inServiceOn = LocalDate.parse("2019-03-20"),
            lastHydraulicTestOn = LocalDate.parse("2022-01-12"), lastChargeOn = null,
            building = "A", block = "2", floor = "0", zone = "Cargas", locationDetail = "Porta", notes = "Manómetro",
            status = status, replacesId = null, replacedById = null, audit = audit,
        ).also(extinguishers::create)

    private fun event(extinguisherId: UUID, type: ExtinguisherEventType, at: Instant, from: UUID? = null, to: UUID? = null) =
        ExtinguisherEvent(UUID.randomUUID(), extinguisherId, type, "Motivo", from, to, null, at, user.id)

    @Test
    fun roundTrip() {
        val extinguisher = extinguisher("07", serial = "SN-1")

        assertEquals(extinguisher, extinguishers.findById(extinguisher.id))
        assertNull(extinguishers.findById(UUID.randomUUID()))
    }

    @Test
    fun findByInstallation_ordersNumbersNumerically() {
        listOf("10", "B", "2", "a").forEach { extinguisher(it) }
        extinguisher("1", installationId = bakery.id)

        assertEquals(listOf("2", "10", "a", "B"), extinguishers.findByInstallation(warehouse.id).map { it.number })
    }

    @Test
    fun uniqueness_numberAmongThoseInServiceAndSerialEverywhere() {
        val first = extinguisher("07", serial = "SN-1")

        assertTrue(extinguishers.numberInUse(warehouse.id, "07", null))
        assertFalse(extinguishers.numberInUse(warehouse.id, "07", first.id))
        assertFalse(extinguishers.numberInUse(bakery.id, "07", null))
        assertTrue(extinguishers.serialNumberInUse("sn-1", null))
        assertFalse(extinguishers.serialNumberInUse("SN-1", first.id))
        // The database refuses duplicates even if a check is skipped
        assertFailsWith<ExposedSQLException> { extinguisher("07") }
        assertFailsWith<ExposedSQLException> { extinguisher("08", installationId = bakery.id, serial = "Sn-1") }

        extinguishers.update(first.copy(status = RegistryStatus.SCRAPPED))
        assertFalse(extinguishers.numberInUse(warehouse.id, "07", null))
        extinguisher("07")
    }

    @Test
    fun saveChange_updatesAndRecordsTheEventTogether() {
        val old = extinguisher("07")
        val new = extinguisher("09")

        extinguishers.saveChange(
            listOf(old.copy(status = RegistryStatus.REPLACED, replacedById = new.id), new.copy(replacesId = old.id)),
            event(old.id, ExtinguisherEventType.REPLACED, now).copy(relatedExtinguisherId = new.id),
        )

        assertEquals(new.id, extinguishers.findById(old.id)!!.replacedById)
        assertEquals(old.id, extinguishers.findById(new.id)!!.replacesId)
        assertEquals(new.id, extinguishers.lastEvent(old.id)!!.relatedExtinguisherId)
        assertNull(extinguishers.lastEvent(new.id))
    }

    @Test
    fun findTransferredOut_listsThoseThatLeftAndNotCameBack() {
        val moved = extinguisher("07")
        val returned = extinguisher("08")

        extinguishers.saveChange(listOf(moved.copy(installationId = bakery.id)), event(moved.id, ExtinguisherEventType.TRANSFERRED, now, warehouse.id, bakery.id))
        extinguishers.saveChange(listOf(returned.copy(installationId = bakery.id)), event(returned.id, ExtinguisherEventType.TRANSFERRED, now, warehouse.id, bakery.id))
        extinguishers.saveChange(listOf(returned), event(returned.id, ExtinguisherEventType.TRANSFERRED, now.plusSeconds(60), bakery.id, warehouse.id))

        val out = extinguishers.findTransferredOut(warehouse.id)
        assertEquals(listOf(moved.id), out.map { it.first.id })
        assertEquals(bakery.id, out.single().second.toInstallationId)
        assertEquals(listOf("07"), extinguishers.findByInstallation(bakery.id).map { it.number })
        assertEquals(ExtinguisherEventType.TRANSFERRED, extinguishers.lastEvent(returned.id)!!.type)
        assertEquals(warehouse.id, extinguishers.lastEvent(returned.id)!!.toInstallationId)
    }

    @Test
    fun searchActive_findsInstallationsByNameOrCustomer() {
        installation("Padaria Fechada", InstallationStatus.INACTIVE)

        assertEquals(listOf("Padaria"), installations.searchActive("padaria", 10).map { it.name })
        assertEquals(listOf("Armazém A", "Padaria"), installations.searchActive("silva", 10).map { it.name })
        assertEquals(listOf("Armazém A"), installations.searchActive("silva", 1).map { it.name })
        assertTrue(installations.searchActive("%", 10).isEmpty())
    }

    @Test
    fun photos_replaceAndRemove_keepTheHistory() {
        val photos = PostgresPhotoRepository(database)
        val extinguisher = extinguisher("07")
        fun photo(kind: PhotoKind) = UUID.randomUUID().let { id ->
            Photo(id, extinguisher.id, kind, "extinguishers/${extinguisher.id}/${kind.id}/$id.jpg", "image/jpeg", 1234, now, user.id)
        }
        val first = photo(PhotoKind.EQUIPMENT)
        val second = photo(PhotoKind.EQUIPMENT)
        val place = photo(PhotoKind.LOCATION)

        photos.add(first, now, user.id)
        photos.add(place, now, user.id)
        photos.add(second, now.plusSeconds(60), user.id)
        assertEquals(setOf(second, place), photos.current(extinguisher.id).toSet())

        assertTrue(photos.remove(extinguisher.id, PhotoKind.LOCATION, now.plusSeconds(120), user.id))
        assertFalse(photos.remove(extinguisher.id, PhotoKind.LOCATION, now.plusSeconds(120), user.id))
        assertEquals(listOf(second), photos.current(extinguisher.id))
        // Nothing is deleted: three rows, two of them history
        val rows = org.jetbrains.exposed.v1.jdbc.transactions.transaction(database) { ExtinguisherPhotosTable.selectAll().count() }
        assertEquals(3L, rows)
    }
}
