package com.ricardofrango.firebook.planning.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.api.AlertDto
import com.ricardofrango.firebook.planning.api.DueExtinguisherResponse
import com.ricardofrango.firebook.planning.api.DueExtinguishersResponse
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import com.ricardofrango.firebook.planning.api.PlanningCountsDto
import com.ricardofrango.firebook.planning.api.PlanningEntryResponse
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
import com.ricardofrango.firebook.planning.domain.DueExtinguishersPage
import com.ricardofrango.firebook.planning.domain.MaintenanceAlert
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningPage
import com.ricardofrango.firebook.planning.domain.PlanningSummary
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PlanningRepositoryImplTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { error("No response set") }

    private fun repository(): PlanningRepositoryImpl {
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return PlanningRepositoryImpl(createHttpClient(AppConfig(Environment.DEV, "http://api.test"), SessionStore(InMemoryTokenStorage(SessionTokens("a", "r"))), AppSession("app"), engine))
    }

    private fun MockRequestHandleScope.json(body: String) = respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))

    private val entry = PlanningEntryResponse(
        installationId = "i1", installationName = "Armazém", customerId = "c1", customerNumber = "1042", customerName = "Silva",
        customerStatus = CustomerStatus.BLOCKED, city = "Porto", municipality = null, technician = UserRefDto("u1", "Bruno"),
        periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = 9, lastMaintenanceOn = "2025-09-15",
        nextMaintenance = NextMaintenanceDto("2026-09", MaintenanceStatus.OVERDUE), alert = AlertDto(AlertKind.OVERDUE), activeExtinguishers = 4,
    )

    @Test
    fun list_sendsTheViewMonthAndFilters() = runTest {
        handler = { json(ApiJson.encodeToString(PlanningListResponse(listOf(entry), 1, PlanningCountsDto(3, 1, 2), listOf("Porto"), listOf("Maia")))) }

        val page = assertIs<LoadResult.Loaded<PlanningPage>>(
            repository().list(PlanningView.OVERDUE, CalendarMonth(2026, 11), PlanningFilter("silva", "Porto", null, TechnicianChoice.None)),
        ).value

        val parameters = requests.single().url.parameters
        assertEquals("overdue", parameters["view"])
        assertEquals("2026", parameters["year"])
        assertEquals("11", parameters["month"])
        assertEquals("silva", parameters["query"])
        assertEquals("Porto", parameters["city"])
        assertEquals("none", parameters["technician"])
        assertEquals(null, parameters["municipality"])
        assertEquals(listOf(3, 1, 2), listOf(page.monthCount, page.overdueCount, page.unscheduledCount))
        val item = page.items.single()
        assertEquals(CalendarMonth(2026, 9), item.nextMaintenance.month)
        assertEquals(CalendarDate(2025, 9, 15), item.lastMaintenanceOn)
        assertEquals(MaintenanceAlert(AlertKind.OVERDUE), item.alert)
    }

    @Test
    fun summary_andDueExtinguishers() = runTest {
        handler = { json(ApiJson.encodeToString(PlanningSummaryResponse("2026-11", 4, 1, 2, 3, listOf(entry)))) }
        val summary = assertIs<LoadResult.Loaded<PlanningSummary>>(repository().summary(TechnicianChoice.Is("u1"))).value
        assertEquals(CalendarMonth(2026, 11), summary.month)
        assertEquals("u1", requests.last().url.parameters["technician"])

        handler = {
            json(
                ApiJson.encodeToString(
                    DueExtinguishersResponse(
                        listOf(
                            DueExtinguisherResponse(
                                "e1", "07", ExtinguisherAgent.CO2, null, 5.0, null, InstallationRefDto("i1", "Armazém", "c1", "Silva"), "Porto",
                                DueDto("2027-01-12", DueStatus.DUE_SOON), DueDto(null, DueStatus.UNKNOWN), DueStatus.DUE_SOON, "2027-01-12",
                            ),
                        ),
                        dueSoon = 1, overdue = 2,
                    ),
                ),
            )
        }
        val due = assertIs<LoadResult.Loaded<DueExtinguishersPage>>(repository().dueExtinguishers(overdue = false, TechnicianChoice.Any)).value
        assertEquals("/planning/extinguishers", requests.last().url.encodedPath)
        assertEquals("due_soon", requests.last().url.parameters["view"])
        assertEquals(CalendarDate(2027, 1, 12), due.items.single().dueOn)
        assertEquals(2, due.overdue)
    }

    @Test
    fun noConnection() = runTest {
        handler = { throw RuntimeException("offline") }
        assertEquals(LoadResult.NoConnection, repository().summary(TechnicianChoice.Any))
    }
}
