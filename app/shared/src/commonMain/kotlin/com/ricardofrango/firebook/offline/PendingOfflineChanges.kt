package com.ricardofrango.firebook.offline

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The changes waiting in the outbox: [mine] belong to the signed-in technician's visits, [others] to visits whose
 * changes were made by another technician (or by nobody known), which are sent only under that technician.
 */
data class PendingChanges(val mine: Int = 0, val others: Int = 0) {
    val total: Int get() = mine + others
}

/**
 * The changes made with no connection that wait on this device to be sent. Logout is refused while there are any,
 * whoever made them (see LogoutGuard). [None] on iOS and the web, and on Android when the offline database is not open.
 */
interface PendingOfflineChanges {
    /** The changes waiting in the outbox, split by whose they are. */
    val changes: Flow<PendingChanges>

    /** False while the last sync pass could not reach the server ([SyncState.Waiting]), as the sync chip shows it. */
    val online: Flow<Boolean>

    /** "Enviar agora": a sync pass. Returns when the pass ends. */
    suspend fun sendNow()

    companion object {
        val None: PendingOfflineChanges = object : PendingOfflineChanges {
            override val changes: Flow<PendingChanges> = flowOf(PendingChanges())
            override val online: Flow<Boolean> = flowOf(true)
            override suspend fun sendNow() = Unit
        }
    }
}
