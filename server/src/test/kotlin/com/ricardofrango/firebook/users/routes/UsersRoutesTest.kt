package com.ricardofrango.firebook.users.routes

import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import io.ktor.client.statement.bodyAsText
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.SignersResponse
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

    private suspend fun HttpClient.createUser(token: String, email: String, role: Role = Role.MAINTENANCE_TECHNICIAN, name: String = "Ana Mendes", nif: String? = null) =
        post("/users") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, name, role, nif))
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

    /** Creates a user and signs them in with a password of their own. */
    private suspend fun HttpClient.signedIn(admin: String, email: String, role: Role, name: String, nif: String? = null): Pair<String, String> {
        val created = createUser(admin, email, role, name, nif).body<TemporaryPasswordResponse>()
        val temporary = token(email, created.temporaryPassword)
        changePassword(temporary, created.temporaryPassword, "my-own-password-1")
        return token(email, "my-own-password-1") to created.user.id
    }

    private suspend fun HttpClient.saveSignature(token: String, signature: String) = put("/auth/me/signature") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(SaveSignatureRequest(signature))
    }

    @Test
    fun technicianInCharge_requiresAValidNif() = usersTest { client ->
        val admin = client.token()
        val role = Role.TECHNICIAN_IN_CHARGE

        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.createUser(admin, "a@alarmes24.pt", role).errorCode())
        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.createUser(admin, "a@alarmes24.pt", role, nif = "  ").errorCode())
        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.createUser(admin, "a@alarmes24.pt", role, nif = "501964840").errorCode())

        val created = client.createUser(admin, "a@alarmes24.pt", role, nif = "501 964 843")
        assertEquals(HttpStatusCode.Created, created.status)
        assertEquals("501964843", created.body<TemporaryPasswordResponse>().user.nif)
        assertEquals("501964843", client.get("/users") { bearerAuth(admin) }.body<List<ManagedUserResponse>>().single { it.email == "a@alarmes24.pt" }.nif)
    }

    @Test
    fun nif_isOptionalForOtherProfiles_butValidatedWhenGiven() = usersTest { client ->
        val admin = client.token()

        val without = client.createUser(admin, "b@alarmes24.pt", Role.COORDINATOR_TECHNICIAN)
        assertEquals(HttpStatusCode.Created, without.status)
        assertNull(without.body<TemporaryPasswordResponse>().user.nif)
        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.createUser(admin, "c@alarmes24.pt", Role.ADMINISTRATIVE, nif = "123456780").errorCode())

        val id = without.body<TemporaryPasswordResponse>().user.id
        val update = UpdateUserRequest("b@alarmes24.pt", "Ana Mendes", Role.TECHNICIAN_IN_CHARGE, active = true)
        assertEquals(ErrorCodes.INVALID_TAX_NUMBER, client.updateUser(admin, id, update).errorCode())
        val updated = client.updateUser(admin, id, update.copy(nif = "501964843"))
        assertEquals(HttpStatusCode.OK, updated.status)
        assertEquals(listOf(setOf(Role.TECHNICIAN_IN_CHARGE), "501964843"), updated.body<ManagedUserResponse>().let { listOf(it.roles, it.nif) })
    }

    @Test
    fun signature_isSavedByTheUserAndReadFromMe() = usersTest { client ->
        val admin = client.token()
        val (token, _) = client.signedIn(admin, "d@alarmes24.pt", Role.MAINTENANCE_TECHNICIAN, "Diogo")

        val before = client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>()
        assertFalse(before.hasSignature)
        assertNull(before.signature)

        assertEquals(ErrorCodes.MISSING_SIGNATURE, client.saveSignature(token, "   ").errorCode())
        assertEquals(HttpStatusCode.Unauthorized, client.put("/auth/me/signature") {
            contentType(ContentType.Application.Json)
            setBody(SaveSignatureRequest("M0 0 L10 10"))
        }.status)

        assertEquals(HttpStatusCode.NoContent, client.saveSignature(token, " M0 0 L10 10 ").status)
        val saved = client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>()
        assertTrue(saved.hasSignature)
        assertEquals("M0 0 L10 10", saved.signature)

        client.saveSignature(token, "M1 1 L5 5")
        assertEquals("M1 1 L5 5", client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>().signature)
    }

    @Test
    fun signers_listsActiveUsersOfTheProfileWithASignature() = usersTest { client ->
        val admin = client.token()
        val (inCharge, _) = client.signedIn(admin, "r@alarmes24.pt", Role.TECHNICIAN_IN_CHARGE, "Rita Responsável", nif = "501964843")
        val (coordinator, coordinatorId) = client.signedIn(admin, "c@alarmes24.pt", Role.COORDINATOR_TECHNICIAN, "Carla Coordenadora")
        val (unsigned, _) = client.signedIn(admin, "u@alarmes24.pt", Role.TECHNICIAN_IN_CHARGE, "Ulisses Sem Assinatura", nif = "501964843")
        val (gone, goneId) = client.signedIn(admin, "g@alarmes24.pt", Role.COORDINATOR_TECHNICIAN, "Gil Inativo")
        val (technician, _) = client.signedIn(admin, "t@alarmes24.pt", Role.MAINTENANCE_TECHNICIAN, "Tiago Técnico")
        client.saveSignature(inCharge, "M0 0 L1 1")
        client.saveSignature(coordinator, "M2 2 L3 3")
        client.saveSignature(gone, "M4 4 L5 5")
        client.saveSignature(technician, "M6 6 L7 7")
        client.updateUser(admin, goneId, UpdateUserRequest("g@alarmes24.pt", "Gil Inativo", Role.COORDINATOR_TECHNICIAN, active = false))

        // Every signed-in profile may ask, even one without a signature of its own
        for (token in listOf(admin, technician, unsigned)) {
            val signers = client.get("/signers") { bearerAuth(token) }.body<SignersResponse>()
            assertEquals(listOf("Rita Responsável"), signers.techniciansInCharge.map { it.name })
            assertEquals("M0 0 L1 1", signers.techniciansInCharge.single().signature)
            assertEquals(listOf(SignerResponse(coordinatorId, "Carla Coordenadora", "M2 2 L3 3")), signers.coordinators)
        }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/signers").status)
    }

    @Test
    fun oldAppRequest_withOnlyRole_isReadAsOneProfile() = usersTest { client ->
        val admin = client.token()

        val created = client.post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"email":"old@alarmes24.pt","name":"Old App","role":"administrative"}""")
        }

        assertEquals(HttpStatusCode.Created, created.status)
        val user = created.body<TemporaryPasswordResponse>().user
        assertEquals(setOf(Role.ADMINISTRATIVE), user.roles)
        assertEquals(Role.ADMINISTRATIVE, user.role)
        val updated = client.put("/users/${user.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"email":"old@alarmes24.pt","name":"Old App","role":"coordinator_technician","active":true}""")
        }.body<ManagedUserResponse>()
        assertEquals(setOf(Role.COORDINATOR_TECHNICIAN), updated.roles)
        // Neither role nor roles
        val none = client.post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"email":"none@alarmes24.pt","name":"None"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, none.status)
    }

    @Test
    fun technicianInCharge_isNeverSentInTheSingleRole_whichOlderAppsCannotRead() = usersTest { client ->
        val admin = client.token()
        val created = client.createUser(admin, "r@alarmes24.pt", Role.TECHNICIAN_IN_CHARGE, "Rita", nif = "501964843").bodyAsText()
        val temporary = Json.parseToJsonElement(created).jsonObject.getValue("temporaryPassword").jsonPrimitive.content
        client.changePassword(client.token("r@alarmes24.pt", temporary), temporary, "my-own-password-1")
        val login = client.login("r@alarmes24.pt", "my-own-password-1")
        val session = login.body<AuthResponse>()
        val refresh = client.post("/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(session.refreshToken))
        }.bodyAsText()
        val token = Json.parseToJsonElement(refresh).jsonObject.getValue("accessToken").jsonPrimitive.content
        val responses = mapOf(
            "create" to created,
            "login" to login.bodyAsText(),
            "refresh" to refresh,
            "me" to client.get("/auth/me") { bearerAuth(token) }.bodyAsText(),
            "users" to client.get("/users") { bearerAuth(admin) }.bodyAsText(),
            "technicians" to client.get("/technicians") { bearerAuth(admin) }.bodyAsText(),
        )

        responses.forEach { (name, body) ->
            val single = Regex("\"role\"\\s*:\\s*\"([a-z_]+)\"").findAll(body).map { it.groupValues[1] }.toList()
            assertTrue("coordinator_technician" in single, "$name: $body")
            assertFalse("technician_in_charge" in single, "$name: $body")
            // New apps read every profile
            assertTrue(Regex("\"roles\"\\s*:\\s*\\[\\s*\"technician_in_charge\"").containsMatchIn(body), "$name: $body")
        }
        assertEquals("coordinator_technician", com.auth0.jwt.JWT.decode(token).getClaim("role").asString())
    }

    @Test
    fun oldAppEdit_ofATechnicianInCharge_keepsTheProfileAndTheNif() = usersTest { client ->
        val admin = client.token()
        val user = client.createUser(admin, "r@alarmes24.pt", Role.TECHNICIAN_IN_CHARGE, "Rita", nif = "501964843").body<TemporaryPasswordResponse>().user

        // The old app sends back the single role it was given
        val updated = client.put("/users/${user.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody("""{"email":"r@alarmes24.pt","name":"Rita Nova","role":"coordinator_technician","active":true}""")
        }.body<ManagedUserResponse>()

        assertEquals("Rita Nova", updated.name)
        assertEquals(setOf(Role.TECHNICIAN_IN_CHARGE), updated.roles)
        assertEquals("501964843", updated.nif)
    }

    @Test
    fun signature_cannotBeSaved_withATemporaryPassword() = usersTest { client ->
        val admin = client.token()
        val created = client.createUser(admin, "t@alarmes24.pt").body<TemporaryPasswordResponse>()
        val token = client.token("t@alarmes24.pt", created.temporaryPassword)

        val refused = client.saveSignature(token, "M0 0 L1 1")

        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertEquals(ErrorCodes.PASSWORD_CHANGE_REQUIRED, refused.errorCode())
        client.changePassword(token, created.temporaryPassword, "my-own-password-1")
        assertFalse(client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>().hasSignature)
        assertEquals(HttpStatusCode.NoContent, client.saveSignature(token, "M0 0 L1 1").status)
    }

    @Test
    fun user_withSeveralProfiles_hasTheUnionOfTheirPermissions() = usersTest { client ->
        val admin = client.token()
        val both = setOf(Role.ADMINISTRATIVE, Role.MAINTENANCE_TECHNICIAN)
        val created = client.post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest("both@alarmes24.pt", "Ambos", roles = both))
        }.body<TemporaryPasswordResponse>()
        assertEquals(both, created.user.roles)
        assertEquals(Role.MAINTENANCE_TECHNICIAN, created.user.role)
        val first = client.token("both@alarmes24.pt", created.temporaryPassword)
        client.changePassword(first, created.temporaryPassword, "my-own-password-1")
        val token = client.token("both@alarmes24.pt", "my-own-password-1")
        val customer = CustomerRequest(number = "1", name = "Padaria", mainContact = MainContactDto("Sofia", "+351 229 000 000"))
        val missing = UUID.randomUUID()

        // Administrative: manages customers. Maintenance technician: visits (404, not 403, for an unknown installation)
        assertEquals(HttpStatusCode.Created, client.post("/customers") { bearerAuth(token); contentType(ContentType.Application.Json); setBody(customer) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/installations/$missing/visit-preparation") { bearerAuth(token) }.status)
        // Neither profile validates visits or manages users
        assertEquals(HttpStatusCode.Forbidden, client.post("/visits/$missing/validate") { bearerAuth(token) }.status)
        assertEquals(HttpStatusCode.Forbidden, client.get("/users") { bearerAuth(token) }.status)
        val me = client.get("/auth/me") { bearerAuth(token) }.body<UserResponse>()
        assertEquals(both, me.roles)
        assertEquals(both, client.login("both@alarmes24.pt", "my-own-password-1").body<AuthResponse>().user.roles)
    }

    @Test
    fun tokenWithOnlyTheOldRoleClaim_stillAuthorises() = usersTest { client ->
        val admin = client.token()
        val (_, id) = client.signedIn(admin, "claim@alarmes24.pt", Role.ADMINISTRATIVE, "Claim")
        val session = client.login("claim@alarmes24.pt", "my-own-password-1").body<AuthResponse>()
        // Same secret, issuer and audience as the server; a `role` claim and no `roles`
        val algorithm = com.auth0.jwt.algorithms.Algorithm.HMAC256("test-secret-with-at-least-32-characters")
        val sid = com.auth0.jwt.JWT.decode(session.accessToken).getClaim("sid").asString()
        val old = com.auth0.jwt.JWT.create()
            .withIssuer("firebook").withAudience("firebook-app").withSubject(id)
            .withClaim("sid", sid).withClaim("role", "administrative")
            .withExpiresAt(java.time.Instant.now().plusSeconds(600)).sign(algorithm)

        assertEquals(HttpStatusCode.OK, client.get("/auth/me") { bearerAuth(old) }.status)
        assertEquals(HttpStatusCode.OK, client.get("/signers") { bearerAuth(old) }.status)
    }

    @Test
    fun administratorProfile_removedByAnotherAdministrator_appliesAtOnce() = usersTest { client ->
        val admin = client.token()
        val (second, secondId) = client.signedIn(admin, "second@alarmes24.pt", Role.ADMINISTRATOR, "Segundo")
        assertEquals(HttpStatusCode.OK, client.get("/users") { bearerAuth(second) }.status)

        val removed = client.updateUser(admin, secondId, UpdateUserRequest("second@alarmes24.pt", "Segundo", active = true, roles = setOf(Role.ADMINISTRATIVE)))

        assertEquals(HttpStatusCode.OK, removed.status)
        assertEquals(HttpStatusCode.Forbidden, client.get("/users") { bearerAuth(second) }.status)
    }

    @Test
    fun signers_includeAUserHoldingBothProfilesInBothLists() = usersTest { client ->
        val admin = client.token()
        val (token, id) = client.signedIn(admin, "dual@alarmes24.pt", Role.COORDINATOR_TECHNICIAN, "Dora")
        client.updateUser(admin, id, UpdateUserRequest("dual@alarmes24.pt", "Dora", active = true, nif = "501964843", roles = setOf(Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)))
        client.saveSignature(token, "M0 0 L1 1")

        val signers = client.get("/signers") { bearerAuth(admin) }.body<SignersResponse>()

        assertEquals(listOf(SignerResponse(id, "Dora", "M0 0 L1 1")), signers.techniciansInCharge)
        assertEquals(listOf(SignerResponse(id, "Dora", "M0 0 L1 1")), signers.coordinators)
    }

    @Test
    fun signature_isCapped() = usersTest { client ->
        val admin = client.token()
        val (token, _) = client.signedIn(admin, "cap@alarmes24.pt", Role.MAINTENANCE_TECHNICIAN, "Cap")

        assertEquals(ErrorCodes.SIGNATURE_TOO_LONG, client.saveSignature(token, "M" + "0".repeat(200_000)).errorCode())
        assertEquals(HttpStatusCode.NoContent, client.saveSignature(token, "M" + "0".repeat(199_999)).status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
