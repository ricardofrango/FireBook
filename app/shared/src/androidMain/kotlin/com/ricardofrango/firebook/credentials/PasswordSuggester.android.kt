package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import kotlinx.coroutines.CancellationException

/**
 * Credential Manager shows the saved logins to choose from. Choosing one returns its email and password; cancelling,
 * having nothing saved, or any failure returns null, and the login screen stays as it is. The login is never logged.
 */
@Composable
actual fun rememberPasswordSuggester(): PasswordSuggester {
    val context = LocalContext.current
    return remember(context) {
        val credentialManager = CredentialManager.create(context)
        object : PasswordSuggester {
            override suspend fun suggest(): PasswordSaveRequest? {
                return try {
                    val response = credentialManager.getCredential(
                        context,
                        GetCredentialRequest(listOf(GetPasswordOption())),
                    )
                    val credential = response.credential as? PasswordCredential ?: return null
                    PasswordSaveRequest(credential.id, credential.password)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
