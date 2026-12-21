package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.GetSignersUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Concluir manutenção": the summary, the signatures, and "Submeter para validação" (REQUIREMENTS section 7.7).
 *
 * The technician's saved signature, from the signed-in user ([observeSignedInUserUseCase], kept with the session so it
 * is known offline), is used instead of the pad. The technician in charge and the coordinator are chosen from the
 * signers ([getSignersUseCase]): one is chosen automatically, several are for the technician to choose.
 */
class VisitConcludeViewModel(
    private val visitId: String,
    private val getVisitUseCase: GetVisitUseCase,
    private val submitVisitUseCase: SubmitVisitUseCase,
    private val getSignersUseCase: GetSignersUseCase,
    private val observeSignedInUserUseCase: ObserveSignedInUserUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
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
                    if (visit.status == VisitStatus.IN_PROGRESS) {
                        // Both ask the server; with no connection they wait together
                        val saved = async { savedSignature() }
                        val signers = async { getSignersUseCase() }
                        // Who signs is needed to conclude; without it the screen cannot go on
                        when (val loaded = signers.await()) {
                            is LoadResult.Loaded -> VisitConcludeUiState.Content(visit, ConcludeStep.SUMMARY, saved.await())
                                .signedBefore(visit).withSigners(loaded.value)
                            else -> VisitConcludeUiState.Error(loaded.loadError())
                        }
                    } else {
                        VisitConcludeUiState.Content(visit, ConcludeStep.SUBMITTED)
                    }
                }
                else -> VisitConcludeUiState.Error(result.loadError())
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

    /** "Técnico responsável": one of those offered. */
    fun chooseTechnicianInCharge(id: String) =
        update { state -> if (state.techniciansInCharge.any { it.id == id }) state.copy(technicianInChargeId = id, error = null) else state }

    /** "Técnico coordenador": one of those offered. */
    fun chooseCoordinator(id: String) =
        update { state -> if (state.coordinators.any { it.id == id }) state.copy(coordinatorId = id, error = null) else state }

    fun setCustomerSignature(path: String) = update { it.copy(customerSignature = path, error = null) }

    fun setCustomerName(name: String) = update { it.copy(customerName = name, error = null) }

    fun submit() {
        val state = _uiState.value as? VisitConcludeUiState.Content ?: return
        if (state.submitting || !state.signersChosen) return
        _uiState.value = state.copy(submitting = true, error = null)
        viewModelScope.launch {
            val submission = VisitSubmission(
                technicianSignature = state.technicianSignatureUsed,
                savedTechnicianSignature = state.savedTechnicianSignature != null,
                customerSignature = state.customerSignature,
                customerName = state.customerName.trim(),
                technicianInChargeId = state.technicianInChargeId,
                coordinatorId = state.coordinatorId,
            )
            _uiState.value = when (val result = submitVisitUseCase(visitId, submission)) {
                is VisitChangeResult.Changed -> state.copy(visit = result.visit, step = ConcludeStep.SUBMITTED, submitting = false)
                is VisitChangeResult.Failed -> {
                    val failed = state.copy(submitting = false, error = result.error)
                    // Someone chosen can no longer sign: the signers as they are now, to choose again
                    if (result.error == VisitError.INVALID_SIGNER) {
                        (getSignersUseCase() as? LoadResult.Loaded)?.let { failed.withSigners(it.value) } ?: failed
                    } else {
                        failed
                    }
                }
            }
        }
    }

    /**
     * The technician's saved signature: as the server holds it now (it may have been replaced on another device), or,
     * with no connection, as kept with the session.
     */
    private suspend fun savedSignature(): String? {
        val user = (getCurrentUserUseCase() as? CurrentUserResult.Success)?.user ?: observeSignedInUserUseCase().value
        return user?.takeIf { it.hasSignature }?.signature?.takeIf { it.isNotBlank() }
    }

    /**
     * What a visit concluded again still holds (its submission was refused for its signers): the customer's signature
     * and name, signed on site, and the technician's signature as sent.
     */
    private fun VisitConcludeUiState.Content.signedBefore(visit: Visit): VisitConcludeUiState.Content {
        val signed = visit.signatures ?: return this
        return copy(technicianSignature = signed.technician, customerSignature = signed.customer, customerName = signed.customerName)
    }

    /** The signers offered; a choice still offered stays, and a line with only one person has that one chosen. */
    private fun VisitConcludeUiState.Content.withSigners(signers: Signers): VisitConcludeUiState.Content {
        fun choice(current: String?, offered: List<Signer>) =
            current?.takeIf { id -> offered.any { it.id == id } } ?: offered.singleOrNull()?.id
        return copy(
            techniciansInCharge = signers.techniciansInCharge,
            technicianInChargeId = choice(technicianInChargeId, signers.techniciansInCharge),
            coordinators = signers.coordinators,
            coordinatorId = choice(coordinatorId, signers.coordinators),
        )
    }

    private fun LoadResult<*>.loadError(): LoadError = when (this) {
        LoadResult.NotFound -> LoadError.NOT_FOUND
        LoadResult.NoConnection -> LoadError.NO_CONNECTION
        else -> LoadError.UNEXPECTED
    }

    private fun update(change: (VisitConcludeUiState.Content) -> VisitConcludeUiState.Content) {
        (_uiState.value as? VisitConcludeUiState.Content)?.let { _uiState.value = change(it) }
    }
}
