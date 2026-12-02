package com.ricardofrango.firebook.credentials

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** A login or password the user has just used, to offer to the password manager. Never logged. */
data class PasswordSaveRequest(val email: String, val password: String) {
    override fun toString() = "PasswordSaveRequest(***)"
}

/**
 * Hands the password save requests from the view models to [PasswordSaveHost], which is at the root of the app: the
 * login and change password screens close as soon as the session changes, which would cancel a save started there.
 *
 * Only the latest unread request is kept, and each is delivered once. Blank emails and empty passwords are ignored.
 */
class PasswordSaveRequests {

    private val channel = Channel<PasswordSaveRequest>(Channel.CONFLATED)

    val requests: Flow<PasswordSaveRequest> = channel.receiveAsFlow()

    fun offer(email: String, password: String) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || password.isEmpty()) return
        channel.trySend(PasswordSaveRequest(trimmed, password))
    }
}
