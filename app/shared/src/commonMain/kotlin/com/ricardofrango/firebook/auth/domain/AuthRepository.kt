package com.ricardofrango.firebook.auth.domain

import kotlinx.coroutines.flow.StateFlow

/** Login, session, and current user access for the app. */
interface AuthRepository {
    /** True while the app holds a session. Becomes false on logout or when the session can no longer be refreshed. */
    val isSignedIn: StateFlow<Boolean>

    /**
     * The signed-in user as last returned by the server (login, `currentUser`, or a password change), kept with the
     * stored session so it is known after a restart with no connection. Null when signed out, or for a session stored
     * before the user was kept with it until the server answers.
     */
    val signedInUser: StateFlow<AuthUser?>

    /** Signs in with [email] and [password] and stores the session tokens securely. */
    suspend fun login(email: String, password: String): LoginResult

    /** Loads the signed-in user from the server. */
    suspend fun currentUser(): CurrentUserResult

    /** Replaces the signed-in user's password. On success the user no longer has a temporary password. */
    suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResult

    /**
     * Saves [signature] (SVG path data in a 600×200 box) as the signed-in user's own signature, replacing the saved
     * one. Needs a connection. On success the signed-in user carries it.
     */
    suspend fun saveSignature(signature: String): SaveSignatureResult

    /**
     * Ends the session on the server, then removes the stored session from the device. Logout needs a connection: when
     * the server cannot be reached or refuses, nothing is removed and the user stays signed in.
     */
    suspend fun logout(): LogoutResult
}
