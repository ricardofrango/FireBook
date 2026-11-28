package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the session tokens in [storage] and publishes whether a session exists.
 *
 * Also keeps the signed-in [user], stored with the tokens ([StoredUser]): after a restart it is restored from storage,
 * with no connection needed, and the server's answer replaces it later ([setUser]). Whatever ends the session, logout
 * or a refresh the server rejects, forgets the user too. A restored user has no email (it is not stored).
 */
class SessionStore(private val storage: TokenStorage) {

    private val stored = storage.read()
    private val signedIn = MutableStateFlow(stored != null)
    private val signedInUser = MutableStateFlow(stored?.user?.toAuthUser())

    val isSignedIn: StateFlow<Boolean> = signedIn.asStateFlow()

    val user: StateFlow<AuthUser?> = signedInUser.asStateFlow()

    fun tokens(): SessionTokens? = storage.read()

    /**
     * Stores [tokens] with [user], the user they were issued to (a login). Without [user] (a refresh), the signed-in
     * user is kept with the new tokens.
     */
    fun save(tokens: SessionTokens, user: AuthUser? = null) {
        val owner = user ?: signedInUser.value
        storage.write(tokens.copy(user = owner?.toStored()))
        signedIn.value = true
        if (user != null) signedInUser.value = user
    }

    /** Records the signed-in user returned by the server, and stores it with the session. Ignored when there is no session. */
    fun setUser(user: AuthUser) {
        if (!signedIn.value) return
        signedInUser.value = user
        storage.read()?.let { storage.write(it.copy(user = user.toStored())) }
    }

    fun clear() {
        storage.clear()
        signedInUser.value = null
        signedIn.value = false
    }
}

private fun AuthUser.toStored() = StoredUser(id = id, name = name, role = role.id, mustChangePassword = mustChangePassword)

/** Null when the stored role is not one this build knows: the user is then loaded from the server, as before. */
private fun StoredUser.toAuthUser(): AuthUser? {
    val role = Role.entries.firstOrNull { it.id == role } ?: return null
    return AuthUser(id = id, email = "", name = name, role = role, mustChangePassword = mustChangePassword)
}
