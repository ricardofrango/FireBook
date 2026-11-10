package com.ricardofrango.firebook.planning.api

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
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
)

/** Body of `GET /planning`. */
@Serializable
data class PlanningListResponse(val items: List<PlanningEntryResponse>, val total: Int)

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
)
