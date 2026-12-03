package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CancellationException

/**
 * Saves through the Credential Management API, in Chromium-based browsers (the browser shows its own "save password?"
 * prompt). Other browsers, and any refusal or error, save nothing and never block sign-in (FOUND-009).
 */
@Composable
actual fun rememberPasswordSaver(): PasswordSaver = remember {
    object : PasswordSaver {
        override suspend fun save(request: PasswordSaveRequest) {
            if (!isSupported()) {
                println("Password manager: saving skipped, this browser has no PasswordCredential")
                return
            }
            try {
                storePassword(request.email, request.password)
                println("Password manager: save requested")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Refused or unavailable: nothing to show the user. Logged for diagnosis, never the login itself.
                println("Password manager: save failed: ${e.message}")
            }
        }
    }
}
