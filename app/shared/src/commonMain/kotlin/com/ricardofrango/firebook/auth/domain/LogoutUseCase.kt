package com.ricardofrango.firebook.auth.domain

/** Ends the current session. */
class LogoutUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.logout()
}
