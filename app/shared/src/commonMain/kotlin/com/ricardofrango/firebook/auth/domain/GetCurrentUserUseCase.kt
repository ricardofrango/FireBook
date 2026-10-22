package com.ricardofrango.firebook.auth.domain

/** Loads the signed-in user. */
class GetCurrentUserUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(): CurrentUserResult = repository.currentUser()
}
