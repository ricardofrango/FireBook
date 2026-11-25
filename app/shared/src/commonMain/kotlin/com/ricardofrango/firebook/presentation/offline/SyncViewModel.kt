package com.ricardofrango.firebook.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.offline.OfflineVisitStore
import com.ricardofrango.firebook.offline.OutboxEntry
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
)

/** Drives the "Sincronização" chip and screens from the [SyncEngine] and the outbox in [store]. */
class SyncViewModel(
    private val engine: SyncEngine,
    private val store: OfflineVisitStore,
) : ViewModel() {

    private val confirmingDiscard = MutableStateFlow<String?>(null)

    val state: StateFlow<SyncUiState> = combine(engine.state, engine.pendingCount(), confirmingDiscard) { sync, _, confirming ->
        // The count only tells that the outbox changed; the list is read again each time
        val pending = withContext(Dispatchers.Default) { store.pending() }
        SyncUiState(pending = pending, sync = sync, online = sync !is SyncState.Waiting, confirmingDiscard = confirming)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SyncUiState())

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

    /** The user confirmed: drops the visit's queued changes and takes the server's version. Null when nothing was asked. */
    fun confirmUseServer(): Job? {
        val visitId = confirmingDiscard.getAndUpdate { null } ?: return null
        return viewModelScope.launch { engine.useServer(visitId) }
    }

    /** "Tentar novamente" after a failure: a sync pass. */
    fun retry(): Job = sendNow()
}
