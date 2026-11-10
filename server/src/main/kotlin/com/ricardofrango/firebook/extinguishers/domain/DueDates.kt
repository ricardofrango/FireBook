package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.config.MaintenanceIntervals
import com.ricardofrango.firebook.extinguishers.DueStatus
import java.time.LocalDate

/** When an operation is next due, and how close that is. */
data class Due(val date: LocalDate?, val status: DueStatus)

/**
 * Next hydraulic test and charge from the configured [intervals] (REQUIREMENTS sections 5 and 6.2, decision 13 to
 * confirm): the hydraulic test counts from the last one, or the manufacturing date; the charge from the last one, or
 * the date it entered service, or the manufacturing date.
 */
class DueDates(private val intervals: MaintenanceIntervals) {

    fun nextHydraulicTest(extinguisher: Extinguisher, today: LocalDate): Due =
        due((extinguisher.lastHydraulicTestOn ?: extinguisher.manufacturedOn)?.plusYears(intervals.hydraulicTestYears.toLong()), today)

    fun nextCharge(extinguisher: Extinguisher, today: LocalDate): Due =
        due(
            (extinguisher.lastChargeOn ?: extinguisher.inServiceOn ?: extinguisher.manufacturedOn)?.plusYears(intervals.chargeYears.toLong()),
            today,
        )

    private fun due(date: LocalDate?, today: LocalDate): Due = when {
        date == null -> Due(null, DueStatus.UNKNOWN)
        date.isBefore(today) -> Due(date, DueStatus.OVERDUE)
        !date.isAfter(today.plusDays(intervals.dueWarningDays.toLong())) -> Due(date, DueStatus.DUE_SOON)
        else -> Due(date, DueStatus.OK)
    }
}
