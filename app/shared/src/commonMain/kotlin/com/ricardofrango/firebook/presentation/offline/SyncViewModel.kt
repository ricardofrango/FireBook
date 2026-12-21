package com.ricardofrango.firebook.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.offline.FailureReason
import com.ricardofrango.firebook.offline.OfflineVisitStore
import com.ricardofrango.firebook.offline.OutboxEntry
import com.ricardofrango.firebook.offline.RemoveAddedResult
import com.ricardofrango.firebook.offline.SyncEngine
import com.ricardofrango.firebook.offline.SyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the sync chip and screens show: the changes waiting on the device, where the engine stands, and, while the user
 * is deciding whether to drop a visit's changes, which visit that is ([confirmingDiscard]).
 */
data class SyncUiState(
    val pending: List<OutboxEntry> = emptyList(),
    val sync: SyncState = SyncState.Idle,
    /** False while the last pass could not reach the server. */
    val online: Boolean = true,
    val confirmingDiscard: String? = null,
    /** The visit whose device-only records the user is being asked to lose, because the server no longer has it. */
    val confirmingDiscardLocal: String? = null,
    /** The extinguisher added on the device, refused as a duplicate, that the user is being asked to remove. */
    val confirmingRemoveAdded: String? = null,
    /**
     * The extinguisher the user asked to remove that cannot be: another extinguisher of the visit names it as its
     * replacement ("Este extintor substitui outro…").
     */
    val removeAddedRefused: String? = null,
) {
    /** How many changes of [visitId] wait on the device: what a discard of that visit would drop. */
    fun pendingCountFor(visitId: String): Int = pending.count { it.change.visitId == visitId }
}

