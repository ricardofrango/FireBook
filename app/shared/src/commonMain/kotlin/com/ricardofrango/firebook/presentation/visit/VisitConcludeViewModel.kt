package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.AuthUser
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
import kotlinx.coroutines.Job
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

    /** The server's signers and saved signature, applied as they arrive; cancelled when the screen loads again. */
    private var refresh: Job? = null

    /**
     * Shows the visit at once, with the signers kept on the device and the saved signature kept with the session, so
     * a weak signal never holds the screen; the server's answers replace them when they arrive.
     */
    fun load() {
        refresh?.cancel()
        _uiState.value = VisitConcludeUiState.Loading
        viewModelScope.launch {
            val result = getVisitUseCase(visitId)
            if (result !is LoadResult.Loaded) {
                _uiState.value = VisitConcludeUiState.Error(result.loadError())
                return@launch
            }
            val visit = result.value
            if (visit.status != VisitStatus.IN_PROGRESS) {
                _uiState.value = VisitConcludeUiState.Content(visit, ConcludeStep.SUBMITTED)
                return@launch
            }
            val onDevice = getSignersUseCase.onDevice()
            val content = VisitConcludeUiState.Content(
                visit, ConcludeStep.SUMMARY, observeSignedInUserUseCase().value.savedSignature(), signersLoading = onDevice == null,
            ).signedBefore(visit)
            _uiState.value = if (onDevice != null) content.withSigners(onDevice) else content
            refresh = viewModelScope.launch {
                launch { refreshSavedSignature() }
                launch { loadSigners() }
            }
        }
    }

    /** Asks the server again for the signers, after it could not give them and none are kept on the device. */
    fun retrySigners() {
        val state = _uiState.value as? VisitConcludeUiState.Content ?: return
        if (!state.signersFailed) return
        _uiState.value = state.copy(signersFailed = false, signersLoading = true)
        viewModelScope.launch { loadSigners() }
    }

    /** The server's signers: a choice still offered stays, one no longer offered is cleared; nothing drawn changes. */
    private suspend fun loadSigners() {
        when (val result = getSignersUseCase()) {
            is LoadResult.Loaded -> update { it.withSigners(result.value).copy(signersLoading = false, signersFailed = false) }
            // With signers already shown (kept on the device), they stay
            else -> update { if (it.signersLoading) it.copy(signersLoading = false, signersFailed = true) else it }
        }
    }

    /** The saved signature as the server holds it now (it may have been replaced on another device); kept on failure. */
    private suspend fun refreshSavedSignature() {
        val user = (getCurrentUserUseCase() as? CurrentUserResult.Success)?.user ?: return
        update { it.copy(savedTechnicianSignature = user.savedSignature()) }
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

    private fun AuthUser?.savedSignature(): String? = this?.takeIf { it.hasSignature }?.signature?.takeIf { it.isNotBlank() }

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
