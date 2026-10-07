package com.ricardofrango.firebook.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EnvironmentTest {

    @Test
    fun fromId_returnsMatchingEnvironment() {
        assertEquals(Environment.DEV, Environment.fromId("dev"))
        assertEquals(Environment.STG, Environment.fromId("stg"))
        assertEquals(Environment.PROD, Environment.fromId("prod"))
    }

    @Test
    fun fromId_ignoresCaseAndWhitespace() {
        assertEquals(Environment.STG, Environment.fromId("  STG "))
    }

    @Test
    fun fromId_rejectsUnknownId() {
        assertFailsWith<IllegalArgumentException> { Environment.fromId("staging") }
    }

    @Test
    fun fromId_rejectsBlankId() {
        assertFailsWith<IllegalArgumentException> { Environment.fromId("") }
    }
}
