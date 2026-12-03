package com.ricardofrango.firebook.credentials

import kotlin.js.JsAny
import kotlin.js.unsafeCast
import web.credentials.Credential
import web.credentials.CredentialRequestOptions
import web.credentials.get
import web.credentials.store
import web.navigator.navigator

/**
 * The Credential Management API, for Chromium-based browsers. kotlin-wrappers has `navigator.credentials` but not
 * `PasswordCredential`, so the password objects are made with JavaScript. Other browsers have no `PasswordCredential`:
 * [isSupported] is false there and nothing is saved or read (FOUND-009).
 *
 * The page draws to a canvas, so the browser's own form detection does not see the fields; these calls are the only
 * way to save and read a password on the web. They need a secure context (HTTPS, or localhost in development).
 */
internal fun isSupported(): Boolean = js("typeof window.PasswordCredential === 'function' && !!navigator.credentials")

/** Offers the email and password to the browser's password manager, which asks the user whether to save them. */
internal suspend fun storePassword(email: String, password: String) {
    navigator.credentials.store(newPasswordCredential(email, password).unsafeCast<Credential>())
}

/**
 * Asks the browser for a saved login, which it may show a chooser for. Returns null when nothing is chosen or saved.
 * The password is read only to be returned; it is never logged.
 */
internal suspend fun getStoredPassword(): PasswordSaveRequest? {
    val options = passwordRequestOptions().unsafeCast<CredentialRequestOptions>()
    val credential = navigator.credentials.get(options) ?: return null
    if (credential.type != "password") return null
    return PasswordSaveRequest(credential.id, passwordOf(credential.unsafeCast<JsAny>()))
}

private fun newPasswordCredential(email: String, password: String): JsAny =
    js("new PasswordCredential({ id: email, password: password })")

private fun passwordRequestOptions(): JsAny = js("({ password: true, mediation: 'optional' })")

private fun passwordOf(credential: JsAny): String = js("credential.password")
