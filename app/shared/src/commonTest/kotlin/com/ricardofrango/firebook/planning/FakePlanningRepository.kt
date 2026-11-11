package com.ricardofrango.firebook.planning

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.testInstallationRef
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

fun testEntry(id: String, status: MaintenanceStatus = MaintenanceStatus.DUE, alert: AlertKind? = AlertKind.MONTH) = PlanningEntry(
    installationId = id, installationName = "Armazém $id", customerId = "c1", customerNumber = "1042", customerName = "Silva",
    customerStatus = CustomerStatus.ACTIVE, city = "Porto", municipality = "Porto", technician = UserRef("u1", "Bruno"),
    lastMaintenanceOn = CalendarDate(2025, 11, 4), nextMaintenance = NextMaintenance(CalendarMonth(2026, 11), status),
    alert = alert?.let { MaintenanceAlert(it) }, activeExtinguishers = 3,
)

fun testPage(vararg ids: String) = PlanningPage(ids.map { testEntry(it) }, ids.size, 1, 2, listOf("Porto"), listOf("Porto"))

fun testSummary(vararg alerts: String) = PlanningSummary(CalendarMonth(2026, 11), 4, 1, 2, 3, alerts.map { testEntry(it) })

fun testDueExtinguisher(id: String, status: DueStatus = DueStatus.DUE_SOON) = DueExtinguisher(
    id = id, number = id, agent = ExtinguisherAgent.CO2, agentDescription = null, capacity = 5.0, capacityUnit = null,
    installation = testInstallationRef, city = "Porto", nextHydraulicTest = Due(CalendarDate(2027, 1, 12), status),
    nextCharge = Due(null, DueStatus.UNKNOWN), status = status, dueOn = CalendarDate(2027, 1, 12),
)

class FakePlanningRepository : PlanningRepository {
    var listResult: LoadResult<PlanningPage> = LoadResult.Loaded(testPage("i1"))
    var summaryResult: LoadResult<PlanningSummary> = LoadResult.Loaded(testSummary("i1"))
    var dueResult: LoadResult<DueExtinguishersPage> = LoadResult.Loaded(DueExtinguishersPage(listOf(testDueExtinguisher("e1")), 1, 0))
    val lists = mutableListOf<Triple<PlanningView, CalendarMonth, PlanningFilter>>()
    val summaries = mutableListOf<TechnicianChoice>()
    val dues = mutableListOf<Pair<Boolean, TechnicianChoice>>()

    override suspend fun list(view: PlanningView, month: CalendarMonth, filter: PlanningFilter): LoadResult<PlanningPage> {
        lists += Triple(view, month, filter)
        return listResult
    }

    override suspend fun summary(technician: TechnicianChoice): LoadResult<PlanningSummary> {
        summaries += technician
        return summaryResult
    }

    override suspend fun dueExtinguishers(overdue: Boolean, technician: TechnicianChoice): LoadResult<DueExtinguishersPage> {
        dues += overdue to technician
        return dueResult
    }
}
