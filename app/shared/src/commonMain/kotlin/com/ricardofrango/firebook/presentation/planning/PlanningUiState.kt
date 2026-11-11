package com.ricardofrango.firebook.presentation.planning

import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningPage
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of the monthly listing. */
sealed interface PlanningUiState {
    data object Loading : PlanningUiState
    data class Error(val error: LoadError) : PlanningUiState

    /** @property refreshing Loading again with the current list still shown. */
    data class Content(val page: PlanningPage, val refreshing: Boolean = false) : PlanningUiState
}

/** What the listing shows: the view, the month, and the filters. [currentMonth] is today's month. */
data class PlanningQuery(
    val view: PlanningView,
    val month: CalendarMonth,
    val currentMonth: CalendarMonth,
    val filter: PlanningFilter = PlanningFilter(),
)
