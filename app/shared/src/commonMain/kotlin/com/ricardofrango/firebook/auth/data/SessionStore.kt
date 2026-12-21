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
 * or a refresh the server rejects, forgets the user too. A session stored before the email was kept restores with an
 * empty email.
 */
class SessionStore(private val storage: TokenStorage) {

    private val stored = storage.read()
    private val signedIn = MutableStateFlow(stored != null)
    private val signedInUser = MutableStateFlow(stored?.user?.toAuthUser())

    val isSignedIn: StateFlow<Boolean> = signedIn.asStateFlow()

    val user: StateFlow<AuthUser?> = signedInUser.asStateFlow()

    /**
     * Identifies the current session. It changes on every login and on every end of session (logout, or a refresh the
     * server rejects). A request that started under one session passes the generation it saw, so its late answer is
     * ignored once the session has changed: it cannot rewrite the user or the tokens of the session that replaced it.
     */
    private var generation = 0

    fun currentGeneration(): Int = generation

    fun tokens(): SessionTokens? = storage.read()

    /**
     * Stores [tokens] with [user], the user they were issued to (a login), which starts a new session. Without [user]
     * (a refresh), the signed-in user is kept with the new tokens. With [ifGeneration], the write is ignored unless the
     * session is still that one.
     */
    fun save(tokens: SessionTokens, user: AuthUser? = null, ifGeneration: Int? = null) {
        if (ifGeneration != null && ifGeneration != generation) return
        if (user != null) generation++
        val owner = user ?: signedInUser.value
        storage.write(tokens.copy(user = owner?.toStored()))
        signedIn.value = true
        if (user != null) signedInUser.value = user
    }

    /**
     * Records the signed-in user returned by the server, and stores it with the session. Ignored when there is no
     * session, or when [ifGeneration] is not the current session's generation.
     */
    fun setUser(user: AuthUser, ifGeneration: Int) {
        if (!signedIn.value || ifGeneration != generation) return
        signedInUser.value = user
        storage.read()?.let { storage.write(it.copy(user = user.toStored())) }
    }

    /** Ends the session. With [ifGeneration], ignored unless the session is still that one. */
    fun clear(ifGeneration: Int? = null) {
        if (ifGeneration != null && ifGeneration != generation) return
        generation++
        storage.clear()
        signedInUser.value = null
        signedIn.value = false
    }
}

private fun AuthUser.toStored() = StoredUser(
    id = id,
    name = name,
    // The first profile in the order of Role, as the server's single role: a build that knows only one still reads it
    role = roles.minBy { it.ordinal }.id,
    mustChangePassword = mustChangePassword,
    email = email,
    roles = roles.sortedBy { it.ordinal }.map { it.id },
    signature = signature?.takeIf { hasSignature && it.isNotBlank() },
)

/** Null when no stored profile is one this build knows: the user is then loaded from the server, as before. */
private fun StoredUser.toAuthUser(): AuthUser? {
    val ids = roles.ifEmpty { listOf(role) }
    val known = ids.mapNotNull { id -> Role.entries.firstOrNull { it.id == id } }.toSet()
    if (known.isEmpty()) return null
    return AuthUser(
        id = id, email = email, name = name, roles = known, mustChangePassword = mustChangePassword,
        hasSignature = signature != null, signature = signature,
    )
}
