package com.ricardofrango.firebook.planning.api

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import kotlinx.serialization.Serializable

// Bodies of the planning endpoints, shared by the server and the apps. Months are "2026-11"; dates "2026-11-10".

/** An installation's next maintenance: its month (null when unscheduled) and status. */
@Serializable
data class NextMaintenanceDto(val month: String?, val status: MaintenanceStatus)

/** The alert an installation is at; [daysBefore] is set for [AlertKind.BEFORE]. */
@Serializable
data class AlertDto(val kind: AlertKind, val daysBefore: Int? = null)

/** An installation in the monthly listing or in the dashboard alerts. */
@Serializable
data class PlanningEntryResponse(
    val installationId: String,
    val installationName: String,
    val customerId: String,
    val customerNumber: String,
    val customerName: String,
    /** Blocked customers (unpaid invoice) stay in the listing with a notice. */
    val customerStatus: CustomerStatus,
    val city: String?,
    val municipality: String?,
    val technician: UserRefDto?,
    val periodicity: MaintenancePeriodicity,
    val plannedMonth: Int?,
    val lastMaintenanceOn: String?,
    val nextMaintenance: NextMaintenanceDto,
    val alert: AlertDto?,
    /** Extinguishers in service there. */
    val activeExtinguishers: Int,
    /** The latest visit this month, if any. */
    val visitStatus: PlanningVisitStatus? = null,
)

/** How many installations each view of the listing has, with the same filters. */
@Serializable
data class PlanningCountsDto(val month: Int, val overdue: Int, val unscheduled: Int)

/**
 * Body of `GET /planning`: the chosen view's [items], the [counts] of every view, and the cities and municipalities
 * of the planned installations, to choose from in the filters.
 */
@Serializable
data class PlanningListResponse(
    val items: List<PlanningEntryResponse>,
    val total: Int,
    val counts: PlanningCountsDto = PlanningCountsDto(0, 0, 0),
    val cities: List<String> = emptyList(),
    val municipalities: List<String> = emptyList(),
)

/** An active extinguisher whose hydraulic test or charge is due soon or overdue, in "Extintores a vencer". */
@Serializable
data class DueExtinguisherResponse(
    val id: String,
    val number: String,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val installation: InstallationRefDto,
    val city: String?,
    val nextHydraulicTest: DueDto,
    val nextCharge: DueDto,
    /** Overdue when either is overdue, otherwise due soon. */
    val status: DueStatus,
    /** The earliest date that is due soon or overdue. */
    val dueOn: String,
)

/** Body of `GET /planning/extinguishers`: the chosen view's [items] and how many each view has. */
@Serializable
data class DueExtinguishersResponse(val items: List<DueExtinguisherResponse>, val dueSoon: Int, val overdue: Int)

/** Body of `GET /planning/summary`: the dashboard. [month] is the current month. */
@Serializable
data class PlanningSummaryResponse(
    val month: String,
    val dueThisMonth: Int,
    val overdue: Int,
    val unscheduled: Int,
    /** Extinguishers in service whose hydraulic test or charge is due soon or overdue. */
    val extinguishersDue: Int,
    /** Installations with an alert, most urgent first. */
    val alerts: List<PlanningEntryResponse>,
    /** Visits submitted and not yet validated; 0 for profiles that do not validate. */
    val visitsAwaitingValidation: Int = 0,
)
