package com.ricardofrango.firebook.auth.domain

/** Validates the login form and signs the user in. */
class LoginUseCase(private val repository: AuthRepository) {

    suspend operator fun invoke(email: String, password: String): LoginResult {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || password.isEmpty()) return LoginResult.MissingFields
        if (!EMAIL.matches(trimmedEmail)) return LoginResult.InvalidEmail
        // Passwords are sent exactly as typed: spaces may be part of the password.
        return repository.login(trimmedEmail, password)
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
