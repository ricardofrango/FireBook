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
            if (!isSupported()) return
            try {
                storePassword(request.email, request.password)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Refused or unavailable: nothing to report to the user
            }
        }
    }
}
