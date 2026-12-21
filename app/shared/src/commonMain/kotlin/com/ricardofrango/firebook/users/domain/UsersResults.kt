package com.ricardofrango.firebook.users.domain

/** Outcome of loading the user list. */
sealed interface UsersResult {
    data class Success(val users: List<ManagedUser>) : UsersResult
    data object NoConnection : UsersResult
    data object UnexpectedError : UsersResult
}

/** Outcome of creating a user. */
sealed interface CreateUserResult {
    /** [temporaryPassword] is shown once to the administrator; the server does not keep it. */
    data class Success(val user: ManagedUser, val temporaryPassword: String) : CreateUserResult {
        override fun toString() = "Success(user=$user)"
    }
    data object MissingName : CreateUserResult
    data object InvalidEmail : CreateUserResult
    data object MissingRole : CreateUserResult

    /** A technician in charge needs a NIF. */
    data object MissingNif : CreateUserResult

    /** The NIF does not have 9 digits or fails the check digit. */
    data object InvalidNif : CreateUserResult
    data object EmailInUse : CreateUserResult
    data object NoConnection : CreateUserResult
    data object UnexpectedError : CreateUserResult
}

/** Outcome of editing a user. */
sealed interface UpdateUserResult {
    data class Success(val user: ManagedUser) : UpdateUserResult
    data object MissingName : UpdateUserResult
    data object InvalidEmail : UpdateUserResult
    data object MissingRole : UpdateUserResult
    data object MissingNif : UpdateUserResult
    data object InvalidNif : UpdateUserResult
    data object EmailInUse : UpdateUserResult

    /** Administrators cannot change their own profile or deactivate themselves. */
    data object OwnAccount : UpdateUserResult

    /** The change would leave no active administrator. */
    data object LastAdministrator : UpdateUserResult

    data object NotFound : UpdateUserResult
    data object NoConnection : UpdateUserResult
    data object UnexpectedError : UpdateUserResult
}

/** Outcome of giving a user a new temporary password. */
sealed interface ResetPasswordResult {
    data class Success(val user: ManagedUser, val temporaryPassword: String) : ResetPasswordResult {
        override fun toString() = "Success(user=$user)"
    }
    data object OwnAccount : ResetPasswordResult
    data object NotFound : ResetPasswordResult
    data object NoConnection : ResetPasswordResult
    data object UnexpectedError : ResetPasswordResult
}
