package com.ricardofrango.firebook.auth.data

import kotlinx.serialization.Serializable

/**
 * The stored session: its tokens, and the signed-in [user] as the server last returned it (null for a session stored
 * before the user was kept with it). Never logged.
 */
@Serializable
data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val user: StoredUser? = null,
) {
    override fun toString(): String = "SessionTokens(***)"
}

/**
 * The signed-in user as kept with the session, so a restart with no connection knows who is signed in: the ID (whose
 * offline changes these are), the name and role the screens show and the menus depend on, and whether the password
 * must be changed. Nothing else (no email). [role] is the role's [com.ricardofrango.firebook.auth.Role.id].
 */
@Serializable
data class StoredUser(
    val id: String,
    val name: String,
    val role: String,
    val mustChangePassword: Boolean = false,
)

/**
 * Secure storage for the session tokens, implemented per platform: Android Keystore,
 * iOS Keychain, and browser session storage on the web.
 *
 * Implementations return null instead of failing when stored data cannot be read,
 * so a damaged entry only means signing in again.
 */
interface TokenStorage {
    fun read(): SessionTokens?
    fun write(tokens: SessionTokens)
    fun clear()
}
