package com.ricardofrango.firebook.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.offline.OfflineVisitStore
import com.ricardofrango.firebook.offline.OutboxEntry
import com.ricardofrango.firebook.offline.SyncEngine
import com.ricardofrango.firebook.offline.SyncState
import com.ricardofrango.firebook.offline.VISIT_GONE_MESSAGE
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
)

/** Drives the "Sincronização" chip and screens from the [SyncEngine] and the outbox in [store]. */
class SyncViewModel(
    private val engine: SyncEngine,
    private val store: OfflineVisitStore,
) : ViewModel() {

    private val confirmingDiscard = MutableStateFlow<String?>(null)
    private val confirmingDiscardLocal = MutableStateFlow<String?>(null)

    val state: StateFlow<SyncUiState> = combine(
        engine.state, engine.pendingCount(), confirmingDiscard, confirmingDiscardLocal,
    ) { sync, _, confirming, confirmingLocal ->
        // The count only tells that the outbox changed; the list is read again each time
        val pending = withContext(Dispatchers.Default) { store.pending() }
        SyncUiState(
            pending = pending,
            sync = sync,
            online = sync !is SyncState.Waiting,
            confirmingDiscard = confirming?.takeIf { sync.isConflictOf(it) },
            confirmingDiscardLocal = confirmingLocal?.takeIf { sync.isGoneOf(it) },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SyncUiState())

    init {
        // A question belongs to the state it was asked in: when the engine moves on, it is dropped
        viewModelScope.launch {
            engine.state.collect { sync ->
                if (confirmingDiscard.value?.let { sync.isConflictOf(it) } == false) confirmingDiscard.value = null
                if (confirmingDiscardLocal.value?.let { sync.isGoneOf(it) } == false) confirmingDiscardLocal.value = null
            }
        }
    }

    private fun SyncState.isConflictOf(visitId: String) = this is SyncState.Conflict && this.visitId == visitId
    private fun SyncState.isGoneOf(visitId: String) = this is SyncState.Failed && this.visitId == visitId && message == VISIT_GONE_MESSAGE

    /** "Enviar agora": a sync pass. The returned job ends when the pass does. */
    fun sendNow(): Job = viewModelScope.launch { engine.syncOnce() }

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

    /** "Tentar novamente" after a failure: a sync pass. */
    fun retry(): Job = sendNow()
}
