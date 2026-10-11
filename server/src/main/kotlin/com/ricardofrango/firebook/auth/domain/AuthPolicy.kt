package com.ricardofrango.firebook.auth.domain

import java.time.Duration

/**
 * Login and session rules.
 *
 * @property refreshTokenTtl How long a session lasts without a refresh. Every refresh extends it.
 * @property maxFailedLogins Failed attempts allowed per email within [failedLoginWindow] before
 * login is blocked for that email (PROCESS_FLOWS.md, Authentication & Login Flow).
 */
data class AuthPolicy(
    val refreshTokenTtl: Duration = Duration.ofHours(24),
    val maxFailedLogins: Int = 5,
    val failedLoginWindow: Duration = Duration.ofMinutes(15),
)
