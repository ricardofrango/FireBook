package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.network.ApiJson
import web.storage.sessionStorage

/**
 * Stores the session tokens in the browser's session storage: they survive a page reload but are
 * removed when the tab is closed, and are not shared with other tabs.
 *
 * Browsers have no Keystore or Keychain, so a script injected into the page could read these tokens.
 * Before the web app goes to prod, the refresh token should move to an HttpOnly cookie
 * (see TECHNICAL.md, Authentication and sessions).
 */
class BrowserTokenStorage : TokenStorage {

    override fun read(): SessionTokens? {
        val json = sessionStorage.getItem(KEY) ?: return null
        return try {
            ApiJson.decodeFromString<SessionTokens>(json)
        } catch (e: Exception) {
            clear()
            null
        }
    }

    override fun write(tokens: SessionTokens) {
        sessionStorage.setItem(KEY, ApiJson.encodeToString(tokens))
    }

    override fun clear() {
        sessionStorage.removeItem(KEY)
    }

    private companion object {
        const val KEY = "firebook.session"
    }
}
