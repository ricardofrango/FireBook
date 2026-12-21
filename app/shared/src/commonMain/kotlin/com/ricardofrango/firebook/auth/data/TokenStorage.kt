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
 * offline changes these are), the name and role the screens show and the menus depend on, whether the password must
 * be changed, and the [email], which the change password screen needs to update the saved password. [role] is the
 * first profile's [com.ricardofrango.firebook.auth.Role.id] and [roles] all of them. Empty for a session stored before the email was kept.
 */
@Serializable
data class StoredUser(
    val id: String,
    val name: String,
    val role: String,
    val mustChangePassword: Boolean = false,
    val email: String = "",
    /** Every profile's id. Empty for a session stored before users could hold several: [role] is then the only one. */
    val roles: List<String> = emptyList(),
    /**
     * The user's saved signature (SVG path data), so a visit is concluded with it after a restart with no connection.
     * Null when they have none, or for a session stored before it was kept.
     */
    val signature: String? = null,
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
