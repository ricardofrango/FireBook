package com.ricardofrango.firebook.network

import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import kotlin.coroutines.cancellation.CancellationException

/** Runs [request], returning null when the server cannot be reached. */
suspend fun sendOrNull(request: suspend () -> HttpResponse): HttpResponse? = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** The response body as [T], or null if it is not what was expected. */
suspend inline fun <reified T> HttpResponse.bodyOrNull(): T? = try {
    body<T>()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