/** Drives the "Sincronização" chip and screens from the [SyncEngine] and the outbox in [store]. */
class SyncViewModel(
    private val engine: SyncEngine,
    private val store: OfflineVisitStore,
) : ViewModel() {

    private val confirmingDiscard = MutableStateFlow<String?>(null)
    private val confirmingDiscardLocal = MutableStateFlow<String?>(null)
    private val confirmingRemoveAdded = MutableStateFlow<String?>(null)
    private val removeAddedRefused = MutableStateFlow<String?>(null)
    private val questions = combine(confirmingDiscard, confirmingDiscardLocal, confirmingRemoveAdded, removeAddedRefused) { a, b, c, d ->
        Questions(a, b, c, d)
    }

    private data class Questions(val discard: String?, val discardLocal: String?, val removeAdded: String?, val removeRefused: String?)

    val state: StateFlow<SyncUiState> = combine(engine.state, engine.pendingCount(), questions) { sync, _, q ->
        // The count only tells that the outbox changed; the list is read again each time
        val pending = withContext(Dispatchers.Default) { store.pending() }
        SyncUiState(
            pending = pending,
            sync = sync,
            online = sync !is SyncState.Waiting,
            confirmingDiscard = q.discard?.takeIf { sync.isConflictOf(it) },
            confirmingDiscardLocal = q.discardLocal?.takeIf { sync.isGoneOf(it) },
            confirmingRemoveAdded = q.removeAdded?.takeIf { sync.isDuplicateOf(it) },
            removeAddedRefused = q.removeRefused?.takeIf { sync.isDuplicateOf(it) },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SyncUiState())

    init {
        // A question belongs to the state it was asked in: when the engine moves on, it is dropped
        viewModelScope.launch {
            engine.state.collect { sync ->
                if (confirmingDiscard.value?.let { sync.isConflictOf(it) } == false) confirmingDiscard.value = null
                if (confirmingDiscardLocal.value?.let { sync.isGoneOf(it) } == false) confirmingDiscardLocal.value = null
                if (confirmingRemoveAdded.value?.let { sync.isDuplicateOf(it) } == false) confirmingRemoveAdded.value = null
                if (removeAddedRefused.value?.let { sync.isDuplicateOf(it) } == false) removeAddedRefused.value = null
            }
        }
    }

    private fun SyncState.isConflictOf(visitId: String) = this is SyncState.Conflict && this.visitId == visitId
    private fun SyncState.isGoneOf(visitId: String) = this is SyncState.Failed && this.visitId == visitId && reason == FailureReason.VISIT_GONE
    private fun SyncState.isDuplicateOf(extinguisherId: String) = this is SyncState.Failed && this.extinguisherId == extinguisherId &&
        (reason == FailureReason.DUPLICATE_NUMBER || reason == FailureReason.DUPLICATE_SERIAL)

    /**
     * "Enviar agora" (and "Tentar novamente"): a sync pass that also sends again the changes the server refused, which
     * background passes leave for the user. The returned job ends when the pass does.
     */
    fun sendNow(): Job = viewModelScope.launch { engine.syncOnce(retryRefused = true) }

    /** "Manter a minha versão": resends the visit's changes on top of the server's. */
    fun keepMine(visitId: String): Job = viewModelScope.launch { engine.keepMine(visitId) }

    /** "Ver a versão do servidor", first step: asks the user to confirm. Nothing is discarded yet. */
    fun askUseServer(visitId: String) {
        confirmingDiscard.value = visitId
    }

    fun cancelUseServer() {
        confirmingDiscard.value = null
    }

    /** First step of dropping a visit the server no longer has: asks the user to confirm. Nothing is lost yet. */
    fun askDiscardLocal(visitId: String) {
        if (engine.state.value.isGoneOf(visitId)) confirmingDiscardLocal.value = visitId
    }

    fun cancelDiscardLocal() {
        confirmingDiscardLocal.value = null
    }

    /** The user confirmed: drops the visit and its queued changes from the device. Null when nothing was asked or the state moved on. */
    fun confirmDiscardLocal(): Job? {
        val visitId = confirmingDiscardLocal.getAndUpdate { null } ?: return null
        if (!engine.state.value.isGoneOf(visitId)) return null
        return viewModelScope.launch { engine.discardLocal(visitId) }
    }

    /** The user confirmed: drops the visit's queued changes and takes the server's version. Null when nothing was asked. */
    fun confirmUseServer(): Job? {
        val visitId = confirmingDiscard.getAndUpdate { null } ?: return null
        // The conflict may have been settled meanwhile: then there is nothing to discard
        if (!engine.state.value.isConflictOf(visitId)) return null
        return viewModelScope.launch { engine.useServer(visitId) }
    }

    /**
     * "Remover este extintor", first step: asks the user to confirm, or says why it cannot be removed when another
     * extinguisher of the visit names it as its replacement ([SyncUiState.removeAddedRefused]). Nothing is removed yet.
     * Null when the extinguisher is not the one refused; the returned job ends once the question is set.
     */
    fun askRemoveAdded(extinguisherId: String): Job? {
        val failed = engine.state.value as? SyncState.Failed
        if (failed == null || !failed.isDuplicateOf(extinguisherId)) return null
        return viewModelScope.launch {
            if (engine.replacesAnother(failed.visitId, extinguisherId)) {
                removeAddedRefused.value = extinguisherId
            } else {
                confirmingRemoveAdded.value = extinguisherId
            }
        }
    }

    fun cancelRemoveAdded() {
        confirmingRemoveAdded.value = null
    }

    /** Closes the message saying the extinguisher cannot be removed. */
    fun dismissRemoveAddedRefused() {
        removeAddedRefused.value = null
    }

    /**
     * The user confirmed: drops the refused extinguisher, its add and its records from the device, then sends the
     * visit's other changes. If the engine refuses because another extinguisher names it as its replacement, nothing
     * is removed or sent and [SyncUiState.removeAddedRefused] says why. Null when nothing was asked or the state moved on.
     */
    fun confirmRemoveAdded(): Job? {
        val extinguisherId = confirmingRemoveAdded.getAndUpdate { null } ?: return null
        val failed = engine.state.value as? SyncState.Failed
        if (failed == null || !failed.isDuplicateOf(extinguisherId)) return null
        return viewModelScope.launch {
            when (engine.removeAddedExtinguisher(failed.visitId, extinguisherId)) {
                RemoveAddedResult.REMOVED -> engine.syncOnce()
                RemoveAddedResult.REPLACES_ANOTHER -> removeAddedRefused.value = extinguisherId
                RemoveAddedResult.NOT_ALLOWED -> Unit
            }
        }
    }

    /**
     * "Concluir de novo" after a submission refused for its signatures: puts the visit back in progress on the device,
     * then [open]s its conclusion so the technician chooses who signs again. Nothing happens once the state moved on.
     */
    fun concludeAgain(visitId: String, open: (visitId: String) -> Unit): Job = viewModelScope.launch {
        if (engine.concludeAgain(visitId)) open(visitId)
    }

    /** "Tentar novamente" after a failure: a sync pass. */
    fun retry(): Job = sendNow()
}
