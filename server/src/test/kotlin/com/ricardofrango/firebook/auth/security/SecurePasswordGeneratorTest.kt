package com.ricardofrango.firebook.auth.security

import kotlin.test.*

class SecurePasswordGeneratorTest {
    private val generator = SecurePasswordGenerator()

    @Test
    fun generate_usesLengthAndAlphabet() {
        repeat(100) {
            val password = generator.generate()
            assertEquals(SecurePasswordGenerator.LENGTH, password.length)
            assertTrue(password.all { it in SecurePasswordGenerator.ALPHABET }, password)
        }
    }

    @Test
    fun generate_hasNoLookAlikesAndDiffersEachTime() {
        assertTrue(SecurePasswordGenerator.ALPHABET.none { it in "0O1lI" })
        assertEquals(1000, List(1000) { generator.generate() }.toSet().size)
    }
}
