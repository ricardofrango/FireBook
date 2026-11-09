package com.ricardofrango.firebook.auth.domain

import kotlinx.coroutines.flow.StateFlow

/** The signed-in user, once the server has returned it in this run of the app; null otherwise. */
class ObserveSignedInUserUseCase(private val repository: AuthRepository) {
    operator fun invoke(): StateFlow<AuthUser?> = repository.signedInUser
}
