package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import kotlinx.coroutines.CancellationException

/**
 * Credential Manager shows the system prompt ("save password?" or "update password?"). Declining it, or no provider
 * being available, is not an error for the app: sign-in and the password change have already succeeded. The request
 * is never logged.
 */
@Composable
actual fun rememberPasswordSaver(): PasswordSaver {
    val context = LocalContext.current
    return remember(context) {
        val credentialManager = CredentialManager.create(context)
        object : PasswordSaver {
            override suspend fun save(request: PasswordSaveRequest) {
                try {
                    credentialManager.createCredential(
                        context,
                        CreatePasswordRequest(id = request.email, password = request.password),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Refused, cancelled, or unavailable on this device: nothing to show
                }
            }
        }
    }
}
