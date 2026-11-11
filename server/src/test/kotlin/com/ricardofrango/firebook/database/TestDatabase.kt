package com.ricardofrango.firebook.database

import com.ricardofrango.firebook.config.DatabaseConfig
import io.ktor.server.config.*
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.util.concurrent.atomic.AtomicInteger

/**
 * One PostgreSQL container shared by all tests (started on first use, requires Docker).
 * Each call to [newDatabase] creates an empty database so tests never share state.
 */
object TestDatabase {
    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer("postgres:18-alpine").apply { start() }
    }
    private val counter = AtomicInteger()

    fun newDatabase(): DatabaseConfig {
        val name = "test_${counter.incrementAndGet()}"
        DriverManager.getConnection(container.jdbcUrl, container.username, container.password).use {
            it.createStatement().use { statement -> statement.execute("CREATE DATABASE $name") }
        }
        return DatabaseConfig(
            url = "jdbc:postgresql://${container.host}:${container.firstMappedPort}/$name",
            user = container.username,
            password = container.password,
            maxPoolSize = 2,
        )
    }

    /**
     * Server configuration for the dev environment pointing at [database] (a new empty one by
     * default), plus any [extra] settings.
     */
    fun newServerConfig(
        database: DatabaseConfig = newDatabase(),
        vararg extra: Pair<String, String>,
    ): MapApplicationConfig = MapApplicationConfig(
        "firebook.environment" to "dev",
        "firebook.database.url" to database.url,
        "firebook.database.user" to database.user,
        "firebook.database.password" to database.password,
        "firebook.auth.jwtSecret" to "test-secret-with-at-least-32-characters",
        "firebook.storage.type" to "local",
        "firebook.storage.local.dir" to kotlin.io.path.createTempDirectory("firebook-storage").toString(),
        *extra,
    )
}
