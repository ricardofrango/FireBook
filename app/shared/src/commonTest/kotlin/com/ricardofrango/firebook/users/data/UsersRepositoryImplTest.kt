package com.ricardofrango.firebook.users.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import com.ricardofrango.firebook.users.domain.CreateUserResult
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.ResetPasswordResult
import com.ricardofrango.firebook.users.domain.UpdateUserResult
import com.ricardofrango.firebook.users.domain.UsersResult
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

class UsersRepositoryImplTest {

    private val config = AppConfig(Environment.DEV, "http://api.test")
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { error("No response set") }

    private fun repository(): UsersRepositoryImpl {
        val sessionStore = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return UsersRepositoryImpl(createHttpClient(config, sessionStore, AppSession("app"), engine))
    }

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.error(status: HttpStatusCode, code: String) =
        json(status, ApiJson.encodeToString(ErrorResponse(code, "message")))

    private val response = ManagedUserResponse("2", "bruno@alarmes24.pt", "Bruno", Role.MAINTENANCE_TECHNICIAN, active = true, mustChangePassword = true, roles = setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE), nif = "123456789")
    private val user = ManagedUser("2", "bruno@alarmes24.pt", "Bruno", setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE), active = true, mustChangePassword = true, nif = "123456789")

    @Test
    fun list() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(listOf(response))) }

        assertEquals(UsersResult.Success(listOf(user)), repository().list())
        assertEquals("http://api.test/users", requests.single().url.toString())
        assertEquals("Bearer access", requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun list_failures() = runTest {
        handler = { error(HttpStatusCode.Forbidden, ErrorCodes.FORBIDDEN) }
        assertEquals(UsersResult.UnexpectedError, repository().list())

        handler = { throw RuntimeException("offline") }
        assertEquals(UsersResult.NoConnection, repository().list())
    }

    @Test
    fun create_sendsTheUser_andReturnsTheTemporaryPassword() = runTest {
        handler = { json(HttpStatusCode.Created, ApiJson.encodeToString(TemporaryPasswordResponse(response, "temporary-1"))) }

        val result = repository().create("bruno@alarmes24.pt", "Bruno", setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE), "123456789")

        assertEquals(CreateUserResult.Success(user, "temporary-1"), result)
        val request = requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals(
            CreateUserRequest("bruno@alarmes24.pt", "Bruno", nif = "123456789", roles = setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)),
            ApiJson.decodeFromString(request.body.toByteArray().decodeToString()),
        )
    }

    @Test
    fun create_errors() = runTest {
        val cases = mapOf(
            ErrorCodes.EMAIL_IN_USE to CreateUserResult.EmailInUse,
            ErrorCodes.INVALID_EMAIL to CreateUserResult.InvalidEmail,
            ErrorCodes.INVALID_NAME to CreateUserResult.MissingName,
            ErrorCodes.INVALID_TAX_NUMBER to CreateUserResult.InvalidNif,
            "something_else" to CreateUserResult.UnexpectedError,
        )
        cases.forEach { (code, expected) ->
            handler = { error(HttpStatusCode.Conflict, code) }
            assertEquals(expected, repository().create("a@b.pt", "A", setOf(Role.ADMINISTRATIVE), ""), code)
        }
    }

    @Test
    fun update_sendsTheFullUser() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(response.copy(active = false))) }

        val result = repository().update("2", "bruno@alarmes24.pt", "Bruno", setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE), active = false, nif = "123456789")

        assertEquals(UpdateUserResult.Success(user.copy(active = false)), result)
        val request = requests.single()
        assertEquals(HttpMethod.Put, request.method)
        assertEquals("/users/2", request.url.encodedPath)
        assertEquals(
            UpdateUserRequest("bruno@alarmes24.pt", "Bruno", active = false, nif = "123456789", roles = setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)),
            ApiJson.decodeFromString(request.body.toByteArray().decodeToString()),
        )
    }

    @Test
    fun update_errors() = runTest {
        val cases = mapOf(
            ErrorCodes.OWN_ACCOUNT to UpdateUserResult.OwnAccount,
            ErrorCodes.LAST_ADMINISTRATOR to UpdateUserResult.LastAdministrator,
            ErrorCodes.NOT_FOUND to UpdateUserResult.NotFound,
            ErrorCodes.EMAIL_IN_USE to UpdateUserResult.EmailInUse,
            ErrorCodes.INVALID_TAX_NUMBER to UpdateUserResult.InvalidNif,
        )
        cases.forEach { (code, expected) ->
            handler = { error(HttpStatusCode.Conflict, code) }
            assertEquals(expected, repository().update("2", "a@b.pt", "A", setOf(Role.ADMINISTRATIVE), true, ""), code)
        }
    }

    @Test
    fun update_withAnEmptyNif_sendsItEmptyToClearTheSavedOne() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(response)) }

        repository().update("2", "bruno@alarmes24.pt", "Bruno", setOf(Role.MAINTENANCE_TECHNICIAN), active = true, nif = "")

        assertEquals("", ApiJson.decodeFromString<UpdateUserRequest>(requests.single().body.toByteArray().decodeToString()).nif)
    }

    @Test
    fun list_fromAServerThatSendsOnlyTheSingleRole() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(listOf(response.copy(roles = emptySet(), nif = null)))) }

        val users = (repository().list() as UsersResult.Success).users

        assertEquals(setOf(Role.MAINTENANCE_TECHNICIAN), users.single().roles)
    }

    @Test
    fun resetPassword() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(TemporaryPasswordResponse(response, "temporary-2"))) }
        assertEquals(ResetPasswordResult.Success(user, "temporary-2"), repository().resetPassword("2"))
        assertEquals("/users/2/reset-password", requests.single().url.encodedPath)

        handler = { error(HttpStatusCode.Conflict, ErrorCodes.OWN_ACCOUNT) }
        assertEquals(ResetPasswordResult.OwnAccount, repository().resetPassword("2"))
    }
}
