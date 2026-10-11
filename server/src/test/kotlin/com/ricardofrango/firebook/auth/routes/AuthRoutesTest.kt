package com.ricardofrango.firebook.auth.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.security.BcryptPasswordHasher
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.module
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class AuthRoutesTest {
    private val database = TestDatabase.newDatabase()

    private fun authTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                database,
                "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
            )
        }
        application {
            module()
            // Test-only routes that exercise the profile check
            routing {
                authenticate {
                    withRoles(Role.ADMINISTRATOR) {
                        get("/test/admin-only") { call.respondText("admin area") }
                    }
                }
            }
        }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    /** Adds a user directly in the database, as an administrator would. */
    private fun createUser(role: Role, active: Boolean = true): Pair<String, String> {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val password = "user-password-123"
        createDataSource(database).use { dataSource ->
            PostgresUserRepository(connectExposed(dataSource)).create(
                User(UUID.randomUUID(), email, "User", role, active, BcryptPasswordHasher(cost = 4).hash(password)),
                Instant.now(),
            )
        }
        return email to password
    }

    private suspend fun HttpClient.login(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) =
        post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password))
        }

    private suspend fun HttpClient.refresh(refreshToken: String) =
        post("/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(refreshToken))
        }

    @Test
    fun login_returnsTokensThatAuthenticateRequests() = authTest { client ->
        val response = client.login()
        assertEquals(HttpStatusCode.OK, response.status)
        val auth = response.body<AuthResponse>()
        assertEquals(ADMIN_EMAIL, auth.user.email)
        assertEquals(Role.ADMINISTRATOR, auth.user.role)
        assertEquals(3600, auth.accessTokenExpiresInSeconds)
        assertEquals(24 * 3600, auth.refreshTokenExpiresInSeconds)

        val me = client.get("/auth/me") { bearerAuth(auth.accessToken) }
        assertEquals(HttpStatusCode.OK, me.status)
        assertEquals(auth.user, me.body<UserResponse>())
    }

    @Test
    fun login_rejectsWrongPassword() = authTest { client ->
        val response = client.login(password = "wrong-password")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(ErrorCodes.INVALID_CREDENTIALS, response.body<ErrorResponse>().code)
    }

    @Test
    fun login_rejectsInactiveUser() = authTest { client ->
        val (email, password) = createUser(Role.MAINTENANCE_TECHNICIAN, active = false)

        assertEquals(HttpStatusCode.Unauthorized, client.login(email, password).status)
    }

    @Test
    fun login_blocksAfterFiveFailures() = authTest { client ->
        repeat(5) { client.login(password = "wrong-password") }

        val response = client.login()
        assertEquals(HttpStatusCode.TooManyRequests, response.status)
        assertEquals(ErrorCodes.TOO_MANY_ATTEMPTS, response.body<ErrorResponse>().code)
    }

    @Test
    fun login_rejectsMalformedBody() = authTest { client ->
        val response = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email": "only-email@alarmes24.pt"}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(ErrorCodes.INVALID_REQUEST, response.body<ErrorResponse>().code)
    }

    @Test
    fun login_rejectsNonJsonBody() = authTest { client ->
        val response = client.post("/auth/login") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody("email=a&password=b")
        }

        assertEquals(HttpStatusCode.UnsupportedMediaType, response.status)
        assertEquals(ErrorCodes.INVALID_REQUEST, response.body<ErrorResponse>().code)
    }

    @Test
    fun protectedRoutes_rejectMissingOrInvalidToken() = authTest { client ->
        val missing = client.get("/auth/me")
        assertEquals(HttpStatusCode.Unauthorized, missing.status)
        assertEquals(ErrorCodes.UNAUTHORIZED, missing.body<ErrorResponse>().code)

        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth("not-a-jwt") }.status)
    }

    @Test
    fun refresh_rotatesTokensAndRejectsReuse() = authTest { client ->
        val first = client.login().body<AuthResponse>()

        val refreshed = client.refresh(first.refreshToken)
        assertEquals(HttpStatusCode.OK, refreshed.status)
        val second = refreshed.body<AuthResponse>()
        assertNotEquals(first.refreshToken, second.refreshToken)

        // Reusing the old token ends the session, so even the new tokens stop working
        val reused = client.refresh(first.refreshToken)
        assertEquals(HttpStatusCode.Unauthorized, reused.status)
        assertEquals(ErrorCodes.INVALID_REFRESH_TOKEN, reused.body<ErrorResponse>().code)
        assertEquals(HttpStatusCode.Unauthorized, client.refresh(second.refreshToken).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth(second.accessToken) }.status)
    }

    @Test
    fun logout_revokesAccessAndRefreshTokens() = authTest { client ->
        val auth = client.login().body<AuthResponse>()

        assertEquals(HttpStatusCode.NoContent, client.post("/auth/logout") { bearerAuth(auth.accessToken) }.status)

        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth(auth.accessToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.refresh(auth.refreshToken).status)
    }

    @Test
    fun logout_endsOnlyTheCurrentSession() = authTest { client ->
        val phone = client.login().body<AuthResponse>()
        val tablet = client.login().body<AuthResponse>()

        client.post("/auth/logout") { bearerAuth(phone.accessToken) }

        assertEquals(HttpStatusCode.OK, client.get("/auth/me") { bearerAuth(tablet.accessToken) }.status)
    }

    @Test
    fun roleCheck_allowsMatchingProfileAndForbidsOthers() = authTest { client ->
        val admin = client.login().body<AuthResponse>()
        val (email, password) = createUser(Role.MAINTENANCE_TECHNICIAN)
        val technician = client.login(email, password).body<AuthResponse>()

        val allowed = client.get("/test/admin-only") { bearerAuth(admin.accessToken) }
        assertEquals(HttpStatusCode.OK, allowed.status)
        assertEquals("admin area", allowed.bodyAsText())

        val forbidden = client.get("/test/admin-only") { bearerAuth(technician.accessToken) }
        assertEquals(HttpStatusCode.Forbidden, forbidden.status)
        assertEquals(ErrorCodes.FORBIDDEN, forbidden.body<ErrorResponse>().code)

        assertEquals(HttpStatusCode.Unauthorized, client.get("/test/admin-only").status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
