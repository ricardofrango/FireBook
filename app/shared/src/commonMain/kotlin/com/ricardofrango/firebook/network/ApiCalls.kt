package com.ricardofrango.firebook.network

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [request], returning null when the server cannot be reached. Catches every [Throwable], not just exceptions:
 * on the web, Ktor reports a failed fetch (no connection, or refused by CORS) as a `kotlin.Error`, which would
 * otherwise end the caller's coroutine and leave its screen loading forever.
 */
suspend fun sendOrNull(request: suspend () -> HttpResponse): HttpResponse? = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    null
}

/** The response body as [T], or null if it is not what was expected or could not be read (see [sendOrNull]). */
suspend inline fun <reified T> HttpResponse.bodyOrNull(): T? = try {
    body<T>()
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    null
}
