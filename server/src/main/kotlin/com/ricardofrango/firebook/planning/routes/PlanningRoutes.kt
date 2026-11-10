package com.ricardofrango.firebook.planning.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.PlanningView
import com.ricardofrango.firebook.planning.api.AlertDto
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import com.ricardofrango.firebook.planning.api.PlanningEntryResponse
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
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
 * - `GET /planning/summary?technician=`: the dashboard counts for the current month and the alerts.
 */
fun Route.planningRoutes(list: ListPlanningUseCase, summary: PlanningSummaryUseCase, users: UserRepository, clock: Clock) {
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
                val entries = withContext(Dispatchers.IO) { list(view, YearMonth.of(year, monthValue), filter).map { it.toResponse(users) } }
                call.respond(PlanningListResponse(entries, entries.size))
            }
            get("/planning/summary") {
                val technician = call.request.queryParameters.technician() ?: return@get call.respondInvalidRequest("Invalid technician")
                val response = withContext(Dispatchers.IO) {
                    val result = summary(technician)
                    PlanningSummaryResponse(
                        month = result.month.toString(),
                        dueThisMonth = result.dueThisMonth,
                        overdue = result.overdue,
                        unscheduled = result.unscheduled,
                        extinguishersDue = result.extinguishersDue,
                        alerts = result.alerts.map { it.toResponse(users) },
                    )
                }
                call.respond(response)
            }
        }
    }
}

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
    )
}
