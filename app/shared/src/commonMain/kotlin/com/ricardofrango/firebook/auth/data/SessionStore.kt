package com.ricardofrango.firebook.auth.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Holds the session tokens in [storage] and publishes whether a session exists. */
class SessionStore(private val storage: TokenStorage) {

    private val signedIn = MutableStateFlow(storage.read() != null)

    val isSignedIn: StateFlow<Boolean> = signedIn.asStateFlow()

    fun tokens(): SessionTokens? = storage.read()

    fun save(tokens: SessionTokens) {
        storage.write(tokens)
        signedIn.value = true
    }

    fun clear() {
        storage.clear()
        signedIn.value = false
    }
}
