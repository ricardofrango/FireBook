package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.config.PlanningConfig
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** When an installation's next maintenance is due ([month] null when unscheduled) and where it stands. */
data class NextMaintenance(val month: YearMonth?, val status: MaintenanceStatus)

/** A maintenance alert; [daysBefore] is set for [AlertKind.BEFORE]. */
data class Alert(val kind: AlertKind, val daysBefore: Int? = null)

/** Months between maintenances. */
val MaintenancePeriodicity.months: Int
    get() = when (this) {
        MaintenancePeriodicity.ANNUAL -> 12
        MaintenancePeriodicity.SEMIANNUAL -> 6
        MaintenancePeriodicity.QUARTERLY -> 3
        MaintenancePeriodicity.MONTHLY -> 1
    }

/**
 * Maintenance planning rules (REQUIREMENTS sections 5.1 and 5.2; decision 25, to confirm):
 * - with a last maintenance and a planned month, the next is the first month of the plan (the planned month, then
 *   every periodicity) at least half a period after the last one, so a maintenance done a little early or late does
 *   not move the plan: annual in September, done in August or November 2026 → September 2027;
 * - with a last maintenance and no planned month, the last one's month plus the periodicity;
 * - with only a planned month, the first month of the plan from the current month;
 * - with neither, it is unscheduled;
 * - overdue when that month has passed.
 */
class MaintenanceSchedule(private val config: PlanningConfig) {

    fun next(installation: Installation, today: LocalDate): NextMaintenance {
        val current = YearMonth.from(today)
        val period = installation.periodicity.months
        val last = installation.lastMaintenanceOn?.let(YearMonth::from)
        val planned = installation.plannedMonth
        val month = when {
            last != null && planned != null -> firstPlanned(planned, period, from = last.plusMonths(period / 2L + 1))
            last != null -> last.plusMonths(period.toLong())
            planned != null -> firstPlanned(planned, period, from = current)
            else -> null
        }
        val status = when {
            month == null -> MaintenanceStatus.UNSCHEDULED
            month < current -> MaintenanceStatus.OVERDUE
            month == current -> MaintenanceStatus.DUE
            else -> MaintenanceStatus.SCHEDULED
        }
        return NextMaintenance(month, status)
    }

    /**
     * Whether a maintenance is due in [month]: the next one, or one of those after it, every periodicity. An overdue
     * one is in no month (it is listed as overdue): once done, the next is counted again from that date.
     */
    fun isDueIn(installation: Installation, next: NextMaintenance, month: YearMonth): Boolean {
        if (next.status == MaintenanceStatus.OVERDUE) return false
        val first = next.month ?: return false
        if (month < first) return false
        return ChronoUnit.MONTHS.between(first, month) % installation.periodicity.months == 0L
    }

    /**
     * The alert for [next] on [today]: a configured number of days before the first day of its month (the nearest one
     * reached), that month, its last day (the deadline), or overdue after it. Null before the first alert.
     */
    fun alert(next: NextMaintenance, today: LocalDate): Alert? {
        val month = next.month ?: return null
        val start = month.atDay(1)
        val end = month.atEndOfMonth()
        return when {
            today.isAfter(end) -> Alert(AlertKind.OVERDUE)
            today == end -> Alert(AlertKind.DEADLINE)
            !today.isBefore(start) -> Alert(AlertKind.MONTH)
            else -> {
                val daysLeft = ChronoUnit.DAYS.between(today, start)
                config.alertDaysBefore.filter { daysLeft <= it }.minOrNull()?.let { Alert(AlertKind.BEFORE, it) }
            }
        }
    }

    private fun firstPlanned(plannedMonth: Int, period: Int, from: YearMonth): YearMonth =
        generateSequence(from) { it.plusMonths(1) }.first { (it.monthValue - plannedMonth).mod(period) == 0 }
}
