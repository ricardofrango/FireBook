package com.ricardofrango.firebook.offline

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The changes made with no connection that wait on this device to be sent. Logout is refused while there are any
 * (see LogoutGuard). [None] on iOS and the web, and on Android when the offline database is not open.
 */
interface PendingOfflineChanges {
    /** How many changes wait in the outbox. */
    val count: Flow<Int>

    /** False while the last sync pass could not reach the server ([SyncState.Waiting]), as the sync chip shows it. */
    val online: Flow<Boolean>

    /** "Enviar agora": a sync pass. Returns when the pass ends. */
    suspend fun sendNow()

    companion object {
        val None: PendingOfflineChanges = object : PendingOfflineChanges {
            override val count: Flow<Int> = flowOf(0)
            override val online: Flow<Boolean> = flowOf(true)
            override suspend fun sendNow() = Unit
        }
    }
}
