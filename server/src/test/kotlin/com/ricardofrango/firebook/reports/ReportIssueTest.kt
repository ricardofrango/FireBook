package com.ricardofrango.firebook.reports

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.config.DatabaseConfig
import com.ricardofrango.firebook.config.ReportSeriesConfig
import com.ricardofrango.firebook.config.TechnicalLeadConfig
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
import com.ricardofrango.firebook.extinguishers.domain.InMemoryFileStorage
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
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

    private fun reportTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                database,
                "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                "firebook.report.technicalLead.name" to "Rui Lopes",
                "firebook.report.technicalLead.nif" to "123456789",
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

    /** A visit to a new site, submitted and waiting to be validated. */
    private suspend fun HttpClient.submittedVisit(admin: String, site: Site): String {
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
        post("/visits/${visit.id}/submit") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))
        }
        return visit.id
    }

    private suspend fun HttpClient.validate(admin: String, visitId: String) = post("/visits/$visitId/validate") { bearerAuth(admin) }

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
        assertEquals("Rui Lopes", snapshot.technicalLead.name)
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
                issueReport = IssueReportUseCase(failingReports, ReportSeriesConfig(), TechnicalLeadConfig(), users, InMemoryFileStorage(), clock),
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
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), TechnicalLeadConfig(), users, InMemoryFileStorage(), clock),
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
    fun issue_succeeds_whenSignatureReadFails() = reportTest { client ->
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
            val storage = object : FileStorage by InMemoryFileStorage() {
                override fun get(key: String): StoredFile? = throw StorageException("down")
            }
            val validate = ValidateVisitUseCase(
                GetVisitUseCase(visits, getInstallation, extinguishers), visits, installations, extinguishers,
                ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock), clock,
                transactor = PostgresTransactor(exposed),
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), TechnicalLeadConfig(), users, storage, clock),
            )

            val result = validate(users.findByEmail(ADMIN_EMAIL)!!.id, visitId)

            assertEquals(VisitChangeResult.Changed, result)
            assertNull(snapshotOf(reports.findByVisit(visitId)!!).technicalLead.signatureSha256)
        }
    }

    @Test
    fun issue_recordsTheHashOfTheLeadSignature() = reportTest { client ->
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
            val storage = InMemoryFileStorage().also { it.put("company/technical-lead-signature.png", "sig".toByteArray(), "image/png") }
            val validate = ValidateVisitUseCase(
                GetVisitUseCase(visits, getInstallation, extinguishers), visits, installations, extinguishers,
                ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock), clock,
                transactor = PostgresTransactor(exposed),
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), TechnicalLeadConfig(), users, storage, clock),
            )

            val result = validate(users.findByEmail(ADMIN_EMAIL)!!.id, visitId)

            assertEquals(VisitChangeResult.Changed, result)
            assertEquals("a543997d84f12798350c09bdef2cdb171bf41ed3e4a5f808af2feb0c56263009", snapshotOf(reports.findByVisit(visitId)!!).technicalLead.signatureSha256)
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
                issueReport = IssueReportUseCase(reports, ReportSeriesConfig(), TechnicalLeadConfig(), users, InMemoryFileStorage(), clock),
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
