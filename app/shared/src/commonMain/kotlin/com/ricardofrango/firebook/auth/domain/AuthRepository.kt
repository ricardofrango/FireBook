package com.ricardofrango.firebook.auth.domain

import kotlinx.coroutines.flow.StateFlow

/** Login, session, and current user access for the app. */
interface AuthRepository {
    /** True while the app holds a session. Becomes false on logout or when the session can no longer be refreshed. */
    val isSignedIn: StateFlow<Boolean>

    /** Signs in with [email] and [password] and stores the session tokens securely. */
    suspend fun login(email: String, password: String): LoginResult

    /** Loads the signed-in user from the server. */
    suspend fun currentUser(): CurrentUserResult

    /** Ends the session on the server (best effort) and removes the stored tokens. */
    suspend fun logout()
}
