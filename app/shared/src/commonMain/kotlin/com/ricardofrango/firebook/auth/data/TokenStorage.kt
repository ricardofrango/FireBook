package com.ricardofrango.firebook.auth.data

import kotlinx.serialization.Serializable

/** The tokens of the current session. Never logged. */
@Serializable
data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
) {
    override fun toString(): String = "SessionTokens(***)"
}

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
