package com.ricardofrango.firebook.planning.data

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.InstallationRef
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import com.ricardofrango.firebook.planning.api.DueExtinguishersResponse
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import com.ricardofrango.firebook.planning.api.PlanningEntryResponse
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
import com.ricardofrango.firebook.planning.domain.DueExtinguisher
import com.ricardofrango.firebook.planning.domain.DueExtinguishersPage
import com.ricardofrango.firebook.planning.domain.MaintenanceAlert
import com.ricardofrango.firebook.planning.domain.NextMaintenance
import com.ricardofrango.firebook.planning.domain.PlanningEntry
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningPage
import com.ricardofrango.firebook.planning.domain.PlanningRepository
import com.ricardofrango.firebook.planning.domain.PlanningSummary
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode

/** [PlanningRepository] backed by the server's `/planning` endpoints. */
class PlanningRepositoryImpl(private val client: HttpClient) : PlanningRepository {

    override suspend fun list(view: PlanningView, month: CalendarMonth, filter: PlanningFilter): LoadResult<PlanningPage> =
        load<PlanningListResponse, PlanningPage>({
            client.get("planning") {
                parameter("view", view.id)
                parameter("year", month.year)
                parameter("month", month.month)
                if (filter.query.isNotEmpty()) parameter("query", filter.query)
                filter.city?.let { parameter("city", it) }
                filter.municipality?.let { parameter("municipality", it) }
                technician(filter.technician)
            }
        }) { page ->
            PlanningPage(page.items.map { it.toDomain() }, page.counts.month, page.counts.overdue, page.counts.unscheduled, page.cities, page.municipalities)
        }

    override suspend fun summary(technician: TechnicianChoice): LoadResult<PlanningSummary> =
        load<PlanningSummaryResponse, PlanningSummary>({ client.get("planning/summary") { technician(technician) } }) { s ->
            PlanningSummary(
                month = CalendarMonth.parse(s.month) ?: error("Invalid month ${s.month}"),
                dueThisMonth = s.dueThisMonth,
                overdue = s.overdue,
                unscheduled = s.unscheduled,
                extinguishersDue = s.extinguishersDue,
                alerts = s.alerts.map { it.toDomain() },
                visitsAwaitingValidation = s.visitsAwaitingValidation,
            )
        }

    override suspend fun dueExtinguishers(overdue: Boolean, technician: TechnicianChoice): LoadResult<DueExtinguishersPage> =
        load<DueExtinguishersResponse, DueExtinguishersPage>({
            client.get("planning/extinguishers") {
                parameter("view", if (overdue) "overdue" else "due_soon")
                technician(technician)
            }
        }) { page ->
            DueExtinguishersPage(
                items = page.items.map { e ->
                    DueExtinguisher(
                        id = e.id, number = e.number, agent = e.agent, agentDescription = e.agentDescription,
                        capacity = e.capacity, capacityUnit = e.capacityUnit,
                        installation = InstallationRef(e.installation.id, e.installation.name, e.installation.customerId, e.installation.customerName),
                        city = e.city,
                        nextHydraulicTest = Due(e.nextHydraulicTest.date?.let(CalendarDate::parseIso), e.nextHydraulicTest.status),
                        nextCharge = Due(e.nextCharge.date?.let(CalendarDate::parseIso), e.nextCharge.status),
                        status = e.status,
                        dueOn = CalendarDate.parseIso(e.dueOn) ?: error("Invalid date ${e.dueOn}"),
                    )
                },
                dueSoon = page.dueSoon,
                overdue = page.overdue,
            )
        }

    private fun HttpRequestBuilder.technician(choice: TechnicianChoice) {
        when (choice) {
            TechnicianChoice.Any -> Unit
            TechnicianChoice.None -> parameter("technician", "none")
            is TechnicianChoice.Is -> parameter("technician", choice.id)
        }
    }

    private suspend inline fun <reified B, T> load(noinline request: suspend () -> HttpResponse, map: (B) -> T): LoadResult<T> {
        val response = sendOrNull(request) ?: return LoadResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<B>()?.let { runCatching { map(it) }.getOrNull() }?.let { LoadResult.Loaded(it) } ?: LoadResult.UnexpectedError
            HttpStatusCode.NotFound -> LoadResult.NotFound
            else -> LoadResult.UnexpectedError
        }
    }
}

internal fun NextMaintenanceDto.toDomain() = NextMaintenance(month?.let(CalendarMonth::parse), status)

private fun PlanningEntryResponse.toDomain() = PlanningEntry(
    installationId = installationId,
    installationName = installationName,
    customerId = customerId,
    customerNumber = customerNumber,
    customerName = customerName,
    customerStatus = customerStatus,
    city = city,
    municipality = municipality,
    technician = technician?.let { UserRef(it.id, it.name) },
    lastMaintenanceOn = lastMaintenanceOn?.let(CalendarDate::parseIso),
    nextMaintenance = nextMaintenance.toDomain(),
    alert = alert?.let { MaintenanceAlert(it.kind, it.daysBefore) },
    activeExtinguishers = activeExtinguishers,
    visitStatus = visitStatus,
)
