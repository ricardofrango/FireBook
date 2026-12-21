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

/** Outcome of changing the signed-in user's password. */
sealed interface ChangePasswordResult {
    data object Changed : ChangePasswordResult

    data object WrongCurrentPassword : ChangePasswordResult

    /** The new password has fewer than [PASSWORD_MIN_LENGTH] characters (or more than the server allows). */
    data object TooShort : ChangePasswordResult

    /** The new password and its confirmation differ. Checked before calling the server. */
    data object Mismatch : ChangePasswordResult

    data object SameAsCurrent : ChangePasswordResult

    data object NoConnection : ChangePasswordResult

    data object UnexpectedError : ChangePasswordResult
}

/** Minimum length of a password a user chooses. The server checks it too. */
const val PASSWORD_MIN_LENGTH = 12

/** Outcome of loading the signed-in user. */
sealed interface CurrentUserResult {
    data class Success(val user: AuthUser) : CurrentUserResult

    /** The session ended (expired, revoked, or logged out elsewhere). */
    data object SignedOut : CurrentUserResult

    data object NoConnection : CurrentUserResult

    data object UnexpectedError : CurrentUserResult
}

/** Outcome of saving the signed-in user's own signature. */
sealed interface SaveSignatureResult {
    data object Saved : SaveSignatureResult

    /** There is nothing drawn. Checked before calling the server. */
    data object Missing : SaveSignatureResult

    /** The signature is longer than the server allows. */
    data object TooLong : SaveSignatureResult

    data object NoConnection : SaveSignatureResult

    data object UnexpectedError : SaveSignatureResult
}

/** What logout did. The session ends on the device only after the server ended it ([LoggedOut]). */
enum class LogoutResult {
    LoggedOut,

    /** The server could not be reached: logout needs a connection, and the session stays. */
    NoConnection,

    /** The server answered with an error: the session stays. */
    UnexpectedError,
}
