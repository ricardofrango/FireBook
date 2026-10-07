package com.ricardofrango.firebook.config

import io.ktor.server.config.ApplicationConfig

/**
 * Server settings for the [environment] it runs in, read from `application.conf`
 * and its environment variable overrides.
 */
data class ServerConfig(
    val environment: Environment,
    val database: DatabaseConfig,
) {
    companion object {
        /**
         * Reads the settings from [config].
         *
         * @throws IllegalStateException if a required setting is missing or invalid.
         * @throws IllegalArgumentException if the environment is not `dev`, `stg`, or `prod`.
         */
        fun from(config: ApplicationConfig): ServerConfig {
            val environmentId = config.propertyOrNull("firebook.environment")?.getString()
                ?: error("FIREBOOK_ENV is not set. Expected one of: ${Environment.entries.joinToString { it.id }}")
            return ServerConfig(
                environment = Environment.fromId(environmentId),
                database = DatabaseConfig.from(config),
            )
        }
    }
}

/**
 * Connection settings for the environment's PostgreSQL database.
 *
 * @property url JDBC URL, for example `jdbc:postgresql://localhost:5432/firebook_dev`.
 */
data class DatabaseConfig(
    val url: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int,
) {
    // Keeps the password out of logs and error messages
    override fun toString(): String = "DatabaseConfig(url=$url, user=$user, maxPoolSize=$maxPoolSize)"

    companion object {
        fun from(config: ApplicationConfig): DatabaseConfig {
            val url = config.propertyOrNull("firebook.database.url")?.getString()
                ?: error("DATABASE_URL is not set")
            check(url.startsWith("jdbc:postgresql://")) {
                "DATABASE_URL must be a PostgreSQL JDBC URL (jdbc:postgresql://...)"
            }
            val user = config.propertyOrNull("firebook.database.user")?.getString()
                ?: error("DATABASE_USER is not set")
            val password = config.propertyOrNull("firebook.database.password")?.getString().orEmpty()
            val maxPoolSize = config.propertyOrNull("firebook.database.maxPoolSize")?.getString() ?: "10"
            return DatabaseConfig(
                url = url,
                user = user,
                password = password,
                maxPoolSize = maxPoolSize.toIntOrNull()?.takeIf { it > 0 }
                    ?: error("DATABASE_MAX_POOL_SIZE must be a positive number"),
            )
        }
    }
}
