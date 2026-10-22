package com.ricardofrango.firebook.auth.domain

import kotlinx.coroutines.flow.StateFlow

/** Tells whether the app holds a session, and updates when it starts or ends. */
class ObserveSignedInUseCase(private val repository: AuthRepository) {
    operator fun invoke(): StateFlow<Boolean> = repository.isSignedIn
}
