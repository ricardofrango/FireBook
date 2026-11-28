package com.ricardofrango.firebook.offline

import kotlinx.coroutines.flow.MutableStateFlow

/** An outbox of [pending] changes. A sync pass ([sendNow]) sends them all when [online], and none otherwise. */
class FakePendingOfflineChanges(pending: Int = 0, online: Boolean = true) : PendingOfflineChanges {
    val pending = MutableStateFlow(pending)
    val isOnline = MutableStateFlow(online)
    var passes = 0

    override val count = this.pending
    override val online = isOnline

    override suspend fun sendNow() {
        passes++
        if (isOnline.value) pending.value = 0
    }
}
