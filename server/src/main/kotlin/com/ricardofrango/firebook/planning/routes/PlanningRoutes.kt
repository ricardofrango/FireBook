package com.ricardofrango.firebook.planning.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.visits.domain.VisitRepository
import com.ricardofrango.firebook.visits.routes.VALIDATION_ROLES
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.PlanningView
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.planning.api.AlertDto
import com.ricardofrango.firebook.planning.api.DueExtinguisherResponse
import com.ricardofrango.firebook.planning.api.DueExtinguishersResponse
import com.ricardofrango.firebook.planning.api.PlanningCountsDto
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import com.ricardofrango.firebook.planning.api.PlanningEntryResponse
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
import com.ricardofrango.firebook.planning.domain.DueExtinguisher
import com.ricardofrango.firebook.planning.domain.ListDueExtinguishersUseCase
import com.ricardofrango.firebook.planning.domain.ListPlanningUseCase
import com.ricardofrango.firebook.planning.domain.PlanningEntry
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningSummaryUseCase
import com.ricardofrango.firebook.planning.domain.TechnicianFilter
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.YearMonth
import java.util.UUID

/**
 * Maintenance planning (REQUIREMENTS section 5), for every profile:
 * - `GET /planning?view=month|overdue|unscheduled&year=&month=&query=&city=&municipality=&technician=`: the monthly
 *   listing; `year` and `month` (1 to 12) default to the current month, `technician` is a user ID or `none`;
 * - `GET /planning/summary?technician=`: the dashboard counts for the current month, the alerts, and, for those who
 *   validate visits, how many await validation;
 * - `GET /planning/extinguishers?view=due_soon|overdue&technician=`: "Extintores a vencer".
 */
fun Route.planningRoutes(
    list: ListPlanningUseCase,
    summary: PlanningSummaryUseCase,
    dueExtinguishers: ListDueExtinguishersUseCase,
    visits: VisitRepository,
    users: UserRepository,
    clock: Clock,
) {
    authenticate {
        withRoles(*Role.entries.toTypedArray()) {
            get("/planning") {
                val parameters = call.request.queryParameters
                val view = parameters["view"]?.let { PlanningView.fromId(it) ?: return@get call.respondInvalidRequest("Unknown view") } ?: PlanningView.MONTH
                val current = YearMonth.from(clock.today())
                val year = parameters["year"]?.let { it.toIntOrNull()?.takeIf { y -> y in 2000..2100 } ?: return@get call.respondInvalidRequest("Invalid year") } ?: current.year
                val monthValue = parameters["month"]?.let { it.toIntOrNull()?.takeIf { m -> m in 1..12 } ?: return@get call.respondInvalidRequest("Invalid month") }
                    ?: current.monthValue
                val technician = parameters.technician() ?: return@get call.respondInvalidRequest("Invalid technician")
                val filter = PlanningFilter(parameters["query"], parameters["city"], parameters["municipality"], technician)
                val response = withContext(Dispatchers.IO) {
                    val page = list(view, YearMonth.of(year, monthValue), filter)
                    PlanningListResponse(
                        items = page.entries.map { it.toResponse(users) },
                        total = page.entries.size,
                        counts = PlanningCountsDto(page.monthCount, page.overdueCount, page.unscheduledCount),
                        cities = page.cities,
                        municipalities = page.municipalities,
                    )
                }
                call.respond(response)
            }
            get("/planning/summary") {
                val technician = call.request.queryParameters.technician() ?: return@get call.respondInvalidRequest("Invalid technician")
                val validates = call.principal<UserPrincipal>()?.roles?.any { it in VALIDATION_ROLES } == true
                val response = withContext(Dispatchers.IO) {
                    val result = summary(technician)
                    PlanningSummaryResponse(
                        month = result.month.toString(),
                        dueThisMonth = result.dueThisMonth,
                        overdue = result.overdue,
                        unscheduled = result.unscheduled,
                        extinguishersDue = result.extinguishersDue,
                        visitsAwaitingValidation = if (validates) visits.countSubmitted() else 0,
                        alerts = result.alerts.map { it.toResponse(users) },
                    )
                }
                call.respond(response)
            }
            get("/planning/extinguishers") {
                val overdue = when (call.request.queryParameters["view"]) {
                    null, "due_soon" -> false
                    "overdue" -> true
                    else -> return@get call.respondInvalidRequest("Unknown view")
                }
                val technician = call.request.queryParameters.technician() ?: return@get call.respondInvalidRequest("Invalid technician")
                val response = withContext(Dispatchers.IO) {
                    val all = dueExtinguishers(technician)
                    val (late, soon) = all.partition { it.status == DueStatus.OVERDUE }
                    DueExtinguishersResponse(items = (if (overdue) late else soon).map { it.toResponse() }, dueSoon = soon.size, overdue = late.size)
                }
                call.respond(response)
            }
        }
    }
}

private fun Due.toDto() = DueDto(date?.toString(), status)

private fun DueExtinguisher.toResponse() = DueExtinguisherResponse(
    id = extinguisher.id.toString(),
    number = extinguisher.number,
    agent = extinguisher.agent,
    agentDescription = extinguisher.agentDescription,
    capacity = extinguisher.capacity,
    capacityUnit = extinguisher.capacityUnit,
    installation = InstallationRefDto(
        plannable.installation.id.toString(), plannable.installation.name, plannable.installation.customerId.toString(), plannable.customerName,
    ),
    city = plannable.installation.address.city,
    nextHydraulicTest = nextHydraulicTest.toDto(),
    nextCharge = nextCharge.toDto(),
    status = status,
    dueOn = dueOn.toString(),
)

/** Any technician when absent, none for `none`, otherwise a user ID; null when it is not one. */
private fun Parameters.technician(): TechnicianFilter? = when (val value = this["technician"]?.trim()) {
    null, "" -> TechnicianFilter.Any
    "none" -> TechnicianFilter.None
    else -> runCatching { UUID.fromString(value) }.getOrNull()?.let { TechnicianFilter.Is(it) }
}

private suspend fun ApplicationCall.respondInvalidRequest(message: String) =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, message))

private fun PlanningEntry.toResponse(users: UserRepository): PlanningEntryResponse {
    val i = plannable.installation
    return PlanningEntryResponse(
        installationId = i.id.toString(),
        installationName = i.name,
        customerId = i.customerId.toString(),
        customerNumber = plannable.customerNumber,
        customerName = plannable.customerName,
        customerStatus = plannable.customerStatus,
        city = i.address.city,
        municipality = i.address.municipality,
        technician = i.usualTechnicianId?.let { id -> UserRefDto(id.toString(), users.findById(id)?.name.orEmpty()) },
        periodicity = i.periodicity,
        plannedMonth = i.plannedMonth,
        lastMaintenanceOn = i.lastMaintenanceOn?.toString(),
        nextMaintenance = NextMaintenanceDto(next.month?.toString(), next.status),
        alert = alert?.let { AlertDto(it.kind, it.daysBefore) },
        activeExtinguishers = plannable.activeExtinguishers,
        visitStatus = visitStatus,
    )
}
