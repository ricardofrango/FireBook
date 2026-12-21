package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import io.ktor.client.HttpClient
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** [AuthRepository] backed by the server's `/auth` endpoints and secure token storage. */
class AuthRepositoryImpl(
    private val client: HttpClient,
    private val config: AppConfig,
    private val sessionStore: SessionStore,
) : AuthRepository {

    override val isSignedIn = sessionStore.isSignedIn

    override val signedInUser = sessionStore.user

    override suspend fun login(email: String, password: String): LoginResult {
        if (!config.isApiConfigured) return LoginResult.ServerNotConfigured
        val response = sendOrNull {
            client.post("auth/login") {
                // Login needs no token, and its 401 means wrong credentials, not an expired token
                attributes.put(AuthCircuitBreaker, Unit)
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(email, password))
            }
        } ?: return LoginResult.NoConnection

        return when (response.status) {
            HttpStatusCode.OK -> {
                val body = response.bodyOrNull<AuthResponse>() ?: return LoginResult.UnexpectedError
                forgetCachedTokens()
                val user = body.user.toDomain()
                // The user is stored with the session, so a restart with no connection still knows who is signed in
                sessionStore.save(SessionTokens(body.accessToken, body.refreshToken), user)
                LoginResult.Success(user)
            }
            HttpStatusCode.Unauthorized -> LoginResult.InvalidCredentials
            HttpStatusCode.TooManyRequests -> LoginResult.TooManyAttempts
            else -> LoginResult.UnexpectedError
        }
    }

    override suspend fun currentUser(): CurrentUserResult {
        if (!isSignedIn.value) return CurrentUserResult.SignedOut
        // The answer is for the session that asked: if another one has started since, it is ignored by the store
        val generation = sessionStore.currentGeneration()
        val response = sendOrNull { client.get("auth/me") } ?: return CurrentUserResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<UserResponse>()?.toDomain()
                ?.also { sessionStore.setUser(it, generation) }
                ?.let { CurrentUserResult.Success(it) }
                ?: CurrentUserResult.UnexpectedError
            // The client already tried a refresh. If the server rejected it, the session is gone.
            HttpStatusCode.Unauthorized ->
                if (isSignedIn.value) CurrentUserResult.UnexpectedError else CurrentUserResult.SignedOut
            else -> CurrentUserResult.UnexpectedError
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResult {
        val generation = sessionStore.currentGeneration()
        val response = sendOrNull {
            client.post("auth/change-password") {
                contentType(ContentType.Application.Json)
                setBody(ChangePasswordRequest(currentPassword, newPassword))
            }
        } ?: return ChangePasswordResult.NoConnection
        return when (response.status) {
            HttpStatusCode.NoContent -> {
                signedInUser.value?.let { sessionStore.setUser(it.copy(mustChangePassword = false), generation) }
                ChangePasswordResult.Changed
            }
            HttpStatusCode.BadRequest -> when (response.bodyOrNull<ErrorResponse>()?.code) {
                ErrorCodes.WRONG_PASSWORD -> ChangePasswordResult.WrongCurrentPassword
                ErrorCodes.INVALID_PASSWORD -> ChangePasswordResult.TooShort
                ErrorCodes.SAME_PASSWORD -> ChangePasswordResult.SameAsCurrent
                else -> ChangePasswordResult.UnexpectedError
            }
            else -> ChangePasswordResult.UnexpectedError
        }
    }

    override suspend fun saveSignature(signature: String): SaveSignatureResult {
        val generation = sessionStore.currentGeneration()
        val response = sendOrNull {
            client.put("auth/me/signature") {
                contentType(ContentType.Application.Json)
                setBody(SaveSignatureRequest(signature))
            }
        } ?: return SaveSignatureResult.NoConnection
        return when (response.status) {
            HttpStatusCode.NoContent -> {
                signedInUser.value?.let { sessionStore.setUser(it.copy(hasSignature = true, signature = signature), generation) }
                SaveSignatureResult.Saved
            }
            HttpStatusCode.BadRequest -> when (response.bodyOrNull<ErrorResponse>()?.code) {
                ErrorCodes.MISSING_SIGNATURE -> SaveSignatureResult.Missing
                ErrorCodes.SIGNATURE_TOO_LONG -> SaveSignatureResult.TooLong
                else -> SaveSignatureResult.UnexpectedError
            }
            else -> SaveSignatureResult.UnexpectedError
        }
    }

    override suspend fun logout(): LogoutResult {
        if (isSignedIn.value && config.isApiConfigured) {
            // Logout needs the server (it ends the session there, and later the device's data such as push tokens):
            // the device keeps its session until the server has ended it
            val response = sendOrNull { client.post("auth/logout") } ?: return LogoutResult.NoConnection
            val ended = response.status.isSuccess() ||
                // The client already tried a refresh; if the server rejected it, the session is gone everywhere
                (response.status == HttpStatusCode.Unauthorized && !isSignedIn.value)
            if (!ended) return LogoutResult.UnexpectedError
        }
        forgetCachedTokens()
        sessionStore.clear()
        return LogoutResult.LoggedOut
    }

    /** The client keeps the last tokens in memory; drop them so the next request reads the stored ones. */
    private fun forgetCachedTokens() {
        client.authProvider<BearerAuthProvider>()?.clearToken()
    }
}

private fun UserResponse.toDomain() = AuthUser(
    id = id,
    email = email,
    name = name,
    // A server older than the several-profiles change sends only the single role
    roles = roles.ifEmpty { setOf(role) },
    mustChangePassword = mustChangePassword,
    hasSignature = hasSignature,
    signature = signature,
)
