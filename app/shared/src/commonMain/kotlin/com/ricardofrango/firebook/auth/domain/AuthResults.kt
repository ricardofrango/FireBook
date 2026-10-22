package com.ricardofrango.firebook.auth.domain

/** Outcome of a login attempt. */
sealed interface LoginResult {
    data class Success(val user: AuthUser) : LoginResult

    /** Email or password is empty. Checked before calling the server. */
    data object MissingFields : LoginResult

    /** The email is not a valid address. Checked before calling the server. */
    data object InvalidEmail : LoginResult

    /** Unknown email, wrong password, or inactive account. The server does not say which. */
    data object InvalidCredentials : LoginResult

    /** Too many failed attempts for this email; the user must wait before trying again. */
    data object TooManyAttempts : LoginResult

    data object NoConnection : LoginResult

    /** This build has no backend address yet (stg and prod until they are configured). */
    data object ServerNotConfigured : LoginResult

    data object UnexpectedError : LoginResult
}

/** Outcome of loading the signed-in user. */
sealed interface CurrentUserResult {
    data class Success(val user: AuthUser) : CurrentUserResult

    /** The session ended (expired, revoked, or logged out elsewhere). */
    data object SignedOut : CurrentUserResult

    data object NoConnection : CurrentUserResult

    data object UnexpectedError : CurrentUserResult
}
