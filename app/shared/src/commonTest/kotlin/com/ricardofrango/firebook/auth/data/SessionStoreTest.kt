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
}
