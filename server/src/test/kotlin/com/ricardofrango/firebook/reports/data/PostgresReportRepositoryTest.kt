package com.ricardofrango.firebook.reports.data

import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.auth.domain.testUser
import com.ricardofrango.firebook.config.ReportSeriesConfig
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
import com.ricardofrango.firebook.database.toUtc
import com.ricardofrango.firebook.reports.domain.ReportNumber
import com.ricardofrango.firebook.reports.domain.VisitReport
import com.ricardofrango.firebook.visits.data.VisitsTable
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.test.*

class PostgresReportRepositoryTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val reports = PostgresReportRepository(database)
    private val series = ReportSeriesConfig(code = "PROV", prefix = "PROV", yearly = true, official = false)
    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private val user = testUser().also { PostgresUserRepository(database).create(it, now) }
    private val audit = AuditInfo(now, user.id, now, user.id)
    private val customer = Customer(
        id = UUID.randomUUID(), number = "1042", name = "Cliente", taxNumber = null, billingAddress = Address(),
        mainContact = MainContact(null, null, null), additionalContacts = emptyList(), status = CustomerStatus.ACTIVE,
        adminNotes = null, reportEmailConsent = false, dataProcessingConsent = false, audit = audit,
    ).also(PostgresCustomerRepository(database)::create)

    @BeforeTest
    fun seedSeries() = reports.seed(series)

    @AfterTest
    fun closeDataSource() = dataSource.close()

    private fun installation() = Installation(
        id = UUID.randomUUID(), customerId = customer.id, name = "Armazém", address = Address(city = "Porto"),
        building = null, block = null, floor = null, zone = null, latitude = null, longitude = null,
        accessInstructions = null, siteContactName = null, siteContactPhone = null,
        periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 9, usualTechnicianId = user.id,
        status = InstallationStatus.ACTIVE, technicalNotes = null, audit = audit,
    ).also(PostgresInstallationRepository(database)::create)

    /** A validated visit, which a report refers to. */
    private fun visit(installation: Installation): UUID = UUID.randomUUID().also { visitId ->
        transaction(database) {
            VisitsTable.insert {
                it[id] = visitId
                it[installationId] = installation.id
                it[status] = "validated"
                it[workshopId] = UUID.fromString("0b6f2a51-6c55-4d36-9a6e-0a0c2b6f0001")
                it[technicianId] = user.id
                it[openedAt] = now.toUtc()
                it[visitDate] = LocalDate.parse("2026-12-18")
                it[contactsConfirmed] = true
                it[submittedAt] = now.toUtc()
                it[submittedBy] = user.id
                it[validatedAt] = now.toUtc()
                it[validatedBy] = user.id
                it[updatedAt] = now.toUtc()
                it[updatedBy] = user.id
            }
        }
    }

    // The snapshot is written the way PostgreSQL JSONB prints it, so it reads back unchanged
    private fun report(visitId: UUID, number: ReportNumber, issuedAt: Instant = now) = VisitReport(
        id = UUID.randomUUID(), visitId = visitId, version = 1, number = number, issuedAt = issuedAt, issuedBy = user.id,
        snapshotJson = """{"visit": "x"}""", rendererVersion = 1, fileKey = null, fileSize = null, fileSha256 = null,
    )

    @Test
    fun nextNumber_startsAtOneAndCounts() {
        val numbers = (1..3).map { reports.nextNumber(series, 2026) }

        assertEquals(listOf(1, 2, 3), numbers.map { it.number })
        assertEquals("PROV 2026/0001", numbers.first().display)
        assertEquals("PROV 2026/0003", numbers.last().display)
    }

    @Test
    fun nextNumber_restartsEachYear_whenYearly() {
        reports.nextNumber(series, 2026)
        reports.nextNumber(series, 2026)

        val next = reports.nextNumber(series, 2027)

        assertEquals(1, next.number)
        assertEquals("PROV 2027/0001", next.display)
    }

    @Test
    fun nextNumber_keepsCounting_whenNotYearly() {
        val continuous = series.copy(yearly = false)
        reports.seed(continuous.copy(code = "CONT"))
        val continuousSeries = continuous.copy(code = "CONT")

        reports.nextNumber(continuousSeries, 2026)
        val next = reports.nextNumber(continuousSeries, 2027)

        assertEquals(2, next.number)
        assertEquals("PROV 0002", next.display)
    }

    @Test
    fun nextNumber_neverRepeats_underConcurrentCalls() {
        val callers = 20
        val pool = Executors.newFixedThreadPool(callers)
        val start = CountDownLatch(1)
        try {
            val futures = (1..callers).map {
                pool.submit<Int> {
                    start.await()
                    transaction(database) { reports.nextNumber(series, 2026).number }
                }
            }
            start.countDown()
            val numbers = futures.map { it.get() }

            assertEquals((1..callers).toList(), numbers.sorted())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun nextNumber_isRolledBack_withItsTransaction() {
        assertFailsWith<IllegalStateException> {
            transaction(database) {
                assertEquals(1, reports.nextNumber(series, 2026).number)
                error("the visit could not be validated")
            }
        }

        assertEquals(1, reports.nextNumber(series, 2026).number)
    }

    @Test
    fun insert_rejectsASecondReportWithTheSameNumber() {
        val installation = installation()
        val number = reports.nextNumber(series, 2026)
        reports.insert(report(visit(installation), number))

        assertFailsWith<ExposedSQLException> { reports.insert(report(visit(installation), number)) }
    }

    @Test
    fun insertAndFind_roundTripAReportAndItsFile() {
        val installation = installation()
        val visitId = visit(installation)
        val saved = report(visitId, reports.nextNumber(series, 2026))
        reports.insert(saved)
        reports.recordFile(saved.id, "reports/$visitId/v1/RIME.pdf", 1234, "abc123")

        val found = assertNotNull(reports.findByVisit(visitId))

        assertEquals(saved.copy(fileKey = "reports/$visitId/v1/RIME.pdf", fileSize = 1234, fileSha256 = "abc123"), found)
        assertNull(reports.findByVisit(UUID.randomUUID()))
    }

    @Test
    fun findByInstallation_newestFirst() {
        val installation = installation()
        val older = report(visit(installation), reports.nextNumber(series, 2026), issuedAt = now.minusSeconds(3600))
        val newer = report(visit(installation), reports.nextNumber(series, 2026), issuedAt = now)
        val other = report(visit(installation()), reports.nextNumber(series, 2026))
        listOf(older, newer, other).forEach(reports::insert)

        val found = reports.findByInstallation(installation.id)

        assertEquals(listOf(newer.id, older.id), found.map { it.id })
    }
}
