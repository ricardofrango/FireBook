package com.ricardofrango.firebook.auth.domain

import java.util.UUID
import kotlin.test.*

class RefreshTokenTest {

    @Test
    fun generatedToken_parsesBack() {
        val token = RefreshToken.generate(UUID.randomUUID())

        assertEquals(token, RefreshToken.parse(token.value))
    }

    @Test
    fun generatedTokens_areUnique() {
        val sessionId = UUID.randomUUID()

        assertNotEquals(RefreshToken.generate(sessionId).secret, RefreshToken.generate(sessionId).secret)
    }

    @Test
    fun hash_isNotTheSecret() {
        val token = RefreshToken.generate(UUID.randomUUID())

        assertNotEquals(token.secret, token.hash())
        assertTrue(RefreshToken.hashesMatch(token.hash(), RefreshToken.hashSecret(token.secret)))
    }

    @Test
    fun parse_rejectsMalformedValues() {
        assertNull(RefreshToken.parse(""))
        assertNull(RefreshToken.parse("no-dot"))
        assertNull(RefreshToken.parse("not-a-uuid.secret"))
        assertNull(RefreshToken.parse("${UUID.randomUUID()}."))
    }
}
