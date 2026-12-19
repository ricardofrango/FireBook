package com.ricardofrango.firebook.reports.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryResponse
import com.ricardofrango.firebook.visits.api.InstallationReportsResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.RejectionDto
import com.ricardofrango.firebook.visits.api.ReportDto
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.*

class ReportsRoutesTest {
    private val storageDir = Files.createTempDirectory("firebook-reports-test").toFile()

    private fun reportsTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf(
                    "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                    "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                    "firebook.storage.local.dir" to storageDir.path,
                ),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.body<AuthResponse>().accessToken

    private suspend fun HttpClient.userToken(admin: String, role: Role): String {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, "Ana Mendes", role))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return token(email, "user-password-123")
    }

    private class Site(val installationId: String, val extinguisherId: String)

    private suspend fun HttpClient.site(admin: String, customerNumber: String = "1042"): Site {
        val customer = post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = customerNumber, name = "Padaria Sol Nascente", mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }.body<CustomerResponse>()
        val installation = post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = "Forno", address = AddressDto(city = "Lisboa")))
        }.body<InstallationResponse>().id
        val extinguisher = post("/installations/$installation/extinguishers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(
                ExtinguisherRequest(
                    number = "01", serialNumber = "SN-${UUID.randomUUID()}", agent = ExtinguisherAgent.POWDER_ABC, capacity = 6.0,
                    capacityUnit = CapacityUnit.KG, manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12", lastChargeOn = "2020-01-01",
                ),
            )
        }.body<com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse>().id
        return Site(installation, extinguisher)
    }

    /** A visit of [site], submitted; its only extinguisher is rejected when [rejected], and not found otherwise. */
    private suspend fun HttpClient.submittedVisit(admin: String, site: Site, rejected: Boolean = false): String {
        val preparation = get("/installations/${site.installationId}/visit-preparation") { bearerAuth(admin) }.body<VisitPreparationResponse>()
        val visit = post("/installations/${site.installationId}/visits") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(OpenVisitRequest(preparation.workshops[0].id, contactsConfirmed = true))
        }.body<VisitResponse>()
        val record = if (rejected) {
            VisitRecordDto(
                pressureBar = 12.1, finalWeightKg = 9.6, checks = CheckCode.entries.associateWith { CheckValue.YES },
                operations = setOf(VisitOperation.ANNUAL_MAINTENANCE), result = VisitResult.REJECTED,
                rejections = listOf(RejectionDto("gauge_damaged", "Manómetro", "Ponteiro partido", RecommendedAction.REPLACE)),
                operationalOnSite = false,
            )
        } else {
            VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)
        }
        put("/visits/${visit.id}/extinguishers/${site.extinguisherId}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(record)
        }
        post("/visits/${visit.id}/submit") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))
        }
        return visit.id
    }

    private suspend fun HttpClient.validate(admin: String, visitId: String) = post("/visits/$visitId/validate") { bearerAuth(admin) }

    private suspend fun HttpClient.validatedVisit(admin: String, site: Site, rejected: Boolean = false): String =
        submittedVisit(admin, site, rejected).also { assertEquals(HttpStatusCode.OK, validate(admin, it).status) }

    @Test
    fun report_appearsAfterValidation() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.submittedVisit(admin, client.site(admin))
        val validated = client.validate(admin, visitId).body<VisitResponse>()

        val response = client.get("/visits/$visitId/report") { bearerAuth(admin) }
        assertEquals(HttpStatusCode.OK, response.status)
        val report = response.body<ReportDto>()
        val year = LocalDate.now(ZoneId.of("Europe/Lisbon")).year
        assertEquals(visitId, report.visitId)
        assertEquals("PROV $year/0001", report.number)
        assertTrue(report.provisional)
        assertEquals(validated.visitDate, report.visitDate)
        assertEquals(ADMIN_NAME, report.issuedBy.name)
        assertTrue(report.fileName.startsWith("RIME_PROV$year-0001_1042_") && report.fileName.endsWith(".pdf"), report.fileName)
        assertEquals(0, report.approved)
        assertEquals(0, report.rejected)
        assertEquals(report, validated.report)
        assertEquals(report, client.get("/visits/$visitId") { bearerAuth(admin) }.body<VisitResponse>().report)
    }

    @Test
    fun report_countsApprovedAndRejected() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.validatedVisit(admin, client.site(admin), rejected = true)

        val report = client.get("/visits/$visitId/report") { bearerAuth(admin) }.body<ReportDto>()
        assertEquals(0, report.approved)
        assertEquals(1, report.rejected)
    }

    @Test
    fun report_404_beforeValidation() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.submittedVisit(admin, client.site(admin))

        val response = client.get("/visits/$visitId/report") { bearerAuth(admin) }
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/visits/$visitId/report/pdf") { bearerAuth(admin) }.status)
        assertNull(client.get("/visits/$visitId") { bearerAuth(admin) }.body<VisitResponse>().report)
        assertEquals(HttpStatusCode.NotFound, client.get("/visits/${UUID.randomUUID()}/report") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/visits/$visitId/report").status)
    }

    @Test
    fun pdf_hasPdfHeaders() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.validatedVisit(admin, client.site(admin))
        val report = client.get("/visits/$visitId/report") { bearerAuth(admin) }.body<ReportDto>()

        val response = client.get("/visits/$visitId/report/pdf") { bearerAuth(admin) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Application.Pdf, response.contentType()?.withoutParameters())
        assertEquals("inline; filename=${report.fileName}", response.headers[HttpHeaders.ContentDisposition])
        assertEquals("private, no-store", response.headers[HttpHeaders.CacheControl])
        assertEquals("%PDF", response.readRawBytes().decodeToString(endIndex = 4))
    }

    @Test
    fun pdf_503_whenStorageFails() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.validatedVisit(admin, client.site(admin))
        // The bucket loses the PDF and then refuses writes: a file where the `reports` folder was
        File(storageDir, "reports").deleteRecursively()
        File(storageDir, "reports").writeText("not a folder")

        val response = client.get("/visits/$visitId/report/pdf") { bearerAuth(admin) }

        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        assertEquals(ErrorCodes.STORAGE_UNAVAILABLE, response.body<ErrorResponse>().code)
        // The report itself does not depend on the bucket
        assertEquals(HttpStatusCode.OK, client.get("/visits/$visitId/report") { bearerAuth(admin) }.status)
    }

    @Test
    fun pdf_isRebuilt_whenTheBucketLostIt() = reportsTest { client ->
        val admin = client.token()
        val visitId = client.validatedVisit(admin, client.site(admin))
        File(storageDir, "reports").deleteRecursively()

        val response = client.get("/visits/$visitId/report/pdf") { bearerAuth(admin) }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("%PDF", response.readRawBytes().decodeToString(endIndex = 4))
    }

    @Test
    fun installationReports_newestFirst() = reportsTest { client ->
        val admin = client.token()
        val site = client.site(admin)
        val first = client.validatedVisit(admin, site)
        val second = client.validatedVisit(admin, site, rejected = true)
        val other = client.validatedVisit(admin, client.site(admin, "2001"))

        val items = client.get("/installations/${site.installationId}/reports") { bearerAuth(admin) }.body<InstallationReportsResponse>().items

        assertEquals(listOf(second, first), items.map { it.visitId })
        assertFalse(other in items.map { it.visitId })
        assertEquals(HttpStatusCode.NotFound, client.get("/installations/${UUID.randomUUID()}/reports") { bearerAuth(admin) }.status)
        val empty = client.site(admin, "2002")
        assertEquals(emptyList(), client.get("/installations/${empty.installationId}/reports") { bearerAuth(admin) }.body<InstallationReportsResponse>().items)
    }

    @Test
    fun everyRole_canReadReports() = reportsTest { client ->
        val admin = client.token()
        val site = client.site(admin)
        val visitId = client.validatedVisit(admin, site)
        val roles = listOf(Role.MAINTENANCE_TECHNICIAN, Role.COORDINATOR_TECHNICIAN, Role.ADMINISTRATOR, Role.ADMINISTRATIVE)

        for (role in roles) {
            val token = client.userToken(admin, role)
            assertEquals(HttpStatusCode.OK, client.get("/visits/$visitId/report") { bearerAuth(token) }.status, "report as $role")
            assertEquals(HttpStatusCode.OK, client.get("/visits/$visitId/report/pdf") { bearerAuth(token) }.status, "pdf as $role")
            assertEquals(HttpStatusCode.OK, client.get("/installations/${site.installationId}/reports") { bearerAuth(token) }.status, "list as $role")
        }
    }

    @Test
    fun history_carriesTheReportNumber() = reportsTest { client ->
        val admin = client.token()
        val site = client.site(admin)
        val visitId = client.validatedVisit(admin, site)
        val number = client.get("/visits/$visitId/report") { bearerAuth(admin) }.body<ReportDto>().number

        val history = client.get("/extinguishers/${site.extinguisherId}/history") { bearerAuth(admin) }.body<ExtinguisherHistoryResponse>()

        assertEquals(listOf(number), history.items.map { it.reportNumber })
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
        const val ADMIN_NAME = "Administrator"
    }
}
