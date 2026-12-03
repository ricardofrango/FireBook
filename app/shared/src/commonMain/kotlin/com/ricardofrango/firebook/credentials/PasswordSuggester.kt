package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable

/**
 * Reads a saved login from the platform's password manager, showing the platform's own chooser. Returns null when
 * the user picks nothing, when nothing is saved, or when the platform does not offer it. Implemented per platform:
 * Android uses Credential Manager, the web the Credential Management API in Chromium-based browsers; iOS does not read saved logins yet (FOUND-009).
 */
interface PasswordSuggester {
    suspend fun suggest(): PasswordSaveRequest?
}

/** The suggester for this platform, remembered for the composition. */
@Composable
expect fun rememberPasswordSuggester(): PasswordSuggester
