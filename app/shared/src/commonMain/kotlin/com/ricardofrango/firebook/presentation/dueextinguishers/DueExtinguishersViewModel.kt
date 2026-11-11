package com.ricardofrango.firebook.presentation.dueextinguishers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.planning.domain.GetDueExtinguishersUseCase
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Extintores a vencer": active extinguishers whose hydraulic test or charge is due soon or overdue. Technicians
 * ([user]) see their installations by default.
 */
class DueExtinguishersViewModel(private val user: AuthUser?, private val getDueExtinguishersUseCase: GetDueExtinguishersUseCase) : ViewModel() {

    private val technician = user?.role in setOf(Role.COORDINATOR_TECHNICIAN, Role.MAINTENANCE_TECHNICIAN)

    private val _query = MutableStateFlow(DueExtinguishersQuery(mine = technician, canChooseMine = technician))
    val query: StateFlow<DueExtinguishersQuery> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<DueExtinguishersUiState>(DueExtinguishersUiState.Loading)
    val uiState: StateFlow<DueExtinguishersUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onOverdueChanged(overdue: Boolean) {
        _query.value = _query.value.copy(overdue = overdue)
        load(quietly = true)
    }

    fun onMineChanged(mine: Boolean) {
        _query.value = _query.value.copy(mine = mine)
        load(quietly = true)
    }

    fun load(quietly: Boolean = false) {
        loadJob?.cancel()
        val current = _uiState.value
        _uiState.value = if (quietly && current is DueExtinguishersUiState.Content) current.copy(refreshing = true) else DueExtinguishersUiState.Loading
        loadJob = viewModelScope.launch {
            val query = _query.value
            val choice = if (query.mine && user != null) TechnicianChoice.Is(user.id) else TechnicianChoice.Any
            _uiState.value = when (val result = getDueExtinguishersUseCase(query.overdue, choice)) {
                is LoadResult.Loaded -> DueExtinguishersUiState.Content(result.value)
                LoadResult.NoConnection -> DueExtinguishersUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.NotFound, LoadResult.UnexpectedError -> DueExtinguishersUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }
}
