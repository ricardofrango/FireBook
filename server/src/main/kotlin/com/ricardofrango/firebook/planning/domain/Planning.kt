package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import com.ricardofrango.firebook.planning.PlanningView
import java.time.Clock
import java.time.LocalDate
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

    /**
     * The latest visit of each installation this [month]: being carried out, awaiting validation, or validated. An
     * installation with several keeps the most advanced one of these, in that order of precedence.
     */
    fun visitStatuses(month: YearMonth): Map<UUID, PlanningVisitStatus>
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
data class PlanningEntry(
    val plannable: PlannableInstallation,
    val next: NextMaintenance,
    val alert: Alert?,
    val visitStatus: PlanningVisitStatus? = null,
)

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

/** The listing's chosen view, how many each view has, and the cities and municipalities to filter by. */
data class PlanningPage(
    val entries: List<PlanningEntry>,
    val monthCount: Int,
    val overdueCount: Int,
    val unscheduledCount: Int,
    val cities: List<String>,
    val municipalities: List<String>,
)

/**
 * The monthly listing (REQUIREMENTS section 5.3): installations due in [month], those overdue (oldest first), or
 * those unscheduled, with [filter]; with the counts of all three views, so the tabs can show them.
 */
class ListPlanningUseCase(private val planning: PlanningRepository, private val schedule: MaintenanceSchedule, private val clock: Clock) {
    operator fun invoke(view: PlanningView, month: YearMonth, filter: PlanningFilter): PlanningPage {
        val today = clock.today()
        val all = planning.plannable()
        val visits = planning.visitStatuses(YearMonth.from(today))
        val entries = all.filter { it.matches(filter) }.map { p ->
            val next = schedule.next(p.installation, today)
            PlanningEntry(p, next, schedule.alert(next, today), visits[p.installation.id])
        }
        // Validated this month, the installation's next maintenance is in a later year, but the month still shows it
        val validatedThisMonth = month == YearMonth.from(today)
        val inMonth = entries.filter {
            schedule.isDueIn(it.plannable.installation, it.next, month) || (validatedThisMonth && it.visitStatus == PlanningVisitStatus.VALIDATED)
        }.sortedWith(byCustomerThenInstallation)
        val overdue = entries.filter { it.next.status == MaintenanceStatus.OVERDUE }
            .sortedWith(compareBy<PlanningEntry> { it.next.month }.then(byCustomerThenInstallation))
        val unscheduled = entries.filter { it.next.status == MaintenanceStatus.UNSCHEDULED }.sortedWith(byCustomerThenInstallation)
        fun distinct(values: List<String?>) = values.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
        return PlanningPage(
            entries = when (view) {
                PlanningView.MONTH -> inMonth
                PlanningView.OVERDUE -> overdue
                PlanningView.UNSCHEDULED -> unscheduled
            },
            monthCount = inMonth.size,
            overdueCount = overdue.size,
            unscheduledCount = unscheduled.size,
            cities = distinct(all.map { it.installation.address.city }),
            municipalities = distinct(all.map { it.installation.address.municipality }),
        )
    }
}

/** An active extinguisher with a hydraulic test or charge due soon or overdue, in a planned installation. */
data class DueExtinguisher(
    val extinguisher: Extinguisher,
    val plannable: PlannableInstallation,
    val nextHydraulicTest: Due,
    val nextCharge: Due,
    /** Overdue when either is overdue, otherwise due soon. */
    val status: DueStatus,
    /** The earliest of the dates that are due soon or overdue. */
    val dueOn: LocalDate,
)

/**
 * "Extintores a vencer": active extinguishers of planned installations (of [technician]) whose hydraulic test or
 * charge is due soon or overdue, earliest first.
 */
class ListDueExtinguishersUseCase(
    private val planning: PlanningRepository,
    private val extinguishers: ExtinguisherRepository,
    private val dueDates: DueDates,
    private val clock: Clock,
) {
    operator fun invoke(technician: TechnicianFilter): List<DueExtinguisher> {
        val today = clock.today()
        val installations = planning.plannable().filter { it.matches(PlanningFilter(technician = technician)) }.associateBy { it.installation.id }
        val warned = setOf(DueStatus.DUE_SOON, DueStatus.OVERDUE)
        return extinguishers.findActive().mapNotNull { e ->
            val plannable = installations[e.installationId] ?: return@mapNotNull null
            val test = dueDates.nextHydraulicTest(e, today)
            val charge = dueDates.nextCharge(e, today)
            val dates = listOf(test, charge).filter { it.status in warned }.mapNotNull { it.date }
            if (dates.isEmpty()) return@mapNotNull null
            val status = if (test.status == DueStatus.OVERDUE || charge.status == DueStatus.OVERDUE) DueStatus.OVERDUE else DueStatus.DUE_SOON
            DueExtinguisher(e, plannable, test, charge, status, dates.min())
        }.sortedWith(compareBy({ it.dueOn }, { it.plannable.customerName.lowercase() }, { it.extinguisher.number }))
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
    private val schedule: MaintenanceSchedule,
    private val dueExtinguishers: ListDueExtinguishersUseCase,
    private val clock: Clock,
) {
    operator fun invoke(technician: TechnicianFilter): PlanningSummary {
        val today = clock.today()
        val entries = planning.plannable().filter { it.matches(PlanningFilter(technician = technician)) }.map { p ->
            val next = schedule.next(p.installation, today)
            PlanningEntry(p, next, schedule.alert(next, today))
        }
        val extinguishersDue = dueExtinguishers(technician).size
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
