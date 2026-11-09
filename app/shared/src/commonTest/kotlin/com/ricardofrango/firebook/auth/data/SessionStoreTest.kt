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
}
