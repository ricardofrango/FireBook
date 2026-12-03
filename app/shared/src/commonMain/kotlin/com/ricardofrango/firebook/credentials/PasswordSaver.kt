package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable

/**
 * Saves a login in the platform's password manager, showing the platform's own prompt. A refusal or an error is
 * ignored: it never blocks or changes sign-in or the password change. Implemented per platform: Android saves with
 * Credential Manager, the web with the Credential Management API in Chromium-based browsers; iOS does not save yet (FOUND-009).
 */
interface PasswordSaver {
    suspend fun save(request: PasswordSaveRequest)
}

/** The saver for this platform, remembered for the composition. */
@Composable
expect fun rememberPasswordSaver(): PasswordSaver
