package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Not saving on the web yet. The canvas-drawn screens are invisible to the browser's password manager, and saving
 * needs the Credential Management API's PasswordCredential, which only Chromium browsers have (FOUND-009).
 */
@Composable
actual fun rememberPasswordSaver(): PasswordSaver = remember {
    object : PasswordSaver {
        override suspend fun save(request: PasswordSaveRequest) = Unit
    }
}
