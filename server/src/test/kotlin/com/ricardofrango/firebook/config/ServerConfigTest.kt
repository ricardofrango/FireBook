package com.ricardofrango.firebook.config

import io.ktor.server.config.*
import kotlin.test.*

class ServerConfigTest {

    @Test
    fun from_readsEnvironment() {
        val config = ServerConfig.from(MapApplicationConfig("firebook.environment" to "prod"))

        assertEquals(Environment.PROD, config.environment)
    }

    @Test
    fun from_failsWhenEnvironmentIsMissing() {
        val error = assertFailsWith<IllegalStateException> { ServerConfig.from(MapApplicationConfig()) }

        assertContains(error.message.orEmpty(), "FIREBOOK_ENV")
    }

    @Test
    fun from_failsWhenEnvironmentIsUnknown() {
        assertFailsWith<IllegalArgumentException> {
            ServerConfig.from(MapApplicationConfig("firebook.environment" to "local"))
        }
    }
}
