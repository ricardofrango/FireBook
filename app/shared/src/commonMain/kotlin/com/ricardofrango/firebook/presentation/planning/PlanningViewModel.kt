package com.ricardofrango.firebook.presentation.planning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.planning.domain.GetPlanningUseCase
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Planeamento": the installations due in a month, overdue, or unscheduled (REQUIREMENTS section 5.3). Searching asks
 * the server a moment after the user stops typing. Starts on [initialView] (the dashboard cards open each view).
 */
class PlanningViewModel(
    initialView: PlanningView,
    private val getPlanningUseCase: GetPlanningUseCase,
    private val getTechniciansUseCase: GetTechniciansUseCase,
    today: () -> CalendarDate = { CalendarDate.today() },
) : ViewModel() {

    private val thisMonth = CalendarMonth.of(today())

    private val _query = MutableStateFlow(PlanningQuery(initialView, thisMonth, thisMonth))
    val query: StateFlow<PlanningQuery> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<PlanningUiState>(PlanningUiState.Loading)
    val uiState: StateFlow<PlanningUiState> = _uiState.asStateFlow()

    private val _technicians = MutableStateFlow<List<Technician>>(emptyList())

    /** Choices for the technician filter. */
    val technicians: StateFlow<List<Technician>> = _technicians.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { (getTechniciansUseCase() as? LoadResult.Loaded)?.let { _technicians.value = it.value } }
    }

    fun onViewChanged(view: PlanningView) = update { it.copy(view = view) }

    fun previousMonth() = update { it.copy(month = it.month.plus(-1)) }

    fun nextMonth() = update { it.copy(month = it.month.plus(1)) }

    fun goToThisMonth() = update { it.copy(month = thisMonth) }

    fun onQueryChanged(text: String) {
        _query.value = _query.value.copy(filter = _query.value.filter.copy(query = text))
        load(delayMillis = SEARCH_DELAY_MILLIS, quietly = true)
    }

    fun applyFilters(city: String?, municipality: String?, technician: TechnicianChoice) =
        update { it.copy(filter = it.filter.copy(city = city, municipality = municipality, technician = technician)) }

    fun clearFilters() = update { it.copy(filter = PlanningFilter()) }

    /** Loads again. With [quietly], the current list stays on screen meanwhile. */
    fun refresh(quietly: Boolean = false) = load(quietly = quietly)

    private fun update(change: (PlanningQuery) -> PlanningQuery) {
        _query.value = change(_query.value)
        load(quietly = true)
    }

    private fun load(delayMillis: Long = 0, quietly: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            val current = _uiState.value
            _uiState.value = if (quietly && current is PlanningUiState.Content) current.copy(refreshing = true) else PlanningUiState.Loading
            val query = _query.value
            _uiState.value = when (val result = getPlanningUseCase(query.view, query.month, query.filter)) {
                is LoadResult.Loaded -> PlanningUiState.Content(result.value)
                LoadResult.NoConnection -> PlanningUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.NotFound, LoadResult.UnexpectedError -> PlanningUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    companion object {
        const val SEARCH_DELAY_MILLIS = 300L
    }
}
