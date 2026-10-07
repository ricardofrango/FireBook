package com.ricardofrango.firebook.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppConfigTest {

    @Test
    fun create_parsesEnvironmentAndUrl() {
        val config = AppConfig.create("stg", "https://stg.example.com")

        assertEquals(Environment.STG, config.environment)
        assertEquals("https://stg.example.com", config.apiBaseUrl)
        assertTrue(config.isApiConfigured)
    }

    @Test
    fun create_removesTrailingSlashAndWhitespace() {
        val config = AppConfig.create("prod", " https://api.example.com/ ")

        assertEquals("https://api.example.com", config.apiBaseUrl)
    }

    @Test
    fun create_allowsHttpForDev() {
        val config = AppConfig.create("dev", "http://10.0.2.2:8080")

        assertEquals("http://10.0.2.2:8080", config.apiBaseUrl)
    }

    @Test
    fun create_rejectsHttpOutsideDev() {
        assertFailsWith<IllegalArgumentException> { AppConfig.create("stg", "http://stg.example.com") }
        assertFailsWith<IllegalArgumentException> { AppConfig.create("prod", "http://api.example.com") }
    }

    @Test
    fun create_allowsEmptyUrlUntilConfigured() {
        val config = AppConfig.create("prod", "")

        assertEquals("", config.apiBaseUrl)
        assertFalse(config.isApiConfigured)
    }

    @Test
    fun create_rejectsUnknownEnvironment() {
        assertFailsWith<IllegalArgumentException> { AppConfig.create("qa", "") }
    }
}
