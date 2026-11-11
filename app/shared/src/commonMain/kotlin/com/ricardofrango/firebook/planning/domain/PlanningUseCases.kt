package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult

/** Maintenance planning on the server. */
interface PlanningRepository {
    suspend fun list(view: PlanningView, month: CalendarMonth, filter: PlanningFilter): LoadResult<PlanningPage>

    suspend fun summary(technician: TechnicianChoice): LoadResult<PlanningSummary>

    /** Extinguishers due soon, or overdue with [overdue]. */
    suspend fun dueExtinguishers(overdue: Boolean, technician: TechnicianChoice): LoadResult<DueExtinguishersPage>
}

/** The monthly listing: installations due in [month], overdue, or unscheduled, with [filter]. */
class GetPlanningUseCase(private val repository: PlanningRepository) {
    suspend operator fun invoke(view: PlanningView, month: CalendarMonth, filter: PlanningFilter): LoadResult<PlanningPage> =
        repository.list(view, month, filter.copy(query = filter.query.trim()))
}

/** The dashboard counts and alerts, for [technician]'s installations or all. */
class GetPlanningSummaryUseCase(private val repository: PlanningRepository) {
    suspend operator fun invoke(technician: TechnicianChoice): LoadResult<PlanningSummary> = repository.summary(technician)
}

/** "Extintores a vencer": due soon, or overdue with [overdue]. */
class GetDueExtinguishersUseCase(private val repository: PlanningRepository) {
    suspend operator fun invoke(overdue: Boolean, technician: TechnicianChoice): LoadResult<DueExtinguishersPage> = repository.dueExtinguishers(overdue, technician)
}
