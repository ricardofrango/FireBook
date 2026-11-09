package com.ricardofrango.firebook.users.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.util.UUID
import kotlin.test.*

class UsersRoutesTest {

    private fun usersTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf(
                    "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                    "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                ),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.login(email: String, password: String) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) =
        login(email, password).body<AuthResponse>().accessToken

    private suspend fun HttpClient.createUser(token: String, email: String, role: Role = Role.MAINTENANCE_TECHNICIAN, name: String = "Ana Mendes") =
        post("/users") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, name, role))
        }

    private suspend fun HttpClient.updateUser(token: String, id: String, request: UpdateUserRequest) = put("/users/$id") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(request)
    }

    private suspend fun HttpClient.changePassword(token: String, current: String, new: String) = post("/auth/change-password") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(ChangePasswordRequest(current, new))
    }

    private suspend fun HttpResponse.errorCode() = body<ErrorResponse>().code

    @Test
    fun createdUser_mustChangeTemporaryPassword_beforeUsingTheApp() = usersTest { client ->
        val admin = client.token()
        val created = client.createUser(admin, "Novo.Admin@alarmes24.pt", Role.ADMINISTRATOR)
        assertEquals(HttpStatusCode.Created, created.status)
        val body = created.body<TemporaryPasswordResponse>()
        assertEquals("novo.admin@alarmes24.pt", body.user.email)
        assertTrue(body.user.mustChangePassword)
        assertEquals(16, body.temporaryPassword.length)

        // Login works with the temporary password, and the app is told to ask for a new one
        val login = client.login("novo.admin@alarmes24.pt", body.temporaryPassword).body<AuthResponse>()
        assertTrue(login.user.mustChangePassword)
        val token = login.accessToken
        assertTrue(client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>().mustChangePassword)

        // Feature routes are refused until the password is changed
        val refused = client.get("/users") { bearerAuth(token) }
        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertEquals(ErrorCodes.PASSWORD_CHANGE_REQUIRED, refused.errorCode())

        assertEquals(HttpStatusCode.NoContent, client.changePassword(token, body.temporaryPassword, "my-own-password-1").status)

        // Same session keeps working, now with access
        assertEquals(HttpStatusCode.OK, client.get("/users") { bearerAuth(token) }.status)
        assertFalse(client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>().mustChangePassword)
        assertEquals(HttpStatusCode.Unauthorized, client.login("novo.admin@alarmes24.pt", body.temporaryPassword).status)
        assertEquals(HttpStatusCode.OK, client.login("novo.admin@alarmes24.pt", "my-own-password-1").status)
    }

    @Test
    fun usersRoutes_areForAdministratorsOnly() = usersTest { client ->
        val admin = client.token()
        val technician = client.createUser(admin, "tecnico@alarmes24.pt").body<TemporaryPasswordResponse>()
        val technicianToken = client.token("tecnico@alarmes24.pt", technician.temporaryPassword)
        client.changePassword(technicianToken, technician.temporaryPassword, "technician-password-1")

        val list = client.get("/users") { bearerAuth(technicianToken) }
        assertEquals(HttpStatusCode.Forbidden, list.status)
        assertEquals(ErrorCodes.FORBIDDEN, list.errorCode())
        assertEquals(HttpStatusCode.Forbidden, client.createUser(technicianToken, "x@alarmes24.pt").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/users").status)
    }

    @Test
    fun list_returnsUsersByName() = usersTest { client ->
        val admin = client.token()
        client.createUser(admin, "b@alarmes24.pt", name = "Beatriz")
        client.createUser(admin, "a@alarmes24.pt", name = "Afonso", role = Role.ADMINISTRATIVE)

        val users = client.get("/users") { bearerAuth(admin) }.body<List<ManagedUserResponse>>()

        assertEquals(listOf("Administrator", "Afonso", "Beatriz"), users.map { it.name })
        assertEquals(Role.ADMINISTRATIVE, users[1].role)
    }

    @Test
    fun create_validatesInput() = usersTest { client ->
        val admin = client.token()

        assertEquals(ErrorCodes.INVALID_EMAIL, client.createUser(admin, "not-an-email").errorCode())
        assertEquals(ErrorCodes.INVALID_NAME, client.createUser(admin, "a@alarmes24.pt", name = " ").errorCode())
        assertEquals(ErrorCodes.EMAIL_IN_USE, client.createUser(admin, ADMIN_EMAIL.uppercase()).errorCode())
        val unknownRole = client.post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"email":"a@alarmes24.pt","name":"A","role":"owner"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, unknownRole.status)
    }

    @Test
    fun deactivatingUser_endsTheirSessionsAndBlocksLogin() = usersTest { client ->
        val admin = client.token()
        val created = client.createUser(admin, "tecnico@alarmes24.pt").body<TemporaryPasswordResponse>()
        val technicianToken = client.token("tecnico@alarmes24.pt", created.temporaryPassword)

        val updated = client.updateUser(admin, created.user.id, UpdateUserRequest("tecnico@alarmes24.pt", "Ana", Role.MAINTENANCE_TECHNICIAN, active = false))

        assertEquals(HttpStatusCode.OK, updated.status)
        assertFalse(updated.body<ManagedUserResponse>().active)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth(technicianToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.login("tecnico@alarmes24.pt", created.temporaryPassword).status)
    }

    @Test
    fun update_protectsOwnAccessAndLastAdministrator() = usersTest { client ->
        val admin = client.token()
        val me = client.get("/auth/me") { bearerAuth(admin) }.body<UserResponse>()

        val ownDemotion = client.updateUser(admin, me.id, UpdateUserRequest(me.email, me.name, Role.ADMINISTRATIVE, active = true))
        assertEquals(HttpStatusCode.Conflict, ownDemotion.status)
        assertEquals(ErrorCodes.OWN_ACCOUNT, ownDemotion.errorCode())

        val renamed = client.updateUser(admin, me.id, UpdateUserRequest(me.email, "Admin Renamed", Role.ADMINISTRATOR, active = true))
        assertEquals("Admin Renamed", renamed.body<ManagedUserResponse>().name)

        assertEquals(HttpStatusCode.NotFound, client.updateUser(admin, UUID.randomUUID().toString(), UpdateUserRequest(me.email, "A", Role.ADMINISTRATOR, true)).status)
        assertEquals(HttpStatusCode.NotFound, client.updateUser(admin, "not-a-uuid", UpdateUserRequest(me.email, "A", Role.ADMINISTRATOR, true)).status)
    }

    @Test
    fun resetPassword_givesNewTemporaryPasswordAndEndsSessions() = usersTest { client ->
        val admin = client.token()
        val created = client.createUser(admin, "tecnico@alarmes24.pt").body<TemporaryPasswordResponse>()
        val technicianToken = client.token("tecnico@alarmes24.pt", created.temporaryPassword)
        client.changePassword(technicianToken, created.temporaryPassword, "technician-password-1")

        val reset = client.post("/users/${created.user.id}/reset-password") { bearerAuth(admin) }

        assertEquals(HttpStatusCode.OK, reset.status)
        val body = reset.body<TemporaryPasswordResponse>()
        assertTrue(body.user.mustChangePassword)
        assertNotEquals(created.temporaryPassword, body.temporaryPassword)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth(technicianToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.login("tecnico@alarmes24.pt", "technician-password-1").status)
        assertTrue(client.login("tecnico@alarmes24.pt", body.temporaryPassword).body<AuthResponse>().user.mustChangePassword)

        val me = client.get("/auth/me") { bearerAuth(admin) }.body<UserResponse>()
        assertEquals(ErrorCodes.OWN_ACCOUNT, client.post("/users/${me.id}/reset-password") { bearerAuth(admin) }.errorCode())
    }

    @Test
    fun changePassword_validatesAndEndsOtherSessions() = usersTest { client ->
        val first = client.token()
        val second = client.token()

        assertEquals(ErrorCodes.WRONG_PASSWORD, client.changePassword(first, "wrong-password", "another-password-1").errorCode())
        assertEquals(ErrorCodes.INVALID_PASSWORD, client.changePassword(first, ADMIN_PASSWORD, "short").errorCode())
        assertEquals(ErrorCodes.SAME_PASSWORD, client.changePassword(first, ADMIN_PASSWORD, ADMIN_PASSWORD).errorCode())

        assertEquals(HttpStatusCode.NoContent, client.changePassword(first, ADMIN_PASSWORD, "another-password-1").status)
        assertEquals(HttpStatusCode.OK, client.get("/auth/me") { bearerAuth(first) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/auth/me") { bearerAuth(second) }.status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
