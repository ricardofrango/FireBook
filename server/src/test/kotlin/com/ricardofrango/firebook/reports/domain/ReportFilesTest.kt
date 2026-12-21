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
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import com.ricardofrango.firebook.storage.FileStorage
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

    private fun issuedReport(snapshot: ReportSnapshot = sampleSnapshot(rows = 3)): VisitReport {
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
            issuedBy = user.id, snapshotJson = Json.encodeToString(snapshot), rendererVersion = 1,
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

    private fun png(slope: Int): ByteArray {
        val image = BufferedImage(300, 100, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().apply {
            color = Color.WHITE
            fillRect(0, 0, 300, 100)
            color = Color.BLACK
            drawLine(10, 90, 290, slope)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    private fun withSignature(bytes: ByteArray?): VisitReport {
        val base = sampleSnapshot(rows = 3)
        return issuedReport(base.copy(technicalLead = base.technicalLead.copy(signatureSha256 = bytes?.let(::sha256))))
    }

    private val signatureKey = "company/technical-lead-signature.png"

    @Test
    fun rebuild_keepsTheOriginalSignature_afterTheCompanyFileChanges() {
        val a = png(10)
        storage.put(signatureKey, a, "image/png")
        val report = withSignature(a)
        val original = files.store(report)
        storage.files.keys.single { it.endsWith(".pdf") }.let(storage::delete)
        storage.put(signatureKey, png(80), "image/png")

        val rebuilt = files.pdf(report.visitId)!!

        assertContentEquals(original.bytes, rebuilt.bytes)
        assertContentEquals(a, storage.files.getValue("reports/${report.visitId}/v1/lead-signature.png").bytes)
        assertEquals("image/png", storage.files.getValue("reports/${report.visitId}/v1/lead-signature.png").contentType)
    }

    @Test
    fun store_withoutSignatureHash_drawsNoSignature() {
        storage.put(signatureKey, png(10), "image/png")
        val withoutHash = files.store(withSignature(null))
        storage.files.clear()
        val plain = files.store(withSignature(null))

        assertContentEquals(withoutHash.bytes, plain.bytes)
        assertTrue(storage.files.keys.none { it.startsWith("reports/") && it.endsWith("/lead-signature.png") })
        storage.put(signatureKey, png(10), "image/png")
        assertNotEquals(withoutHash.bytes.size, files.store(withSignature(png(10))).bytes.size)
    }

    @Test
    fun store_whenNeitherSignatureMatches_drawsNoSignature() {
        storage.put(signatureKey, png(80), "image/png")
        val unsigned = files.store(withSignature(null))
        val mismatched = files.store(withSignature(png(10)))

        assertContentEquals(unsigned.bytes, mismatched.bytes)
        assertTrue(storage.files.keys.none { it.startsWith("reports/") && it.endsWith("/lead-signature.png") })
    }

    @Test
    fun store_failsInsteadOfDrawingUnsigned_whenTheSignatureCannotBeRead() {
        val signature = png(10)
        storage.put(signatureKey, signature, "image/png")
        val report = withSignature(signature)
        val signed = files.store(report).bytes
        storage.files.clear()
        storage.put(signatureKey, signature, "image/png")
        var signatureReadsFail = true
        val flaky = object : FileStorage by storage {
            override fun get(key: String) =
                if (signatureReadsFail && key.endsWith(".png")) throw StorageException("down") else storage.get(key)
        }
        val flakyFiles = ReportFiles(reports, ReportRenderer(), flaky)

        assertFailsWith<StorageException> { flakyFiles.pdf(report.visitId) }
        assertTrue(storage.files.keys.none { it.endsWith(".pdf") })

        signatureReadsFail = false
        assertContentEquals(signed, flakyFiles.pdf(report.visitId)!!.bytes)
    }
}
