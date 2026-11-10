package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.config.MaintenanceIntervals
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

class DueDatesTest {
    private val dueDates = DueDates(MaintenanceIntervals(hydraulicTestYears = 10, chargeYears = 5, dueWarningDays = 90))
    private val today = LocalDate.parse("2026-11-10")

    private fun extinguisher(manufactured: String? = null, inService: String? = null, lastTest: String? = null, lastCharge: String? = null): Extinguisher {
        val now = Instant.parse("2026-11-10T10:00:00Z")
        val user = UUID.randomUUID()
        return Extinguisher(
            id = UUID.randomUUID(), installationId = UUID.randomUUID(), number = "1", registryNumber = null, serialNumber = null, brand = null,
            agent = ExtinguisherAgent.POWDER_ABC, agentDescription = null, capacity = null, capacityUnit = null,
            pressureBar = null, tareKg = null, nominalChargeKg = null, expectedWeightKg = null,
            manufacturedOn = manufactured?.let(LocalDate::parse), inServiceOn = inService?.let(LocalDate::parse),
            lastHydraulicTestOn = lastTest?.let(LocalDate::parse), lastChargeOn = lastCharge?.let(LocalDate::parse),
            building = null, block = null, floor = null, zone = null, locationDetail = null, notes = null,
            status = RegistryStatus.ACTIVE, replacesId = null, replacedById = null, audit = AuditInfo(now, user, now, user),
        )
    }

    @Test
    fun hydraulicTest_countsFromTheLastTestOrManufacture() {
        assertEquals(Due(LocalDate.parse("2032-01-12"), DueStatus.OK), dueDates.nextHydraulicTest(extinguisher("2019-03-14", lastTest = "2022-01-12"), today))
        assertEquals(Due(LocalDate.parse("2029-03-14"), DueStatus.OK), dueDates.nextHydraulicTest(extinguisher("2019-03-14"), today))
        assertEquals(Due(null, DueStatus.UNKNOWN), dueDates.nextHydraulicTest(extinguisher(), today))
    }

    @Test
    fun charge_countsFromTheLastChargeThenServiceThenManufacture() {
        assertEquals(LocalDate.parse("2031-06-15"), dueDates.nextCharge(extinguisher("2019-03-14", "2019-03-20", lastCharge = "2026-06-15"), today).date)
        assertEquals(LocalDate.parse("2024-03-20"), dueDates.nextCharge(extinguisher("2019-03-14", "2019-03-20"), today).date)
        assertEquals(LocalDate.parse("2024-03-14"), dueDates.nextCharge(extinguisher("2019-03-14"), today).date)
    }

    @Test
    fun status_warnsWithinTheWarningDays() {
        assertEquals(DueStatus.OVERDUE, dueDates.nextCharge(extinguisher(lastCharge = "2021-11-09"), today).status)
        assertEquals(DueStatus.DUE_SOON, dueDates.nextCharge(extinguisher(lastCharge = "2021-11-10"), today).status)
        assertEquals(DueStatus.DUE_SOON, dueDates.nextCharge(extinguisher(lastCharge = "2022-02-08"), today).status)
        assertEquals(DueStatus.OK, dueDates.nextCharge(extinguisher(lastCharge = "2022-02-09"), today).status)
    }
}
