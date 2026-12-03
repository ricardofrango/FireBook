package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CancellationException

/**
 * Reads a saved login through the Credential Management API, in Chromium-based browsers. Returns null when nothing is
 * chosen, nothing is saved, or the browser has no such API (FOUND-009).
 */
@Composable
actual fun rememberPasswordSuggester(): PasswordSuggester = remember {
    object : PasswordSuggester {
        override suspend fun suggest(): PasswordSaveRequest? {
            if (!isSupported()) return null
            return try {
                getStoredPassword()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
        }
    }
}
