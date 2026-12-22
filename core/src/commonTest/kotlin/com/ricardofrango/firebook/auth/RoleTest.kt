package com.ricardofrango.firebook.auth

import com.ricardofrango.firebook.auth.api.UserResponse
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RoleTest {

    @Test
    fun fromId_returnsMatchingRole() {
        Role.entries.forEach { assertEquals(it, Role.fromId(it.id)) }
    }

    @Test
    fun fromId_rejectsUnknownRole() {
        assertFailsWith<IllegalArgumentException> { Role.fromId("superuser") }
    }

    @Test
    fun serializesAsItsId() {
        val user = UserResponse(id = "1", email = "a@b.pt", name = "A", role = Role.COORDINATOR_TECHNICIAN)

        val json = Json.encodeToString(user)

        assertEquals("""{"id":"1","email":"a@b.pt","name":"A","role":"coordinator_technician"}""", json)
        assertEquals(user, Json.decodeFromString<UserResponse>(json))
    }

    @Test
    fun technicianInCharge_hasItsOwnId() {
        assertEquals(Role.TECHNICIAN_IN_CHARGE, Role.fromId("technician_in_charge"))
        val user = UserResponse(id = "1", email = "a@b.pt", name = "A", role = Role.TECHNICIAN_IN_CHARGE)
        assertEquals(user, Json.decodeFromString<UserResponse>(Json.encodeToString(user)))
    }

    @Test
    fun userResponse_withoutSignatureFields_decodesWithDefaults() {
        val old = Json.decodeFromString<UserResponse>("""{"id":"1","email":"a@b.pt","name":"A","role":"administrator"}""")

        assertEquals(false, old.hasSignature)
        assertEquals(null, old.signature)
    }
}
