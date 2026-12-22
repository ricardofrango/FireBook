package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.api.ApiHeaders
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthRepositoryImplTest {

    private val storedTestUser = StoredUser(testUser.id, testUser.name, testUser.roles.single().id, email = testUser.email, roles = listOf(testUser.roles.single().id))

    private val config = AppConfig(Environment.DEV, "http://api.test")
    private val storage = InMemoryTokenStorage()
    private val appSession = AppSession("app-session-1")
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { error("No response set") }

    private fun repository(config: AppConfig = this.config): AuthRepositoryImpl {
        val sessionStore = SessionStore(storage)
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return AuthRepositoryImpl(createHttpClient(config, sessionStore, appSession, engine), config, sessionStore)
    }

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun authResponse(access: String, refresh: String) = ApiJson.encodeToString(
        AuthResponse(access, 3600, refresh, 86400, UserResponse(testUser.id, testUser.email, testUser.name, Role.MAINTENANCE_TECHNICIAN)),
    )

    private fun errorBody(code: String) = ApiJson.encodeToString(ErrorResponse(code, "message"))

    private fun userJson() = ApiJson.encodeToString(UserResponse(testUser.id, testUser.email, testUser.name, testUser.roles.single()))

    @Test
    fun login_success_storesTokensAndSignsIn() = runTest {
        handler = { json(HttpStatusCode.OK, authResponse("access-1", "refresh-1")) }
        val repository = repository()

        val result = repository.login("ana@example.com", "password")

        assertEquals(LoginResult.Success(testUser), result)
        // The user is stored with the tokens, so a restart with no connection knows who is signed in
        assertEquals(SessionTokens("access-1", "refresh-1", storedTestUser), storage.tokens)
        assertTrue(repository.isSignedIn.value)
        val request = requests.single()
        assertEquals("http://api.test/auth/login", request.url.toString())
        assertEquals(LoginRequest("ana@example.com", "password"), ApiJson.decodeFromString(request.body.toByteArray().decodeToString()))
        assertNull(request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun login_wrongCredentials_doesNotTryRefresh() = runTest {
        storage.tokens = SessionTokens("old-access", "old-refresh")
        handler = { json(HttpStatusCode.Unauthorized, errorBody("invalid_credentials")) }

        val result = repository().login("ana@example.com", "wrong")

        assertEquals(LoginResult.InvalidCredentials, result)
        assertEquals(listOf("/auth/login"), requests.map { it.url.encodedPath })
    }

    @Test
    fun login_tooManyAttempts() = runTest {
        handler = { json(HttpStatusCode.TooManyRequests, errorBody("too_many_attempts")) }

        assertEquals(LoginResult.TooManyAttempts, repository().login("ana@example.com", "password"))
    }

    @Test
    fun login_serverError_isUnexpected() = runTest {
        handler = { json(HttpStatusCode.InternalServerError, "{}") }

        assertEquals(LoginResult.UnexpectedError, repository().login("ana@example.com", "password"))
    }

    @Test
    fun login_networkFailure_isNoConnection() = runTest {
        handler = { throw RuntimeException("connection refused") }
        val repository = repository()

        assertEquals(LoginResult.NoConnection, repository.login("ana@example.com", "password"))
        assertFalse(repository.isSignedIn.value)
    }

    @Test
    fun login_withoutBackendAddress_doesNotCallServer() = runTest {
        val result = repository(AppConfig(Environment.STG, "")).login("ana@example.com", "password")

        assertEquals(LoginResult.ServerNotConfigured, result)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun currentUser_sendsAccessToken() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { json(HttpStatusCode.OK, userJson()) }

        val result = repository().currentUser()

        assertEquals(CurrentUserResult.Success(testUser), result)
        assertEquals("Bearer access-1", requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun currentUser_withoutSession_isSignedOutWithoutCallingServer() = runTest {
        assertEquals(CurrentUserResult.SignedOut, repository().currentUser())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun expiredAccessToken_isRefreshedOnceAndRequestRetried() = runTest {
        storage.tokens = SessionTokens("expired", "refresh-1")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/refresh" -> json(HttpStatusCode.OK, authResponse("access-2", "refresh-2"))
                else -> if (request.headers[HttpHeaders.Authorization] == "Bearer access-2") {
                    json(HttpStatusCode.OK, userJson())
                } else {
                    json(HttpStatusCode.Unauthorized, errorBody("unauthorized"))
                }
            }
        }

        val result = repository().currentUser()

        assertEquals(CurrentUserResult.Success(testUser), result)
        assertEquals(listOf("/auth/me", "/auth/refresh", "/auth/me"), requests.map { it.url.encodedPath })
        val refreshBody = ApiJson.decodeFromString<RefreshRequest>(requests[1].body.toByteArray().decodeToString())
        assertEquals("refresh-1", refreshBody.refreshToken)
        assertEquals(SessionTokens("access-2", "refresh-2", storedTestUser), storage.tokens)
    }

    @Test
    fun everyRequest_sendsTheAppSessionId() = runTest {
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/login" -> json(HttpStatusCode.OK, authResponse("access-1", "refresh-1"))
                "/auth/refresh" -> json(HttpStatusCode.OK, authResponse("access-2", "refresh-2"))
                "/auth/logout" -> respond("", HttpStatusCode.NoContent)
                else -> if (request.headers[HttpHeaders.Authorization] == "Bearer access-2") {
                    json(HttpStatusCode.OK, userJson())
                } else {
                    json(HttpStatusCode.Unauthorized, errorBody("unauthorized"))
                }
            }
        }
        val repository = repository()

        repository.login("ana@example.com", "password")
        repository.currentUser()
        repository.logout()

        assertEquals(
            listOf("/auth/login", "/auth/me", "/auth/refresh", "/auth/me", "/auth/logout"),
            requests.map { it.url.encodedPath },
        )
        // The same ID before and after login, on the refresh too
        assertTrue(requests.all { it.headers[ApiHeaders.APP_SESSION_ID] == "app-session-1" })
    }

    @Test
    fun signedInUser_followsLoginCurrentUserAndLogout() = runTest {
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/login" -> json(HttpStatusCode.OK, authResponse("access-1", "refresh-1"))
                "/auth/logout" -> respond("", HttpStatusCode.NoContent)
                else -> json(HttpStatusCode.OK, ApiJson.encodeToString(UserResponse(testUser.id, testUser.email, "New Name", testUser.roles.single(), mustChangePassword = true)))
            }
        }
        val repository = repository()
        assertNull(repository.signedInUser.value)

        repository.login("ana@example.com", "password")
        assertEquals(testUser, repository.signedInUser.value)

        repository.currentUser()
        assertEquals(testUser.copy(name = "New Name", mustChangePassword = true), repository.signedInUser.value)

        repository.logout()
        assertNull(repository.signedInUser.value)
    }

    @Test
    fun changePassword_success_clearsTheTemporaryPassword() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/me" -> json(HttpStatusCode.OK, ApiJson.encodeToString(UserResponse(testUser.id, testUser.email, testUser.name, testUser.roles.single(), mustChangePassword = true)))
                else -> respond("", HttpStatusCode.NoContent)
            }
        }
        val repository = repository()
        repository.currentUser()

        assertEquals(ChangePasswordResult.Changed, repository.changePassword("temporary-1", "my-new-password"))

        assertFalse(repository.signedInUser.value!!.mustChangePassword)
        val request = requests.last()
        assertEquals("/auth/change-password", request.url.encodedPath)
        assertEquals(ChangePasswordRequest("temporary-1", "my-new-password"), ApiJson.decodeFromString(request.body.toByteArray().decodeToString()))
    }

    @Test
    fun currentUser_readsEveryProfileAndTheSavedSignature() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        val roles = setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)
        handler = {
            json(
                HttpStatusCode.OK,
                ApiJson.encodeToString(
                    UserResponse(testUser.id, testUser.email, testUser.name, Role.TECHNICIAN_IN_CHARGE, hasSignature = true, signature = "M1 2 L3 4", roles = roles),
                ),
            )
        }

        val user = (repository().currentUser() as CurrentUserResult.Success).user

        assertEquals(roles, user.roles)
        assertTrue(user.hasSignature)
        assertEquals("M1 2 L3 4", user.signature)
    }

    @Test
    fun saveSignature_sendsIt_andUpdatesTheSignedInUser() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/me" -> json(HttpStatusCode.OK, userJson())
                else -> respond("", HttpStatusCode.NoContent)
            }
        }
        val repository = repository()
        repository.currentUser()

        assertEquals(SaveSignatureResult.Saved, repository.saveSignature("M1 2 L3 4"))

        val request = requests.last()
        assertEquals(HttpMethod.Put, request.method)
        assertEquals("/auth/me/signature", request.url.encodedPath)
        assertEquals(SaveSignatureRequest("M1 2 L3 4"), ApiJson.decodeFromString(request.body.toByteArray().decodeToString()))
        assertTrue(repository.signedInUser.value!!.hasSignature)
        assertEquals("M1 2 L3 4", repository.signedInUser.value!!.signature)
    }

    @Test
    fun saveSignature_errors() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        val cases = mapOf(
            ErrorCodes.MISSING_SIGNATURE to SaveSignatureResult.Missing,
            ErrorCodes.SIGNATURE_TOO_LONG to SaveSignatureResult.TooLong,
            "other" to SaveSignatureResult.UnexpectedError,
        )
        cases.forEach { (code, expected) ->
            handler = { json(HttpStatusCode.BadRequest, errorBody(code)) }
            assertEquals(expected, repository().saveSignature("M1 2 L3 4"), code)
        }
        handler = { throw RuntimeException("offline") }
        assertEquals(SaveSignatureResult.NoConnection, repository().saveSignature("M1 2 L3 4"))
    }

    @Test
    fun changePassword_errors() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        val cases = mapOf(
            "wrong_password" to ChangePasswordResult.WrongCurrentPassword,
            "invalid_password" to ChangePasswordResult.TooShort,
            "same_password" to ChangePasswordResult.SameAsCurrent,
            "other" to ChangePasswordResult.UnexpectedError,
        )
        cases.forEach { (code, expected) ->
            handler = { json(HttpStatusCode.BadRequest, errorBody(code)) }
            assertEquals(expected, repository().changePassword("a", "b"), code)
        }
        handler = { throw RuntimeException("offline") }
        assertEquals(ChangePasswordResult.NoConnection, repository().changePassword("a", "b"))
    }

    @Test
    fun rejectedRefreshToken_endsSession() = runTest {
        storage.tokens = SessionTokens("expired", "revoked")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/refresh" -> json(HttpStatusCode.Unauthorized, errorBody("invalid_refresh_token"))
                else -> json(HttpStatusCode.Unauthorized, errorBody("unauthorized"))
            }
        }
        val repository = repository()

        assertEquals(CurrentUserResult.SignedOut, repository.currentUser())
        assertFalse(repository.isSignedIn.value)
        assertNull(storage.tokens)
    }

    @Test
    fun networkFailureDuringRefresh_keepsSession() = runTest {
        storage.tokens = SessionTokens("expired", "refresh-1")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/refresh" -> throw RuntimeException("offline")
                else -> json(HttpStatusCode.Unauthorized, errorBody("unauthorized"))
            }
        }
        val repository = repository()

        assertEquals(CurrentUserResult.NoConnection, repository.currentUser())
        assertTrue(repository.isSignedIn.value)
        assertEquals(SessionTokens("expired", "refresh-1"), storage.tokens)
    }

    @Test
    fun logout_endsSessionOnServerAndDevice() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { respond("", HttpStatusCode.NoContent) }
        val repository = repository()

        assertEquals(LogoutResult.LoggedOut, repository.logout())

        val request = requests.single()
        assertEquals("/auth/logout", request.url.encodedPath)
        assertEquals("Bearer access-1", request.headers[HttpHeaders.Authorization])
        assertFalse(repository.isSignedIn.value)
        assertNull(storage.tokens)
    }

    @Test
    fun logout_offline_isRefused_andKeepsTheSession() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1", storedTestUser)
        handler = { throw RuntimeException("offline") }
        val repository = repository()

        assertEquals(LogoutResult.NoConnection, repository.logout())

        assertTrue(repository.isSignedIn.value)
        assertEquals(SessionTokens("access-1", "refresh-1", storedTestUser), storage.tokens)
        assertEquals(testUser.id, repository.signedInUser.value?.id)
    }

    @Test
    fun logout_whenTheServerFails_keepsTheSession() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { json(HttpStatusCode.InternalServerError, errorBody("internal")) }
        val repository = repository()

        assertEquals(LogoutResult.UnexpectedError, repository.logout())

        assertTrue(repository.isSignedIn.value)
        assertEquals(SessionTokens("access-1", "refresh-1"), storage.tokens)
    }

    @Test
    fun logout_whenTheServerAlreadyEndedTheSession_endsItOnTheDevice() = runTest {
        storage.tokens = SessionTokens("expired", "revoked")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/refresh" -> json(HttpStatusCode.Unauthorized, errorBody("invalid_refresh_token"))
                else -> json(HttpStatusCode.Unauthorized, errorBody("unauthorized"))
            }
        }
        val repository = repository()

        assertEquals(LogoutResult.LoggedOut, repository.logout())

        assertFalse(repository.isSignedIn.value)
        assertNull(storage.tokens)
    }

    @Test
    fun restart_withNoConnection_knowsTheStoredUser() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1", storedTestUser)
        handler = { throw RuntimeException("offline") }

        val repository = repository()

        // Known before (and without) any request, from storage: id, name, role and email
        assertEquals(testUser, repository.signedInUser.value)
        assertTrue(requests.isEmpty())
        assertEquals(CurrentUserResult.NoConnection, repository.currentUser())
        assertEquals(testUser, repository.signedInUser.value)
    }

    @Test
    fun loginAfterLogout_usesNewTokens() = runTest {
        storage.tokens = SessionTokens("access-1", "refresh-1")
        handler = { request ->
            when (request.url.encodedPath) {
                "/auth/logout" -> respond("", HttpStatusCode.NoContent)
                "/auth/login" -> json(HttpStatusCode.OK, authResponse("access-2", "refresh-2"))
                else -> json(HttpStatusCode.OK, userJson())
            }
        }
        val repository = repository()

        repository.logout()
        repository.login("ana@example.com", "password")
        repository.currentUser()

        assertEquals("Bearer access-2", requests.last().headers[HttpHeaders.Authorization])
    }
}
