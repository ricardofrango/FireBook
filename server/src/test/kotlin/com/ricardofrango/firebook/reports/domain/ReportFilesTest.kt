package com.ricardofrango.firebook.reports.domain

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
import com.ricardofrango.firebook.extinguishers.domain.InMemoryFileStorage
import com.ricardofrango.firebook.reports.data.PostgresReportRepository
import com.ricardofrango.firebook.reports.pdf.ReportRenderer
import com.ricardofrango.firebook.reports.pdf.sampleSnapshot
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
import com.ricardofrango.firebook.visits.data.VisitsTable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

class ReportFilesTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val reports = PostgresReportRepository(database)
    private val storage = InMemoryFileStorage()
    private val files = ReportFiles(reports, ReportRenderer(), storage)
    private val series = ReportSeriesConfig(code = "PROV", prefix = "PROV", yearly = true, official = false)
    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private val user = testUser().also { PostgresUserRepository(database).create(it, now) }
    private val audit = AuditInfo(now, user.id, now, user.id)
    private val customer = Customer(
        id = UUID.randomUUID(), number = "1042", name = "Cliente", taxNumber = null, billingAddress = Address(),
        mainContact = MainContact(null, null, null), additionalContacts = emptyList(), status = CustomerStatus.ACTIVE,
        adminNotes = null, reportEmailConsent = false, dataProcessingConsent = false, audit = audit,
    ).also(PostgresCustomerRepository(database)::create)
    private val installation = Installation(
        id = UUID.randomUUID(), customerId = customer.id, name = "Armazém", address = Address(city = "Porto"),
        building = null, block = null, floor = null, zone = null, latitude = null, longitude = null,
        accessInstructions = null, siteContactName = null, siteContactPhone = null,
        periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 9, usualTechnicianId = user.id,
        status = InstallationStatus.ACTIVE, technicalNotes = null, audit = audit,
    ).also(PostgresInstallationRepository(database)::create)

    @BeforeTest
    fun seedSeries() = reports.seed(series)

    @AfterTest
    fun closeDataSource() = dataSource.close()

    private var issued = 0

    private fun issuedReport(snapshot: ReportSnapshot = sampleSnapshot(rows = 3), snapshotJson: String = Json.encodeToString(snapshot)): VisitReport {
        val visitId = UUID.randomUUID()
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
        val report = VisitReport(
            id = UUID.randomUUID(), visitId = visitId, version = 1,
            number = ReportNumber("PROV", 2026, ++issued, "PROV 2026/0001"), issuedAt = Instant.parse("2026-12-18T15:30:00Z"),
            issuedBy = user.id, snapshotJson = snapshotJson, rendererVersion = 1,
            fileKey = null, fileSize = null, fileSha256 = null,
        )
        reports.insert(report)
        return report
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private val fileName = "RIME_PROV2026-0001_1042_2026-12-18.pdf"

    @Test
    fun store_putsThePdf_andRecordsKeySizeAndHash() {
        val report = issuedReport()

        val stored = files.store(report)

        val key = "reports/${report.visitId}/v1/$fileName"
        assertEquals("application/pdf", stored.contentType)
        assertContentEquals(stored.bytes, storage.files.getValue(key).bytes)
        assertEquals("application/pdf", storage.files.getValue(key).contentType)
        val recorded = reports.findByVisit(report.visitId)!!
        assertEquals(key, recorded.fileKey)
        assertEquals(stored.bytes.size.toLong(), recorded.fileSize)
        assertEquals(sha256(stored.bytes), recorded.fileSha256)
    }

    @Test
    fun pdf_returnsTheStoredFile() {
        val report = issuedReport()
        val stored = files.store(report)
        storage.files.keys.single().let { storage.files[it] = StoredFile("kept".toByteArray(), "application/pdf") }

        val pdf = files.pdf(report.visitId)!!

        assertEquals(fileName, pdf.fileName)
        assertContentEquals("kept".toByteArray(), pdf.bytes)
        assertNotEquals(stored.bytes.size, pdf.bytes.size)
    }

    @Test
    fun pdf_rebuildsAMissingFile_identically() {
        val report = issuedReport()
        val original = files.store(report)
        storage.files.clear()

        val pdf = files.pdf(report.visitId)!!

        assertEquals(fileName, pdf.fileName)
        assertEquals(sha256(original.bytes), sha256(pdf.bytes))
        assertEquals(sha256(original.bytes), reports.findByVisit(report.visitId)!!.fileSha256)
        assertEquals(1, storage.files.size)
    }

    @Test
    fun pdf_rebuildsWhenNothingWasStored() {
        val report = issuedReport()

        val pdf = files.pdf(report.visitId)!!

        assertEquals(fileName, pdf.fileName)
        assertTrue(pdf.bytes.decodeToString(0, 5).startsWith("%PDF"))
        assertEquals(sha256(pdf.bytes), reports.findByVisit(report.visitId)!!.fileSha256)
    }

    @Test
    fun pdf_throwsStorageException_whenTheBucketIsDown() {
        val report = issuedReport()
        storage.failing = true

        assertFailsWith<StorageException> { files.pdf(report.visitId) }
        assertNull(reports.findByVisit(report.visitId)!!.fileKey)
    }

    @Test
    fun pdf_returnsNull_withoutAReport() {
        assertNull(files.pdf(UUID.randomUUID()))
    }

    @Test
    fun store_drawsAReportIssuedBeforeTheTechnicianInChargeWasChosen() {
        // As stg's first reports: the configured lead's name and NIF, and the hash of a signature image no longer used
        val snapshot = sampleSnapshot(rows = 3).let { it.copy(technicianInCharge = TechnicianInChargeSnapshot(it.technicianInCharge.name, it.technicianInCharge.nif)) }
        val old = Json.encodeToString(snapshot).replace("\"nif\":\"123456789\"}", "\"nif\":\"123456789\",\"signatureSha256\":\"abc\"}")
        assertTrue(old.contains("\"technicalLead\":{") && old.contains("signatureSha256"))
        val report = issuedReport(snapshotJson = old)

        val pdf = files.pdf(report.visitId)!!

        assertContentEquals(files.store(issuedReport(snapshot)).bytes, pdf.bytes)
    }
}
