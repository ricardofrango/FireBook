package com.ricardofrango.firebook.auth.security

import kotlin.test.*

class BcryptPasswordHasherTest {
    private val hasher = BcryptPasswordHasher(cost = 4)

    @Test
    fun verify_acceptsOriginalPassword() {
        assertTrue(hasher.verify("correct horse", hasher.hash("correct horse")))
    }

    @Test
    fun verify_rejectsOtherPassword() {
        assertFalse(hasher.verify("Correct horse", hasher.hash("correct horse")))
    }

    @Test
    fun hash_isSaltedAndDoesNotContainPassword() {
        val first = hasher.hash("correct horse")

        assertNotEquals(first, hasher.hash("correct horse"))
        assertFalse(first.contains("correct horse"))
    }

    @Test
    fun longPasswords_areFullyCompared() {
        val long = "a".repeat(100)

        assertTrue(hasher.verify(long, hasher.hash(long)))
        assertFalse(hasher.verify(long + "b", hasher.hash(long)))
    }

    @Test
    fun verify_returnsFalseForMalformedHash() {
        assertFalse(hasher.verify("anything", "not-a-bcrypt-hash"))
    }
}
