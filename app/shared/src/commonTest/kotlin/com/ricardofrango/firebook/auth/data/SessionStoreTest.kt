package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.testUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionStoreTest {

    @Test
    fun startsSignedInWhenTokensAreStored() {
        val store = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))

        assertTrue(store.isSignedIn.value)
    }

    @Test
    fun saveAndClearUpdateStorageAndState() {
        val storage = InMemoryTokenStorage()
        val store = SessionStore(storage)
        assertFalse(store.isSignedIn.value)

        store.save(SessionTokens("access", "refresh"))
        assertTrue(store.isSignedIn.value)
        assertEquals(SessionTokens("access", "refresh"), storage.tokens)

        store.clear()
        assertFalse(store.isSignedIn.value)
        assertNull(storage.tokens)
    }

    @Test
    fun tokensAreHiddenInText() {
        assertEquals("SessionTokens(***)", SessionTokens("access", "refresh").toString())
    }

    @Test
    fun user_isKeptOnlyWhileSignedIn() {
        val store = SessionStore(InMemoryTokenStorage())
        store.setUser(com.ricardofrango.firebook.auth.testUser, store.currentGeneration())
        assertNull(store.user.value)

        store.save(SessionTokens("access", "refresh"))
        store.setUser(com.ricardofrango.firebook.auth.testUser, store.currentGeneration())
        assertEquals(com.ricardofrango.firebook.auth.testUser, store.user.value)

        // A refresh the server rejects clears the session, and with it the user
        store.clear()
        assertNull(store.user.value)
    }

    @Test
    fun user_emailIsStored_andRestoredAfterARestart() {
        val storage = InMemoryTokenStorage()
        SessionStore(storage).save(SessionTokens("access", "refresh"), testUser)

        assertEquals(testUser.email, storage.tokens?.user?.email)
        assertEquals(testUser.email, SessionStore(storage).user.value?.email)
    }

    @Test
    fun user_storedBeforeEmailWasKept_restoresWithEmptyEmail() {
        val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", "maintenance_technician")))

        assertEquals("", SessionStore(storage).user.value?.email)
    }

    @Test
    fun user_isStoredWithTheSession_andRestoredOnStart_withNoNetwork() {
        val storage = InMemoryTokenStorage()
        val user = com.ricardofrango.firebook.auth.testUser
        SessionStore(storage).save(SessionTokens("access", "refresh"), user)
        // What the owner check, the screens and the password save need
        assertEquals(StoredUser(user.id, user.name, user.roles.single().id, email = user.email, roles = listOf(user.roles.single().id)), storage.tokens?.user)

        // A restart: the user is known from storage alone
        val restarted = SessionStore(storage)
        assertTrue(restarted.isSignedIn.value)
        assertEquals(user, restarted.user.value)

        // A refresh keeps the user with the new tokens; the server's answer replaces it
        restarted.save(SessionTokens("access-2", "refresh-2"))
        assertEquals(StoredUser(user.id, user.name, user.roles.single().id, email = user.email, roles = listOf(user.roles.single().id)), storage.tokens?.user)
        restarted.setUser(user.copy(name = "Ana S.", mustChangePassword = true), restarted.currentGeneration())
        assertEquals(StoredUser(user.id, "Ana S.", user.roles.single().id, mustChangePassword = true, email = user.email, roles = listOf(user.roles.single().id)), storage.tokens?.user)
        assertEquals("access-2", storage.tokens?.accessToken)

        restarted.clear()
        assertNull(SessionStore(storage).user.value)
    }

    @Test
    fun lateUserAnswer_fromAnEarlierSession_isIgnored() {
        val storage = InMemoryTokenStorage()
        val store = SessionStore(storage)
        val first = com.ricardofrango.firebook.auth.testUser
        store.save(SessionTokens("access-1", "refresh-1"), first)
        // A /auth/me request starts under the first session
        val asked = store.currentGeneration()

        // The first session ends, and another technician signs in before the answer arrives
        store.clear()
        val second = first.copy(id = "user-2", name = "Bruno")
        store.save(SessionTokens("access-2", "refresh-2"), second)

        store.setUser(first.copy(name = "Ana S."), asked)

        assertEquals(second, store.user.value)
        assertEquals(StoredUser(second.id, second.name, second.roles.single().id, email = second.email, roles = listOf(second.roles.single().id)), storage.tokens?.user)
    }

    @Test
    fun lateRefresh_fromAnEarlierSession_neitherWritesNorEndsTheCurrentOne() {
        val storage = InMemoryTokenStorage()
        val store = SessionStore(storage)
        store.save(SessionTokens("access-1", "refresh-1"), com.ricardofrango.firebook.auth.testUser)
        // A refresh starts under the first session
        val refreshing = store.currentGeneration()

        store.clear()
        store.save(SessionTokens("access-2", "refresh-2"), com.ricardofrango.firebook.auth.testUser)

        // The old refresh answers: its tokens are not written, and its rejection does not end the new session
        store.save(SessionTokens("access-old", "refresh-old"), ifGeneration = refreshing)
        store.clear(ifGeneration = refreshing)

        assertTrue(store.isSignedIn.value)
        assertEquals("access-2", storage.tokens?.accessToken)
    }

    @Test
    fun storedUser_withARoleThisBuildDoesNotKnow_isNotRestored() {
        val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", "retired_role")))

        val store = SessionStore(storage)

        assertTrue(store.isSignedIn.value)
        assertNull(store.user.value)
    }

    @Test
    fun severalProfiles_areStoredAndRestored_withTheFirstOneAsTheSingleRole() {
        val storage = InMemoryTokenStorage()
        val user = testUser.copy(roles = setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE))

        SessionStore(storage).save(SessionTokens("access", "refresh"), user)

        val stored = storage.tokens?.user
        assertEquals("technician_in_charge", stored?.role)
        assertEquals(listOf("technician_in_charge", "maintenance_technician"), stored?.roles)
        assertEquals(user.roles, SessionStore(storage).user.value?.roles)
    }

    @Test
    fun sessionStoredWithOnlyTheSingleRole_restoresAOneProfileSet() {
        val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", "coordinator_technician")))

        assertEquals(setOf(Role.COORDINATOR_TECHNICIAN), SessionStore(storage).user.value?.roles)
    }

    @Test
    fun unknownProfiles_areDropped_whileKnownOnesStay() {
        val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", "administrator", roles = listOf("administrator", "retired_role"))))

        assertEquals(setOf(Role.ADMINISTRATOR), SessionStore(storage).user.value?.roles)
    }

    @Test
    fun savedSignature_isStoredWithTheSession_andKnownAfterARestartWithNoNetwork() {
        val storage = InMemoryTokenStorage()
        SessionStore(storage).save(SessionTokens("access", "refresh"), testUser.copy(hasSignature = true, signature = "M1 1 L2 2"))

        val restarted = SessionStore(storage).user.value
        assertEquals(true, restarted?.hasSignature)
        assertEquals("M1 1 L2 2", restarted?.signature)
    }

    @Test
    fun sessionStoredBeforeTheSignatureWasKept_restoresWithNone() {
        val json = """{"accessToken":"a","refreshToken":"r","user":{"id":"u1","name":"Ana","role":"maintenance_technician"}}"""
        val tokens = com.ricardofrango.firebook.network.ApiJson.decodeFromString(SessionTokens.serializer(), json)

        val user = SessionStore(InMemoryTokenStorage(tokens)).user.value
        assertEquals(false, user?.hasSignature)
        assertNull(user?.signature)
    }
}
