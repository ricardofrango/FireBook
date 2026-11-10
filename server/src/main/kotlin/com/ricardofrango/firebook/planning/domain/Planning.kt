package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.PlanningView
import java.time.Clock
import java.time.YearMonth
import java.util.UUID

/** An installation that needs maintenance: active, of a customer that is not inactive (blocked ones stay planned). */
data class PlannableInstallation(
    val installation: Installation,
    val customerNumber: String,
    val customerName: String,
    val customerStatus: CustomerStatus,
    /** Extinguishers in service there. */
    val activeExtinguishers: Int,
)

interface PlanningRepository {
    fun plannable(): List<PlannableInstallation>
}

/** Which usual technician to show: any, none, or one. */
sealed interface TechnicianFilter {
    data object Any : TechnicianFilter
    data object None : TechnicianFilter
    data class Is(val id: UUID) : TechnicianFilter
}

/** Filters of the monthly listing (REQUIREMENTS section 5.3). Text matches ignore case. */
data class PlanningFilter(
    /** Customer name or number, or installation name, containing this. */
    val query: String? = null,
    val city: String? = null,
    val municipality: String? = null,
    val technician: TechnicianFilter = TechnicianFilter.Any,
)

/** An installation in the listing, with its next maintenance and alert. */
data class PlanningEntry(val plannable: PlannableInstallation, val next: NextMaintenance, val alert: Alert?)

private fun PlannableInstallation.matches(filter: PlanningFilter): Boolean {
    val i = installation
    val text = filter.query?.trim()?.takeIf { it.isNotEmpty() }
    if (text != null && listOf(customerName, customerNumber, i.name).none { it.contains(text, ignoreCase = true) }) return false
    if (!filter.city.isNullOrBlank() && !i.address.city.equals(filter.city.trim(), ignoreCase = true)) return false
    if (!filter.municipality.isNullOrBlank() && !i.address.municipality.equals(filter.municipality.trim(), ignoreCase = true)) return false
    return when (val t = filter.technician) {
        TechnicianFilter.Any -> true
        TechnicianFilter.None -> i.usualTechnicianId == null
        is TechnicianFilter.Is -> i.usualTechnicianId == t.id
    }
}

private val byCustomerThenInstallation = compareBy<PlanningEntry>({ it.plannable.customerName.lowercase() }, { it.plannable.installation.name.lowercase() })

/**
 * The monthly listing (REQUIREMENTS section 5.3): installations due in [month], those overdue (oldest first), or
 * those unscheduled, with [filter].
 */
class ListPlanningUseCase(private val planning: PlanningRepository, private val schedule: MaintenanceSchedule, private val clock: Clock) {
    operator fun invoke(view: PlanningView, month: YearMonth, filter: PlanningFilter): List<PlanningEntry> {
        val today = clock.today()
        val entries = planning.plannable().filter { it.matches(filter) }.map { p ->
            val next = schedule.next(p.installation, today)
            PlanningEntry(p, next, schedule.alert(next, today))
        }
        return when (view) {
            PlanningView.MONTH -> entries.filter { schedule.isDueIn(it.plannable.installation, it.next, month) }.sortedWith(byCustomerThenInstallation)
            PlanningView.OVERDUE -> entries.filter { it.next.status == MaintenanceStatus.OVERDUE }
                .sortedWith(compareBy<PlanningEntry> { it.next.month }.then(byCustomerThenInstallation))
            PlanningView.UNSCHEDULED -> entries.filter { it.next.status == MaintenanceStatus.UNSCHEDULED }.sortedWith(byCustomerThenInstallation)
        }
    }
}

/** The dashboard (REQUIREMENTS sections 5.2 and 12.2): counts for the current month, and alerts. */
data class PlanningSummary(
    val month: YearMonth,
    val dueThisMonth: Int,
    val overdue: Int,
    val unscheduled: Int,
    val extinguishersDue: Int,
    val alerts: List<PlanningEntry>,
)

class PlanningSummaryUseCase(
    private val planning: PlanningRepository,
    private val extinguishers: ExtinguisherRepository,
    private val schedule: MaintenanceSchedule,
    private val dueDates: DueDates,
    private val clock: Clock,
) {
    operator fun invoke(technician: TechnicianFilter): PlanningSummary {
        val today = clock.today()
        val entries = planning.plannable().filter { it.matches(PlanningFilter(technician = technician)) }.map { p ->
            val next = schedule.next(p.installation, today)
            PlanningEntry(p, next, schedule.alert(next, today))
        }
        val installationIds = entries.map { it.plannable.installation.id }.toSet()
        val warned = setOf(DueStatus.DUE_SOON, DueStatus.OVERDUE)
        val extinguishersDue = extinguishers.findActive().count { e ->
            e.installationId in installationIds &&
                (dueDates.nextHydraulicTest(e, today).status in warned || dueDates.nextCharge(e, today).status in warned)
        }
        return PlanningSummary(
            month = YearMonth.from(today),
            dueThisMonth = entries.count { it.next.status == MaintenanceStatus.DUE },
            overdue = entries.count { it.next.status == MaintenanceStatus.OVERDUE },
            unscheduled = entries.count { it.next.status == MaintenanceStatus.UNSCHEDULED },
            extinguishersDue = extinguishersDue,
            alerts = entries.filter { it.alert != null }.sortedWith(
                compareBy<PlanningEntry>({ it.alert!!.urgency() }, { it.next.month }, { it.alert!!.daysBefore ?: 0 }).then(byCustomerThenInstallation),
            ),
        )
    }
}

/** Most urgent first: overdue, deadline today, month started, then days before. */
private fun Alert.urgency(): Int = when (kind) {
    AlertKind.OVERDUE -> 0
    AlertKind.DEADLINE -> 1
    AlertKind.MONTH -> 2
    AlertKind.BEFORE -> 3
}
