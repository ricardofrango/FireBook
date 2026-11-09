package com.ricardofrango.firebook.api

/** HTTP headers the apps and the server agree on, besides the standard ones. */
object ApiHeaders {
    /**
     * The app session: a random UUID the app creates each time it starts and sends on every request,
     * so the server logs can show everything one run of the app did, before and after login.
     */
    const val APP_SESSION_ID = "X-Session-Id"

    /** Set by the server on every response: the ID of the request in the server logs. */
    const val REQUEST_ID = "X-Request-Id"
}
