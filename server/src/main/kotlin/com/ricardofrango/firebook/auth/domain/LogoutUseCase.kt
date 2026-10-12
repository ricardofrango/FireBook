package com.ricardofrango.firebook.auth.domain

import java.time.Clock
import java.util.UUID

/** Ends a session. Its refresh token and any unexpired access tokens stop working immediately. */
class LogoutUseCase(
    private val sessions: SessionRepository,
    private val clock: Clock,
) {
    operator fun invoke(sessionId: UUID) {
        sessions.revoke(sessionId, clock.instant())
    }
}
