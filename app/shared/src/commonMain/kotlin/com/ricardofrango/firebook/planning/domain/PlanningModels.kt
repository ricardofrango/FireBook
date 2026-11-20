package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.InstallationRef
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.PlanningVisitStatus

/** When an installation's next maintenance is due ([month] null when unscheduled) and where it stands. */
data class NextMaintenance(val month: CalendarMonth?, val status: MaintenanceStatus)

/** A maintenance alert; [daysBefore] is set for [AlertKind.BEFORE]. */
data class MaintenanceAlert(val kind: AlertKind, val daysBefore: Int? = null)

/** An installation in the monthly listing or in the dashboard alerts. */
data class PlanningEntry(
    val installationId: String,
    val installationName: String,
    val customerId: String,
    val customerNumber: String,
    val customerName: String,
    val customerStatus: CustomerStatus,
    val city: String?,
    val municipality: String?,
    val technician: UserRef?,
    val lastMaintenanceOn: CalendarDate?,
    val nextMaintenance: NextMaintenance,
    val alert: MaintenanceAlert?,
    val activeExtinguishers: Int,
    /** The latest visit this month, if any. */
    val visitStatus: PlanningVisitStatus? = null,
)

/** The listing's chosen view, how many each view has, and the cities and municipalities to filter by. */
data class PlanningPage(
    val items: List<PlanningEntry>,
    val monthCount: Int,
    val overdueCount: Int,
    val unscheduledCount: Int,
    val cities: List<String>,
    val municipalities: List<String>,
)

/** The dashboard: the current month's counts and the alerts, most urgent first. */
data class PlanningSummary(
    val month: CalendarMonth,
    val dueThisMonth: Int,
    val overdue: Int,
    val unscheduled: Int,
    val extinguishersDue: Int,
    val alerts: List<PlanningEntry>,
    /** Visits submitted and not yet validated; 0 for profiles that do not validate. */
    val visitsAwaitingValidation: Int = 0,
)

/** Which usual technician to show: any, none, or one (by user ID). */
sealed interface TechnicianChoice {
    data object Any : TechnicianChoice
    data object None : TechnicianChoice
    data class Is(val id: String) : TechnicianChoice
}

/** Which installations the listing shows. */
enum class PlanningView(val id: String) { MONTH("month"), OVERDUE("overdue"), UNSCHEDULED("unscheduled") }

/** Filters of the listing. Empty text means no filter. */
data class PlanningFilter(
    val query: String = "",
    val city: String? = null,
    val municipality: String? = null,
    val technician: TechnicianChoice = TechnicianChoice.Any,
) {
    /** How many filters other than the search are set, for the badge on the filter button. */
    val count: Int get() = listOf(city != null, municipality != null, technician != TechnicianChoice.Any).count { it }
}

/** An active extinguisher with a hydraulic test or charge due soon or overdue. */
data class DueExtinguisher(
    val id: String,
    val number: String,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val installation: InstallationRef,
    val city: String?,
    val nextHydraulicTest: Due,
    val nextCharge: Due,
    val status: DueStatus,
    val dueOn: CalendarDate,
)

/** "Extintores a vencer": the chosen view's items and how many each view has. */
data class DueExtinguishersPage(val items: List<DueExtinguisher>, val dueSoon: Int, val overdue: Int)
