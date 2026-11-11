package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.config.PlanningConfig
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.test.*

fun testInstallation(
    periodicity: MaintenancePeriodicity = MaintenancePeriodicity.ANNUAL,
    plannedMonth: Int? = 9,
    lastMaintenanceOn: String? = null,
    name: String = "Armazém A",
    customerId: UUID = UUID.randomUUID(),
    technicianId: UUID? = null,
    city: String? = "Porto",
): Installation {
    val now = Instant.parse("2026-11-10T10:00:00Z")
    val user = UUID.randomUUID()
    return Installation(
        id = UUID.randomUUID(), customerId = customerId, name = name, address = Address("Rua 1", null, city, "Matosinhos", null),
        building = null, block = null, floor = null, zone = null, latitude = null, longitude = null,
        accessInstructions = null, siteContactName = null, siteContactPhone = null,
        periodicity = periodicity, plannedMonth = plannedMonth, usualTechnicianId = technicianId,
        status = InstallationStatus.ACTIVE, technicalNotes = null, audit = AuditInfo(now, user, now, user),
        lastMaintenanceOn = lastMaintenanceOn?.let(LocalDate::parse),
    )
}

class MaintenanceScheduleTest {
    private val schedule = MaintenanceSchedule(PlanningConfig(listOf(60, 30)))
    private val today = LocalDate.parse("2026-11-10")

    private fun next(periodicity: MaintenancePeriodicity = MaintenancePeriodicity.ANNUAL, planned: Int? = 9, last: String? = null) =
        schedule.next(testInstallation(periodicity, planned, last), today)

    @Test
    fun annualWithPlannedMonth_keepsThePlanWhenDoneEarlyOrLate() {
        assertEquals(YearMonth.of(2026, 9), next(last = "2025-09-15").month)
        assertEquals(YearMonth.of(2026, 9), next(last = "2025-11-20").month)
        assertEquals(YearMonth.of(2027, 9), next(last = "2026-08-30").month)
        assertEquals(YearMonth.of(2027, 9), next(last = "2026-09-02").month)
    }

    @Test
    fun otherPeriodicities() {
        // Semiannual planned in March: March and September
        assertEquals(YearMonth.of(2026, 9), next(MaintenancePeriodicity.SEMIANNUAL, 3, "2026-03-10").month)
        assertEquals(YearMonth.of(2027, 3), next(MaintenancePeriodicity.SEMIANNUAL, 3, "2026-09-10").month)
        // Quarterly planned in January: January, April, July, October
        assertEquals(YearMonth.of(2026, 4), next(MaintenancePeriodicity.QUARTERLY, 1, "2026-01-10").month)
        assertEquals(YearMonth.of(2027, 1), next(MaintenancePeriodicity.QUARTERLY, 1, "2026-10-05").month)
        assertEquals(YearMonth.of(2026, 12), next(MaintenancePeriodicity.MONTHLY, 1, "2026-11-03").month)
    }

    @Test
    fun withoutPlannedMonth_countsThePeriodFromTheLast() {
        assertEquals(YearMonth.of(2027, 2), next(planned = null, last = "2026-02-20").month)
        assertEquals(YearMonth.of(2026, 5), next(MaintenancePeriodicity.SEMIANNUAL, null, "2025-11-01").month)
    }

    @Test
    fun withoutLastMaintenance_usesThePlanFromThisMonth_orIsUnscheduled() {
        assertEquals(NextMaintenance(YearMonth.of(2027, 9), MaintenanceStatus.SCHEDULED), next())
        assertEquals(NextMaintenance(YearMonth.of(2026, 11), MaintenanceStatus.DUE), next(planned = 11))
        assertEquals(NextMaintenance(null, MaintenanceStatus.UNSCHEDULED), next(planned = null))
    }

    @Test
    fun status() {
        assertEquals(MaintenanceStatus.OVERDUE, next(last = "2025-09-15").status)
        assertEquals(MaintenanceStatus.DUE, next(planned = 11, last = "2025-11-02").status)
        assertEquals(MaintenanceStatus.SCHEDULED, next(last = "2026-09-15").status)
    }

    @Test
    fun alerts() {
        fun alert(month: String, on: String) = schedule.alert(NextMaintenance(YearMonth.parse(month), MaintenanceStatus.SCHEDULED), LocalDate.parse(on))

        // 1 March 2027 is 60 days after 31 December 2026 and 30 days after 30 January 2027
        assertNull(alert("2027-03", "2026-12-30"))
        assertEquals(Alert(AlertKind.BEFORE, 60), alert("2027-03", "2026-12-31"))
        assertEquals(Alert(AlertKind.BEFORE, 60), alert("2027-03", "2027-01-29"))
        assertEquals(Alert(AlertKind.BEFORE, 30), alert("2027-03", "2027-01-30"))
        assertEquals(Alert(AlertKind.MONTH), alert("2027-03", "2027-03-01"))
        assertEquals(Alert(AlertKind.DEADLINE), alert("2027-03", "2027-03-31"))
        assertEquals(Alert(AlertKind.OVERDUE), alert("2027-03", "2027-04-01"))
        assertNull(schedule.alert(NextMaintenance(null, MaintenanceStatus.UNSCHEDULED), today))
    }

    @Test
    fun dueInLaterMonths_everyPeriod() {
        val installation = testInstallation(MaintenancePeriodicity.QUARTERLY, 1, "2026-10-05")
        val next = schedule.next(installation, today)

        assertTrue(schedule.isDueIn(installation, next, YearMonth.of(2027, 1)))
        assertTrue(schedule.isDueIn(installation, next, YearMonth.of(2027, 4)))
        assertFalse(schedule.isDueIn(installation, next, YearMonth.of(2027, 2)))
        assertFalse(schedule.isDueIn(installation, next, YearMonth.of(2026, 10)))
    }

    @Test
    fun overdue_isInNoMonth() {
        val installation = testInstallation(lastMaintenanceOn = "2024-09-15")
        val next = schedule.next(installation, today)

        assertEquals(MaintenanceStatus.OVERDUE, next.status)
        assertFalse(schedule.isDueIn(installation, next, YearMonth.of(2026, 9)))
        assertFalse(schedule.isDueIn(installation, next, YearMonth.of(2027, 9)))
    }
}
