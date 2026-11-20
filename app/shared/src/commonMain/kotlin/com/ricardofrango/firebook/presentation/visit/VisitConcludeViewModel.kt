package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** "Concluir manutenção": the summary, the signatures, and "Submeter para validação" (REQUIREMENTS section 7.7). */
class VisitConcludeViewModel(
    private val visitId: String,
    private val getVisitUseCase: GetVisitUseCase,
    private val submitVisitUseCase: SubmitVisitUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<VisitConcludeUiState>(VisitConcludeUiState.Loading)
    val uiState: StateFlow<VisitConcludeUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = VisitConcludeUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = getVisitUseCase(visitId)) {
                is LoadResult.Loaded -> {
                    val visit = result.value
                    val step = if (visit.status == VisitStatus.IN_PROGRESS) ConcludeStep.SUMMARY else ConcludeStep.SUBMITTED
                    // The technician's name is known; the customer's comes from the contact confirmed at opening
                    VisitConcludeUiState.Content(visit, step)
                }
                LoadResult.NotFound -> VisitConcludeUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> VisitConcludeUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> VisitConcludeUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    /** The visit as saved by an extinguisher opened from here; only on the summary, so a signature in progress stays. */
    fun show(visit: Visit) = update { if (it.step == ConcludeStep.SUMMARY) it.copy(visit = visit) else it }

    /** "Assinaturas", once nothing blocks concluding. */
    fun toSignatures() = update { if (it.blocked) it else it.copy(step = ConcludeStep.SIGNATURES) }

    /** Back from the signatures to the summary; false when there is nothing to go back to. */
    fun back(): Boolean {
        val state = _uiState.value as? VisitConcludeUiState.Content ?: return false
        if (state.step != ConcludeStep.SIGNATURES || state.submitting) return false
        _uiState.value = state.copy(step = ConcludeStep.SUMMARY, error = null)
        return true
    }

    fun setTechnicianSignature(path: String) = update { it.copy(technicianSignature = path, error = null) }

    fun setCoordinatorSignature(path: String) = update { it.copy(coordinatorSignature = path, error = null) }

    fun setCoordinatorName(name: String) = update { it.copy(coordinatorName = name, error = null) }

    fun setCustomerSignature(path: String) = update { it.copy(customerSignature = path, error = null) }

    fun setCustomerName(name: String) = update { it.copy(customerName = name, error = null) }

    fun submit() {
        val state = _uiState.value as? VisitConcludeUiState.Content ?: return
        if (state.submitting) return
        _uiState.value = state.copy(submitting = true, error = null)
        viewModelScope.launch {
            val signatures = VisitSignatures(
                technician = state.technicianSignature,
                coordinator = state.coordinatorSignature.takeIf { it.isNotBlank() },
                coordinatorName = state.coordinatorName.trim().takeIf { it.isNotEmpty() },
                customer = state.customerSignature,
                customerName = state.customerName.trim(),
            )
            _uiState.value = when (val result = submitVisitUseCase(visitId, signatures)) {
                is VisitChangeResult.Changed -> state.copy(visit = result.visit, step = ConcludeStep.SUBMITTED, submitting = false)
                is VisitChangeResult.Failed -> state.copy(submitting = false, error = result.error)
            }
        }
    }

    private fun update(change: (VisitConcludeUiState.Content) -> VisitConcludeUiState.Content) {
        (_uiState.value as? VisitConcludeUiState.Content)?.let { _uiState.value = change(it) }
    }
}
