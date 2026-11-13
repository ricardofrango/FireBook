package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.OpenVisitUseCase
import com.ricardofrango.firebook.visits.domain.PrepareVisitUseCase
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Iniciar manutenção": the totals by operation, then the workshop and contacts. [openedVisitId] is set once the
 * visit is open, or at once when the installation already has one in progress.
 */
class VisitStartViewModel(
    private val installationId: String,
    private val prepareVisitUseCase: PrepareVisitUseCase,
    private val openVisitUseCase: OpenVisitUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<VisitStartUiState>(VisitStartUiState.Loading)
    val uiState: StateFlow<VisitStartUiState> = _uiState.asStateFlow()

    private val _openedVisitId = MutableStateFlow<String?>(null)
    val openedVisitId: StateFlow<String?> = _openedVisitId.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = VisitStartUiState.Loading
        viewModelScope.launch {
            when (val result = prepareVisitUseCase(installationId)) {
                is LoadResult.Loaded -> {
                    val inProgress = result.value.visitInProgressId
                    if (inProgress != null) _openedVisitId.value = inProgress
                    _uiState.value = VisitStartUiState.Content(result.value)
                }
                LoadResult.NotFound -> _uiState.value = VisitStartUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> _uiState.value = VisitStartUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> _uiState.value = VisitStartUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    fun toggleGroup(group: PlanGroup) = update { it.copy(expanded = if (group in it.expanded) it.expanded - group else it.expanded + group) }

    /** "Corrigir": shows a checkbox on each charge and hydraulic test, and expands those lists. */
    fun correct() = update { it.copy(correcting = true, expanded = it.expanded + PlanGroup.CHARGES + PlanGroup.HYDRAULIC_TESTS) }

    fun toggleCharge(id: String) = update { it.copy(charges = it.charges.toggle(id)) }

    fun toggleHydraulicTest(id: String) = update { it.copy(hydraulicTests = it.hydraulicTests.toggle(id)) }

    /** "Confirmar": on to the opening form. */
    fun confirmPlan() = update { it.copy(step = StartStep.OPEN, correcting = false) }

    /** Back from the opening form to the summary; false when already there. */
    fun back(): Boolean {
        val state = _uiState.value as? VisitStartUiState.Content ?: return false
        if (state.step == StartStep.PREPARE || state.opening) return false
        _uiState.value = state.copy(step = StartStep.PREPARE, error = null)
        return true
    }

    fun selectWorkshop(id: String) = update { it.copy(workshopId = id, error = null) }

    fun toggleContactsConfirmed() = update { it.copy(contactsConfirmed = !it.contactsConfirmed) }

    fun open() {
        val state = _uiState.value as? VisitStartUiState.Content ?: return
        val workshopId = state.workshopId ?: return
        if (state.opening) return
        _uiState.value = state.copy(opening = true, error = null)
        viewModelScope.launch {
            val result = openVisitUseCase(installationId, workshopId, state.contactsConfirmed, state.charges, state.hydraulicTests)
            when (result) {
                is VisitChangeResult.Changed -> _openedVisitId.value = result.visit.id
                is VisitChangeResult.Failed -> {
                    // Someone opened one meanwhile: continue that one
                    if (result.error == VisitError.VISIT_IN_PROGRESS) {
                        (prepareVisitUseCase(installationId) as? LoadResult.Loaded)?.value?.visitInProgressId?.let { _openedVisitId.value = it }
                    }
                    update { it.copy(opening = false, error = result.error) }
                }
            }
        }
    }

    private fun update(change: (VisitStartUiState.Content) -> VisitStartUiState.Content) {
        (_uiState.value as? VisitStartUiState.Content)?.let { _uiState.value = change(it) }
    }

    private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
}
