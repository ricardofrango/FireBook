package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.domain.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the session tokens in [storage] and publishes whether a session exists.
 *
 * Also keeps the signed-in [user] in memory only (never stored), so whatever ends the session, logout or a
 * refresh the server rejects, forgets the user too.
 */
class SessionStore(private val storage: TokenStorage) {

    private val signedIn = MutableStateFlow(storage.read() != null)
    private val signedInUser = MutableStateFlow<AuthUser?>(null)

    val isSignedIn: StateFlow<Boolean> = signedIn.asStateFlow()

    val user: StateFlow<AuthUser?> = signedInUser.asStateFlow()

    fun tokens(): SessionTokens? = storage.read()

    fun save(tokens: SessionTokens) {
        storage.write(tokens)
        signedIn.value = true
    }

    /** Records the signed-in user returned by the server. Ignored when there is no session. */
    fun setUser(user: AuthUser) {
        if (signedIn.value) signedInUser.value = user
    }

    fun clear() {
        storage.clear()
        signedInUser.value = null
        signedIn.value = false
    }
}
