package com.ricardofrango.firebook.visits.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.InstallationReportsResponse
import com.ricardofrango.firebook.visits.api.ReportDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import com.ricardofrango.firebook.visits.domain.Report
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class VisitsRepositoryReportTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun repository(answer: (HttpRequestData) -> Pair<HttpStatusCode, ByteArray>, contentType: String = "application/json"): VisitsRepositoryImpl {
        val engine = MockEngine { request ->
            requests += request
            val (status, body) = answer(request)
            respond(body, status, headersOf(HttpHeaders.ContentType, contentType))
        }
        val sessionStore = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))
        // A 503 on a read is retried: no wait between the tries
        val client = createHttpClient(AppConfig(Environment.DEV, "http://api.test"), sessionStore, AppSession("app"), engine, coldStartRetryDelayMs = 1)
        return VisitsRepositoryImpl(client)
    }

    private val reportDto = ReportDto(
        visitId = "v1", number = "PROV 2026/0001", provisional = true, issuedAt = "2026-12-18T10:30:00Z", issuedBy = UserRefDto("u2", "Rui Costa"),
        visitDate = "2026-12-17", fileName = "RIME_PROV2026-0001_1042_2026-12-17.pdf", approved = 5, rejected = 1,
    )

    private val report = Report(
        visitId = "v1", number = "PROV 2026/0001", provisional = true, issuedAt = "2026-12-18T10:30:00Z", issuedByName = "Rui Costa",
        visitDate = "2026-12-17", fileName = "RIME_PROV2026-0001_1042_2026-12-17.pdf", approved = 5, rejected = 1,
    )

    private fun visitJson(report: ReportDto?) = ApiJson.encodeToString(
        VisitResponse(
            id = "v1", installation = VisitInstallationDto("i1", "Forno", "c1", "Padaria", "1042"), status = VisitStatus.VALIDATED,
            workshop = WorkshopDto("w1", WorkshopKind.FIXED, "Oficina fixa"), technician = UserRefDto("u1", "Ana"),
            openedAt = "2026-12-17T09:00:00Z", visitDate = "2026-12-17", extinguishers = emptyList(), blockers = emptyList(),
            rejectionReasons = emptyList(), report = report,
        ),
    ).encodeToByteArray()

    @Test
    fun visit_mapsTheReport() = runTest {
        val loaded = assertIs<LoadResult.Loaded<com.ricardofrango.firebook.visits.domain.Visit>>(
            repository({ HttpStatusCode.OK to visitJson(reportDto) }).visit("v1"),
        ).value
        assertEquals(report, loaded.report)

        val without = assertIs<LoadResult.Loaded<com.ricardofrango.firebook.visits.domain.Visit>>(
            repository({ HttpStatusCode.OK to visitJson(null) }).visit("v1"),
        ).value
        assertNull(without.report)
    }

    @Test
    fun installationReports_mapsTheList() = runTest {
        val body = ApiJson.encodeToString(InstallationReportsResponse(listOf(reportDto))).encodeToByteArray()

        val result = repository({ HttpStatusCode.OK to body }).installationReports("i1")

        assertEquals(LoadResult.Loaded(listOf(report)), result)
        assertEquals("/installations/i1/reports", requests.single().url.encodedPath)
    }

    @Test
    fun reportPdf_returnsTheBytes() = runTest {
        val pdf = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x00, -1)

        val result = repository({ HttpStatusCode.OK to pdf }, contentType = "application/pdf").reportPdf("v1")

        assertContentEquals(pdf, assertIs<LoadResult.Loaded<ByteArray>>(result).value)
        assertEquals("/visits/v1/report/pdf", requests.single().url.encodedPath)
    }

    @Test
    fun reportPdf_503_isAServerError() = runTest {
        val body = """{"code":"storage_unavailable","message":"x"}""".encodeToByteArray()

        assertEquals(LoadResult.UnexpectedError, repository({ HttpStatusCode.ServiceUnavailable to body }).reportPdf("v1"))
        assertEquals(LoadResult.NotFound, repository({ HttpStatusCode.NotFound to body }).reportPdf("v1"))
    }
}
