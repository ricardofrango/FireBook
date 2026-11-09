package com.ricardofrango.firebook.auth.domain

import kotlinx.coroutines.flow.StateFlow

/** Login, session, and current user access for the app. */
interface AuthRepository {
    /** True while the app holds a session. Becomes false on logout or when the session can no longer be refreshed. */
    val isSignedIn: StateFlow<Boolean>

    /**
     * The signed-in user as last returned by the server (login, `currentUser`, or a password change), or null
     * when signed out or not loaded yet in this run of the app.
     */
    val signedInUser: StateFlow<AuthUser?>

    /** Signs in with [email] and [password] and stores the session tokens securely. */
    suspend fun login(email: String, password: String): LoginResult

    /** Loads the signed-in user from the server. */
    suspend fun currentUser(): CurrentUserResult

    /** Replaces the signed-in user's password. On success the user no longer has a temporary password. */
    suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResult

    /** Ends the session on the server (best effort) and removes the stored tokens. */
    suspend fun logout()
}
