package com.ricardofrango.firebook.offline

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * An outbox of [pending] changes of the signed-in technician and [others] of another technician. A sync pass ([sendNow])
 * sends the signed-in technician's when [online], and none otherwise; the other technician's always stay.
 */
class FakePendingOfflineChanges(pending: Int = 0, online: Boolean = true, others: Int = 0) : PendingOfflineChanges {
    val pending = MutableStateFlow(pending)
    val others = MutableStateFlow(others)
    val isOnline = MutableStateFlow(online)
    var passes = 0

    override val changes = combine(this.pending, this.others) { mine, others -> PendingChanges(mine, others) }
    override val online = isOnline

    override suspend fun sendNow() {
        passes++
        if (isOnline.value) pending.value = 0
    }
}
