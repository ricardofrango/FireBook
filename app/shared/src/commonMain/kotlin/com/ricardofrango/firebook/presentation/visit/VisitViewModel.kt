package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.domain.parseDecimal
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.AddVisitExtinguisherUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.NewVisitExtinguisher
import com.ricardofrango.firebook.visits.domain.Visit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** "Manutenção em curso": the visit's extinguishers with their status, and "Adicionar extintor". */
class VisitViewModel(
    private val visitId: String,
    private val getVisitUseCase: GetVisitUseCase,
    private val addExtinguisherUseCase: AddVisitExtinguisherUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<VisitUiState>(VisitUiState.Loading)
    val uiState: StateFlow<VisitUiState> = _uiState.asStateFlow()

    private val _add = MutableStateFlow<AddExtinguisherState?>(null)
    val add: StateFlow<AddExtinguisherState?> = _add.asStateFlow()

    val visit: Visit? get() = (_uiState.value as? VisitUiState.Content)?.visit

    init {
        refresh()
    }

    fun refresh(quietly: Boolean = false) {
        if (!quietly || _uiState.value !is VisitUiState.Content) _uiState.value = VisitUiState.Loading
        viewModelScope.launch {
            when (val result = getVisitUseCase(visitId)) {
                is LoadResult.Loaded -> show(result.value)
                LoadResult.NotFound -> _uiState.value = VisitUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> if (_uiState.value !is VisitUiState.Content) _uiState.value = VisitUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> if (_uiState.value !is VisitUiState.Content) _uiState.value = VisitUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    /** The visit as saved elsewhere (the extinguisher editor beside the list on wide screens). */
    fun show(visit: Visit) {
        _uiState.value = (_uiState.value as? VisitUiState.Content)?.copy(visit = visit) ?: VisitUiState.Content(visit)
    }

    fun onQueryChanged(query: String) = update { it.copy(query = query) }

    fun selectFilter(filter: VisitFilter) = update { it.copy(filter = filter, status = null) }

    fun selectStatus(status: VisitExtinguisherStatus?) = update { it.copy(status = status, filter = VisitFilter.ALL) }

    fun clearSearch() = update { it.copy(query = "") }

    fun openAdd() {
        _add.value = AddExtinguisherState()
    }

    fun closeAdd() {
        if (_add.value?.working == true) return
        _add.value = null
    }

    fun updateAdd(change: (AddExtinguisherState) -> AddExtinguisherState) {
        _add.value = _add.value?.let { change(it).copy(error = null, capacityInvalid = false) }
    }

    fun confirmAdd() {
        val state = _add.value ?: return
        if (state.working) return
        val capacity = if (state.capacity.isBlank()) null else parseDecimal(state.capacity)?.takeIf { it > 0 }
        if (state.capacity.isNotBlank() && capacity == null) {
            _add.value = state.copy(capacityInvalid = true)
            return
        }
        _add.value = state.copy(working = true, error = null)
        viewModelScope.launch {
            val result = addExtinguisherUseCase(
                visitId,
                NewVisitExtinguisher(state.number, state.serialNumber, state.agent, capacity, state.capacityUnit, state.floor, state.locationDetail),
            )
            handleAdded(result)
        }
    }

    /** "Mover para aqui" on the extinguisher found in another installation. */
    fun moveHere() {
        val state = _add.value ?: return
        val elsewhere = state.elsewhere ?: return
        if (state.working) return
        _add.value = state.copy(working = true, error = null)
        viewModelScope.launch { handleAdded(addExtinguisherUseCase.move(visitId, elsewhere.extinguisherId)) }
    }

    /** "Cancelar" on the extinguisher of another installation: back to the form. */
    fun dismissElsewhere() {
        _add.value = _add.value?.copy(elsewhere = null)
    }

    private fun handleAdded(result: AddToVisitResult) {
        when (result) {
            is AddToVisitResult.Added -> {
                _add.value = null
                show(result.visit)
            }
            is AddToVisitResult.Elsewhere -> _add.value = _add.value?.copy(working = false, elsewhere = result.extinguisher)
            is AddToVisitResult.Failed -> _add.value = _add.value?.copy(working = false, error = result.error)
        }
    }

    private fun update(change: (VisitUiState.Content) -> VisitUiState.Content) {
        (_uiState.value as? VisitUiState.Content)?.let { _uiState.value = change(it) }
    }
}
