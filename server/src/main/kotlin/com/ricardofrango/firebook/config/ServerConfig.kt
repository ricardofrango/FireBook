package com.ricardofrango.firebook.config

import io.ktor.server.config.ApplicationConfig

/**
 * Server settings for the [environment] it runs in, read from `application.conf`
 * and its environment variable overrides.
 */
data class ServerConfig(
    val environment: Environment,
) {
    companion object {
        /**
         * Reads the settings from [config].
         *
         * @throws IllegalStateException if `firebook.environment` (`FIREBOOK_ENV`) is not set.
         * @throws IllegalArgumentException if the environment is not `dev`, `stg`, or `prod`.
         */
        fun from(config: ApplicationConfig): ServerConfig {
            val environmentId = config.propertyOrNull("firebook.environment")?.getString()
                ?: error("FIREBOOK_ENV is not set. Expected one of: ${Environment.entries.joinToString { it.id }}")
            return ServerConfig(environment = Environment.fromId(environmentId))
        }
    }
}
