package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.config.AppConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.coroutines.cancellation.CancellationException

/** [AuthRepository] backed by the server's `/auth` endpoints and secure token storage. */
class AuthRepositoryImpl(
    private val client: HttpClient,
    private val config: AppConfig,
    private val sessionStore: SessionStore,
) : AuthRepository {

    override val isSignedIn = sessionStore.isSignedIn

    override suspend fun login(email: String, password: String): LoginResult {
        if (!config.isApiConfigured) return LoginResult.ServerNotConfigured
        val response = send {
            client.post("auth/login") {
                // Login needs no token, and its 401 means wrong credentials, not an expired token
                attributes.put(AuthCircuitBreaker, Unit)
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(email, password))
            }
        } ?: return LoginResult.NoConnection

        return when (response.status) {
            HttpStatusCode.OK -> {
                val body = parse<AuthResponse>(response) ?: return LoginResult.UnexpectedError
                forgetCachedTokens()
                sessionStore.save(SessionTokens(body.accessToken, body.refreshToken))
                LoginResult.Success(body.user.toDomain())
            }
            HttpStatusCode.Unauthorized -> LoginResult.InvalidCredentials
            HttpStatusCode.TooManyRequests -> LoginResult.TooManyAttempts
            else -> LoginResult.UnexpectedError
        }
    }

    override suspend fun currentUser(): CurrentUserResult {
        if (!isSignedIn.value) return CurrentUserResult.SignedOut
        val response = send { client.get("auth/me") } ?: return CurrentUserResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> parse<UserResponse>(response)?.let { CurrentUserResult.Success(it.toDomain()) }
                ?: CurrentUserResult.UnexpectedError
            // The client already tried a refresh. If the server rejected it, the session is gone.
            HttpStatusCode.Unauthorized ->
                if (isSignedIn.value) CurrentUserResult.UnexpectedError else CurrentUserResult.SignedOut
            else -> CurrentUserResult.UnexpectedError
        }
    }

    override suspend fun logout() {
        if (isSignedIn.value && config.isApiConfigured) {
            // Best effort: the session is removed from this device even if the server cannot be reached
            send { client.post("auth/logout") }
        }
        forgetCachedTokens()
        sessionStore.clear()
    }

    /** Runs [request], returning null when the server cannot be reached. */
    private suspend fun send(request: suspend () -> HttpResponse): HttpResponse? = try {
        request()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend inline fun <reified T> parse(response: HttpResponse): T? = try {
        response.body<T>()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** The client keeps the last tokens in memory; drop them so the next request reads the stored ones. */
    private fun forgetCachedTokens() {
        client.authProvider<BearerAuthProvider>()?.clearToken()
    }
}

private fun UserResponse.toDomain() = AuthUser(id = id, email = email, name = name, role = role)
