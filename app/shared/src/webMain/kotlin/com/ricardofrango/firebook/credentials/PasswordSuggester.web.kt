package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Not reading saved logins on the web yet (FOUND-009). */
@Composable
actual fun rememberPasswordSuggester(): PasswordSuggester = remember {
    object : PasswordSuggester {
        override suspend fun suggest(): PasswordSaveRequest? = null
    }
}
