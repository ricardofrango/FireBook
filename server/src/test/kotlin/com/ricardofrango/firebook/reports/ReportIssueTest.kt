package com.ricardofrango.firebook.reports

import kotlin.test.assertContentEquals
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.config.DatabaseConfig
import com.ricardofrango.firebook.config.ReportSeriesConfig
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.customers.data.PostgresCustomerRepository
import com.ricardofrango.firebook.customers.data.PostgresInstallationRepository
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.database.PostgresTransactor
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.extinguishers.data.PostgresExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.reports.data.PostgresReportRepository
import com.ricardofrango.firebook.reports.domain.IssueReportUseCase
import com.ricardofrango.firebook.reports.domain.ReportRepository
import com.ricardofrango.firebook.reports.domain.ReportSnapshot
import com.ricardofrango.firebook.reports.domain.VisitReport
import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.data.PostgresVisitRepository
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.reports.domain.TechnicianInChargeSnapshot
import com.ricardofrango.firebook.reports.pdf.ReportRenderer
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.time.Instant
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.*

class ReportIssueTest {
    private val database = TestDatabase.newDatabase()
    private val storageDir = kotlin.io.path.createTempDirectory("firebook-reports")

    private fun reportTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                database,
                "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                "firebook.storage.local.dir" to storageDir.toString(),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.login() = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(ADMIN_EMAIL, ADMIN_PASSWORD))
    }.body<AuthResponse>().accessToken

    private class Site(val customerId: String, val installationId: String)

    private suspend fun HttpClient.site(admin: String, customerNumber: String = "1042", customerName: String = "Padaria Sol Nascente"): Site {
        val customer = post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = customerNumber, name = customerName, mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }.body<CustomerResponse>()
        val installation = post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = "Forno", address = AddressDto(city = "Lisboa")))
        }.body<InstallationResponse>().id
        post("/installations/$installation/extinguishers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(
                ExtinguisherRequest(
                    number = "01", serialNumber = "SN-${UUID.randomUUID()}", agent = ExtinguisherAgent.POWDER_ABC, capacity = 6.0,
                    capacityUnit = CapacityUnit.KG, manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12", lastChargeOn = "2020-01-01",
                ),
            )
        }.body<ExtinguisherResponse>()
        return Site(customer.id, installation)
    }

    /** A visit to a new site, submitted with [request] and waiting to be validated. */
    private suspend fun HttpClient.submittedVisit(
        admin: String,
        site: Site,
        request: SubmitVisitRequest = SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")),
        submitter: String = admin,
    ): String {
        val preparation = get("/installations/${site.installationId}/visit-preparation") { bearerAuth(admin) }.body<VisitPreparationResponse>()
        val visit = post("/installations/${site.installationId}/visits") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(OpenVisitRequest(preparation.workshops[0].id, contactsConfirmed = true))
        }.body<VisitResponse>()
        val extinguisherId = visit.extinguishers.single().id
        put("/visits/${visit.id}/extinguishers/$extinguisherId") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE))
        }
        val submitted = post("/visits/${visit.id}/submit") {
            bearerAuth(submitter)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        assertEquals(HttpStatusCode.OK, submitted.status)
        return visit.id
    }

    private suspend fun HttpClient.validate(admin: String, visitId: String) = post("/visits/$visitId/validate") { bearerAuth(admin) }

    private suspend fun HttpClient.reportPdf(token: String, visitId: String): ByteArray {
        val response = get("/visits/$visitId/report/pdf") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, response.status)
        return response.body()
    }

    private fun withDatabase(block: (org.jetbrains.exposed.v1.jdbc.Database) -> Unit) {
        val dataSource = createDataSource(database)
        try {
            block(connectExposed(dataSource))
        } finally {
            dataSource.close()
        }
    }

    private fun reportOf(visitId: String): VisitReport? {
        var report: VisitReport? = null
        withDatabase { report = PostgresReportRepository(it).findByVisit(UUID.fromString(visitId)) }
        return report
    }

    private fun snapshotOf(report: VisitReport) = Json.decodeFromString<ReportSnapshot>(report.snapshotJson)

    /** A maintenance technician signed in with a password of their own. @return their token */
    private suspend fun HttpClient.technician(admin: String, name: String): String {
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest("${UUID.randomUUID()}@alarmes24.pt", name, roles = setOf(Role.MAINTENANCE_TECHNICIAN)))
        }.body<TemporaryPasswordResponse>()
        val token = post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(created.user.email, created.temporaryPassword))
        }.body<AuthResponse>().accessToken
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "my-own-password-1"))
        }
        return token
    }

    /** A user created by the administrator, with [signature] saved as their own. @return their ID */
    private suspend fun HttpClient.signer(admin: String, name: String, roles: Set<Role>, nif: String? = null, signature: String): String {
        val id = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest("${UUID.randomUUID()}@alarmes24.pt", name, roles = roles, nif = nif))
        }.body<TemporaryPasswordResponse>().user.id
        saveSignature(id, signature)
        return id
    }

    // Only the user can save their own signature through the API; setting it here spares signing each of them in
    private fun saveSignature(userId: String, signature: String) =
        withDatabase { PostgresUserRepository(it).updateSignature(UUID.fromString(userId), signature, Instant.now()) }

    private suspend fun HttpClient.editUser(admin: String, id: String, change: (UpdateUserRequest) -> UpdateUserRequest) {
        val user = get("/users") { bearerAuth(admin) }.body<List<ManagedUserResponse>>().single { it.id == id }
        val response = put("/users/$id") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(change(UpdateUserRequest(user.email, user.name, active = user.active, nif = user.nif, roles = user.roles)))
        }
        assertEquals(HttpStatusCode.OK, response.status)
    }

    private fun termoOf(snapshot: ReportSnapshot) = Loader.loadPDF(ReportRenderer().render(snapshot)).use { document ->
        PDFTextStripper().apply { endPage = 1 }.getText(document).replace(Regex("\\s+"), " ")
    }

    private fun equipmentPageOf(snapshot: ReportSnapshot) = Loader.loadPDF(ReportRenderer().render(snapshot)).use { document ->
        PDFTextStripper().apply {
            startPage = 2
            endPage = 2
        }.getText(document).replace(Regex("\\s+"), " ")
    }

    @Test
    fun report_freezesTheChosenSigners_asTheyAreAtValidation() = reportTest { client ->
        val admin = client.login()
        val inCharge = client.signer(admin, "Rita Responsável", setOf(Role.TECHNICIAN_IN_CHARGE), nif = "501964843", signature = "M3 3 L7 7")
        val coordinator = client.signer(admin, "Carla Coordenadora", setOf(Role.COORDINATOR_TECHNICIAN), signature = "M4 4 L6 6")
        val visitId = client.submittedVisit(
            admin, client.site(admin),
            SubmitVisitRequest(
                VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva"),
                technicianInChargeId = inCharge, coordinatorId = coordinator,
            ),
        )
        // Between submission and validation: a new signature, and the coordinator leaves; neither blocks validating
        saveSignature(inCharge, "M9 9 L1 1")
        client.editUser(admin, coordinator) { it.copy(active = false) }

        assertEquals(HttpStatusCode.OK, client.validate(admin, visitId).status)

        val issued = snapshotOf(assertNotNull(reportOf(visitId)))
        assertEquals(TechnicianInChargeSnapshot("Rita Responsável", "501964843", "M9 9 L1 1"), issued.technicianInCharge)
        assertEquals("M4 4 L6 6", issued.signatures.coordinator)
        assertEquals("Carla Coordenadora", issued.signatures.coordinatorName)
        assertTrue("Eu Rita Responsável, contribuinte n.º 501964843" in termoOf(issued), termoOf(issued))
        assertTrue("Carla Coordenadora" in equipmentPageOf(issued))

        // Later changes never alter the report
        client.editUser(admin, inCharge) { it.copy(name = "Rita Nova", nif = "123456789") }
        saveSignature(inCharge, "M5 5 L5 9")
        assertEquals(issued, snapshotOf(assertNotNull(reportOf(visitId))))
    }

    @Test
    fun report_namesTheTechnicianWhoSubmitted_whoseSignatureItIs_notWhoOpenedTheVisit() = reportTest { client ->
        val admin = client.login()
        val submitter = client.technician(admin, "Bruno Submete")
        val signature = client.put("/auth/me/signature") {
            bearerAuth(submitter)
            contentType(ContentType.Application.Json)
            setBody(SaveSignatureRequest("M8 8 L9 9"))
        }
        assertEquals(HttpStatusCode.NoContent, signature.status)
        // Opened by the administrator, concluded by Bruno with his saved signature
        val visitId = client.submittedVisit(
            admin, client.site(admin),
            SubmitVisitRequest(VisitSignaturesDto(customer = "M5 5 L20 20", customerName = "Sofia Silva")), submitter = submitter,
        )

        // The validator sees who submitted
        val visit = client.get("/visits/$visitId") { bearerAuth(admin) }.body<VisitResponse>()
        assertEquals("Administrator", visit.technician.name)
        assertEquals("Bruno Submete", visit.submittedBy?.name)
        client.validate(admin, visitId)

        val issued = snapshotOf(assertNotNull(reportOf(visitId)))
        assertEquals("Bruno Submete", issued.signatures.technicianName)
        assertEquals("M8 8 L9 9", issued.signatures.technician)
        assertTrue("Bruno Submete" in equipmentPageOf(issued))
    }

    @Test
    fun report_rebuiltAfterItsSignerChanged_isByteIdentical() = reportTest { client ->
        val admin = client.login()
        val inCharge = client.signer(admin, "Rita Responsável", setOf(Role.TECHNICIAN_IN_CHARGE), nif = "501964843", signature = "M3 3 L7 7")
        val visitId = client.submittedVisit(
            admin, client.site(admin),
            SubmitVisitRequest(
                VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva"), technicianInChargeId = inCharge,
            ),
        )
        assertEquals(HttpStatusCode.OK, client.validate(admin, visitId).status)
        val original = client.reportPdf(admin, visitId)

        client.editUser(admin, inCharge) { it.copy(name = "Rita Nova", nif = "123456789") }
        saveSignature(inCharge, "M50 50 L500 150")
        val stored = storageDir.resolve(assertNotNull(assertNotNull(reportOf(visitId)).fileKey))
        assertTrue(java.nio.file.Files.deleteIfExists(stored), "the report's file was in the storage")
        val rebuilt = client.reportPdf(admin, visitId)

        assertTrue(java.nio.file.Files.exists(stored), "the report was drawn and stored again")
        val text = Loader.loadPDF(rebuilt).use { PDFTextStripper().getText(it) }.replace(Regex("\\s+"), " ")
        assertTrue("Eu Rita Responsável, contribuinte n.º 501964843" in text, text)
        assertFalse("Rita Nova" in text)
        assertContentEquals(original, rebuilt)
    }

    @Test
    fun report_storedWithTheFirstRendererVersion_stillOpens() = reportTest { client ->
        val admin = client.login()
        val visitId = client.submittedVisit(admin, client.site(admin))
        client.validate(admin, visitId)
        assertEquals(2, assertNotNull(reportOf(visitId)).rendererVersion)
        withDatabase { exposed ->
            org.jetbrains.exposed.v1.jdbc.transactions.transaction(exposed) { exec("UPDATE visit_reports SET renderer_version = 1") }
        }
        val stored = client.reportPdf(admin, visitId)

        java.nio.file.Files.delete(storageDir.resolve(assertNotNull(assertNotNull(reportOf(visitId)).fileKey)))

        assertContentEquals(stored, client.reportPdf(admin, visitId))
    }

    @Test
    fun report_ofAVisitSignedOnSiteByTheCoordinator_keepsThatSignature() = reportTest { client ->
        val admin = client.login()
        // As an app version from before the coordinator was chosen sends it
        val visitId = client.submittedVisit(
            admin, client.site(admin),
            SubmitVisitRequest(VisitSignaturesDto("M0 0 L10 10", coordinator = "M1 1 L2 2", coordinatorName = "Carlos No Local", customer = "M5 5 L20 20", customerName = "Sofia Silva")),
        )

        client.validate(admin, visitId)

        val issued = snapshotOf(assertNotNull(reportOf(visitId)))
        assertEquals("M1 1 L2 2", issued.signatures.coordinator)
        assertEquals("Carlos No Local", issued.signatures.coordinatorName)
        assertEquals(TechnicianInChargeSnapshot("", "", ""), issued.technicianInCharge)
        assertTrue("Carlos No Local" in equipmentPageOf(issued))
        assertTrue("O responsável técnico" in termoOf(issued))
    }

    @Test
    fun validating_issuesAReportWithTheNextNumber() = reportTest { client ->
        val admin = client.login()
        val visitId = client.submittedVisit(admin, client.site(admin))
        assertNull(reportOf(visitId))

        assertEquals(HttpStatusCode.OK, client.validate(admin, visitId).status)

        val year = LocalDate.now(ZoneId.of("Europe/Lisbon")).year
        val report = assertNotNull(reportOf(visitId))
        assertEquals("PROV $year/0001", report.number.display)
        assertEquals(1, report.version)
        val snapshot = snapshotOf(report)
        assertEquals("PROV $year/0001", snapshot.number)
        assertFalse(snapshot.official)
        assertEquals("Padaria Sol Nascente", snapshot.customer.name)
        assertEquals("Sofia Silva", snapshot.signatures.customerName)
        assertEquals(1, snapshot.rows.size)
        assertNotNull(report.fileKey)
    }

    @Test
    fun validating_twoVisits_givesConsecutiveNumbers() = reportTest { client ->
        val admin = client.login()
        val first = client.submittedVisit(admin, client.site(admin, "1042"))
        val second = client.submittedVisit(admin, client.site(admin, "1043", "Café Central"))

        client.validate(admin, first)
        client.validate(admin, second)

        assertEquals(listOf(1, 2), listOf(first, second).map { assertNotNull(reportOf(it)).number.number })
    }

    @Test
    fun report_isUnchanged_afterTheCustomerChanges() = reportTest { client ->
        val admin = client.login()
        val site = client.site(admin)
        val visitId = client.submittedVisit(admin, site)
        client.validate(admin, visitId)
        val before = snapshotOf(assertNotNull(reportOf(visitId)))

        val renamed = client.put("/customers/${site.customerId}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Padaria Nova", mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }
        assertEquals(HttpStatusCode.OK, renamed.status)

        val after = snapshotOf(assertNotNull(reportOf(visitId)))
        assertEquals("Padaria Sol Nascente", after.customer.name)
        assertEquals(before, after)
    }

    @Test
    fun validation_isUndone_whenTheReportCannotBeSaved() = reportTest { client ->
        val admin = client.login()
        val site = client.site(admin)
        val visitId = UUID.fromString(client.submittedVisit(admin, site))

        withDatabase { exposed ->
            val visits = PostgresVisitRepository(exposed)
            val installations = PostgresInstallationRepository(exposed)
            val extinguishers = PostgresExtinguisherRepository(exposed)
            val users = PostgresUserRepository(exposed)
            val getInstallation = GetInstallationUseCase(installations, PostgresCustomerRepository(exposed))
            val realReports = PostgresReportRepository(exposed)
            val failingReports = object : ReportRepository by realReports {
                override fun insert(report: VisitReport) = throw IllegalStateException("The report cannot be saved")
            }
            val clock = Clock.systemUTC()
            val validate = ValidateVisitUseCase(
                GetVisitUseCase(visits, getInstallation, extinguishers), visits, installations, extinguishers,
                ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock), clock,
                transactor = PostgresTransactor(exposed),
                issueReport = IssueReportUseCase(failingReports, ReportSeriesConfig(), users, clock),
            )
            val actor = users.findByEmail(ADMIN_EMAIL)!!.id

            assertFailsWith<IllegalStateException> { validate(actor, visitId) }

            assertEquals(VisitStatus.SUBMITTED, visits.findById(visitId)!!.status)
            assertNull(installations.findById(UUID.fromString(site.installationId))!!.lastMaintenanceOn)
            assertNull(realReports.findByVisit(visitId))
        }
    }

    @Test
    fun validation_succeeds_whenAfterValidationThrows() = reportTest { client ->
        val admin = client.login()
        val visitId = UUID.fromString(client.submittedVisit(admin, client.site(admin)))

        withDatabase { exposed ->
            val visits = PostgresVisitRepository(exposed)
            val installations = PostgresInstallationRepository(exposed)
            val extinguishers = PostgresExtinguisherRepository(exposed)
            val users = PostgresUserRepository(exposed)
            val getInstallation = GetInstallationUseCase(installations, PostgresCustomerRepository(exposed))
            val reports = PostgresReportRepository(exposed)
            val clock = Clock.systemUTC()
            var called = false
            val validate = ValidateVisitUseCase(
                GetVisitUseCase(visits, getInstallation, extinguishers), visits, installations, extinguishers,
                ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock), clock,
                transactor = PostgresTransactor(exposed),
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), users, clock),
                afterValidation = {
                    called = true
                    error("The bucket is down")
                },
            )

            val result = validate(users.findByEmail(ADMIN_EMAIL)!!.id, visitId)

            assertEquals(VisitChangeResult.Changed, result)
            assertTrue(called)
            assertEquals(VisitStatus.VALIDATED, visits.findById(visitId)!!.status)
            assertNotNull(reports.findByVisit(visitId))
        }
    }

    @Test
    fun validating_sameVisitTwiceConcurrently_givesOneReport() = reportTest { client ->
        val admin = client.login()
        val site = client.site(admin)
        val visitId = UUID.fromString(client.submittedVisit(admin, site))

        withDatabase { exposed ->
            val visits = PostgresVisitRepository(exposed)
            val installations = PostgresInstallationRepository(exposed)
            val extinguishers = PostgresExtinguisherRepository(exposed)
            val users = PostgresUserRepository(exposed)
            val getInstallation = GetInstallationUseCase(installations, PostgresCustomerRepository(exposed))
            val reports = PostgresReportRepository(exposed)
            val clock = Clock.systemUTC()
            val validate = ValidateVisitUseCase(
                GetVisitUseCase(visits, getInstallation, extinguishers), visits, installations, extinguishers,
                ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock), clock,
                transactor = PostgresTransactor(exposed),
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), users, clock),
            )
            val actor = users.findByEmail(ADMIN_EMAIL)!!.id
            val ready = java.util.concurrent.CyclicBarrier(2)
            val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
            try {
                val results = List(2) { pool.submit<VisitChangeResult> { ready.await(); validate(actor, visitId) } }.map { it.get() }

                assertEquals(1, results.count { it == VisitChangeResult.Changed })
                assertEquals(listOf(VisitChangeResult.Invalid(VisitError.NOT_SUBMITTED)), results - VisitChangeResult.Changed)
                assertEquals(VisitStatus.VALIDATED, visits.findById(visitId)!!.status)
                assertEquals(1, reports.findByInstallation(UUID.fromString(site.installationId)).size)
            } finally {
                pool.shutdownNow()
            }
        }
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
