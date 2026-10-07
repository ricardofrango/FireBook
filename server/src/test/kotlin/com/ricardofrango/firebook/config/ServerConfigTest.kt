package com.ricardofrango.firebook.config

import io.ktor.server.config.*
import kotlin.test.*

class ServerConfigTest {

    private val validSettings = mapOf(
        "firebook.environment" to "prod",
        "firebook.database.url" to "jdbc:postgresql://db.example.com:5432/firebook_prod",
        "firebook.database.user" to "firebook",
        "firebook.database.password" to "secret",
    )

    private fun configWith(vararg overrides: Pair<String, String>, without: String? = null): MapApplicationConfig {
        val settings = (validSettings + overrides).filterKeys { it != without }
        return MapApplicationConfig(*settings.toList().toTypedArray())
    }

    @Test
    fun from_readsAllSettings() {
        val config = ServerConfig.from(configWith())

        assertEquals(Environment.PROD, config.environment)
        assertEquals("jdbc:postgresql://db.example.com:5432/firebook_prod", config.database.url)
        assertEquals("firebook", config.database.user)
        assertEquals("secret", config.database.password)
        assertEquals(10, config.database.maxPoolSize)
    }

    @Test
    fun from_failsWhenEnvironmentIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.environment")) }

        assertContains(error.message.orEmpty(), "FIREBOOK_ENV")
    }

    @Test
    fun from_failsWhenEnvironmentIsUnknown() {
        assertFailsWith<IllegalArgumentException> {
            ServerConfig.from(configWith("firebook.environment" to "local"))
        }
    }

    @Test
    fun from_failsWhenDatabaseUrlIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.database.url")) }

        assertContains(error.message.orEmpty(), "DATABASE_URL")
    }

    @Test
    fun from_rejectsNonPostgresDatabaseUrl() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.database.url" to "jdbc:h2:mem:firebook"))
        }
    }

    @Test
    fun from_failsWhenDatabaseUserIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(configWith(without = "firebook.database.user")) }

        assertContains(error.message.orEmpty(), "DATABASE_USER")
    }

    @Test
    fun from_rejectsInvalidPoolSize() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.from(configWith("firebook.database.maxPoolSize" to "0"))
        }
    }

    @Test
    fun databaseConfig_toStringHidesPassword() {
        val config = ServerConfig.from(configWith())

        assertFalse(config.toString().contains("secret"))
    }
}
