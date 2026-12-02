package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Not saving on iOS yet: Password AutoFill needs the Associated Domains entitlement and the web domain (FOUND-009). */
@Composable
actual fun rememberPasswordSaver(): PasswordSaver = remember {
    object : PasswordSaver {
        override suspend fun save(request: PasswordSaveRequest) = Unit
    }
}
