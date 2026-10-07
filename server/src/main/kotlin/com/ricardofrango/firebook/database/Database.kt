package com.ricardofrango.firebook.database

import com.ricardofrango.firebook.config.DatabaseConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import javax.sql.DataSource

/** Opens a connection pool to the PostgreSQL database described by [config]. */
fun createDataSource(config: DatabaseConfig): HikariDataSource =
    HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.url
            username = config.user
            password = config.password
            maximumPoolSize = config.maxPoolSize
            poolName = "firebook"
        }
    )

/**
 * Applies pending migrations from `src/main/resources/db/migration`, in version order.
 *
 * The schema is changed only through these migrations. Applied migrations must never be edited;
 * add a new versioned file instead.
 *
 * @return The number of migrations applied.
 */
fun migrate(dataSource: DataSource): Int =
    Flyway.configure()
        .dataSource(dataSource)
        .locations("classpath:db/migration")
        .load()
        .migrate()
        .migrationsExecuted

/** True when the database answers within [timeoutSeconds]. */
fun DataSource.isReachable(timeoutSeconds: Int = 2): Boolean =
    runCatching { connection.use { it.isValid(timeoutSeconds) } }.getOrDefault(false)
