package com.ricardofrango.firebook.network

import com.ricardofrango.firebook.api.ApiHeaders
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.config.AppConfig
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** JSON settings for the API. Unknown fields are ignored so older apps keep working when the server adds fields. */
val ApiJson = Json { ignoreUnknownKeys = true }

/**
 * Creates the HTTP client for the backend in [config].
 *
 * Every request carries the access token from [sessionStore]. When the server answers `401`,
 * the client refreshes the tokens once and retries. If the server rejects the refresh token,
 * the session is cleared and the app returns to login. A network failure during the refresh
 * keeps the session, so being offline does not sign the user out.
 *
 * Every request, the refresh included, also carries the [appSession] ID in `X-Session-Id`.
 *
 * A read (`GET`) answered `502` or `503` is tried again up to [COLD_START_RETRIES] times, after
 * [coldStartRetryDelayMs], then twice and four times as long: a sleeping stg server (Railway serverless) answers so
 * while it wakes, and a deploy can too. Writes are never tried again, so a change is not applied twice (the offline
 * outbox retries those itself). A request with no connection fails at once, so offline data shows without waiting.
 *
 * @param engine Engine to use; null picks the platform default. Tests pass a mock engine.
 * @param coldStartRetryDelayMs The first wait before a read is tried again; tests pass a short one.
 */
fun createHttpClient(
    config: AppConfig,
    sessionStore: SessionStore,
    appSession: AppSession,
    engine: HttpClientEngine? = null,
    coldStartRetryDelayMs: Long = COLD_START_RETRY_DELAY_MS,
): HttpClient {
    val setup: HttpClientConfig<*>.() -> Unit = {
        // Status codes are mapped to results by the repositories
        expectSuccess = false
        install(ContentNegotiation) { json(ApiJson) }
        // The default socket timeout is short on mobile networks; requests that need longer set their own (see photo upload)
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
            socketTimeoutMillis = SOCKET_TIMEOUT_MS
        }
        install(HttpRequestRetry) {
            maxRetries = COLD_START_RETRIES
            retryIf { request, response ->
                request.method == HttpMethod.Get && response.status in ColdStartStatuses
            }
            // No retry on an exception: with no connection the app falls back to its offline data at once
            retryOnExceptionIf { _, _ -> false }
            // 1 s, 2 s, 4 s with the default
            delayMillis(respectRetryAfterHeader = false) { retry -> coldStartRetryDelayMs shl (retry - 1) }
        }
        defaultRequest {
            url("${config.apiBaseUrl}/")
            header(ApiHeaders.APP_SESSION_ID, appSession.id)
        }
        install(Auth) {
            bearer {
                loadTokens { sessionStore.tokens()?.toBearer() }
                refreshTokens {
                    val refreshToken = oldTokens?.refreshToken ?: return@refreshTokens null
                    // A refresh that started under an earlier session must not write its tokens or end the current one
                    val generation = sessionStore.currentGeneration()
                    val response = client.post("auth/refresh") {
                        markAsRefreshTokenRequest()
                        contentType(ContentType.Application.Json)
                        setBody(RefreshRequest(refreshToken))
                    }
                    when (response.status) {
                        HttpStatusCode.OK -> {
                            val body = response.body<AuthResponse>()
                            val tokens = SessionTokens(body.accessToken, body.refreshToken)
                            sessionStore.save(tokens, ifGeneration = generation)
                            tokens.toBearer()
                        }
                        HttpStatusCode.Unauthorized -> {
                            sessionStore.clear(ifGeneration = generation)
                            null
                        }
                        else -> null
                    }
                }
                sendWithoutRequest { true }
            }
        }
    }
    return if (engine != null) HttpClient(engine, setup) else HttpClient(setup)
}

private fun SessionTokens.toBearer() = BearerTokens(accessToken, refreshToken)

private const val CONNECT_TIMEOUT_MS = 15_000L
private const val SOCKET_TIMEOUT_MS = 30_000L

/** How many more times a read answered [ColdStartStatuses] is sent. */
private const val COLD_START_RETRIES = 3
private const val COLD_START_RETRY_DELAY_MS = 1_000L

/** What a server answers while it starts: Railway's proxy, before the service is up. */
private val ColdStartStatuses = setOf(HttpStatusCode.BadGateway, HttpStatusCode.ServiceUnavailable)
