package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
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
        store.setUser(com.ricardofrango.firebook.auth.testUser)
        assertNull(store.user.value)

        store.save(SessionTokens("access", "refresh"))
        store.setUser(com.ricardofrango.firebook.auth.testUser)
        assertEquals(com.ricardofrango.firebook.auth.testUser, store.user.value)

        // A refresh the server rejects clears the session, and with it the user
        store.clear()
        assertNull(store.user.value)
    }

    @Test
    fun user_isStoredWithTheSession_andRestoredOnStart_withNoNetwork() {
        val storage = InMemoryTokenStorage()
        val user = com.ricardofrango.firebook.auth.testUser
        SessionStore(storage).save(SessionTokens("access", "refresh"), user)
        // Only what the owner check and the screens need: no email
        assertEquals(StoredUser(user.id, user.name, user.role.id), storage.tokens?.user)

        // A restart: the user is known from storage alone
        val restarted = SessionStore(storage)
        assertTrue(restarted.isSignedIn.value)
        assertEquals(user.copy(email = ""), restarted.user.value)

        // A refresh keeps the user with the new tokens; the server's answer replaces it
        restarted.save(SessionTokens("access-2", "refresh-2"))
        assertEquals(StoredUser(user.id, user.name, user.role.id), storage.tokens?.user)
        restarted.setUser(user.copy(name = "Ana S.", mustChangePassword = true))
        assertEquals(StoredUser(user.id, "Ana S.", user.role.id, mustChangePassword = true), storage.tokens?.user)
        assertEquals("access-2", storage.tokens?.accessToken)

        restarted.clear()
        assertNull(SessionStore(storage).user.value)
    }

    @Test
    fun storedUser_withARoleThisBuildDoesNotKnow_isNotRestored() {
        val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", "retired_role")))

        val store = SessionStore(storage)

        assertTrue(store.isSignedIn.value)
        assertNull(store.user.value)
    }
}
