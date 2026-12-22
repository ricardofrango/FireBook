package com.ricardofrango.firebook.database

import com.ricardofrango.firebook.config.DatabaseConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import javax.sql.DataSource

/** Opens a connection pool to the PostgreSQL database described by [config]. */
fun createDataSource(config: DatabaseConfig): HikariDataSource = HikariDataSource(hikariConfig(config))

/**
 * The pool settings for [config]. With `minIdle` 0 every idle connection closes after `idleTimeoutMs`, and keepalive
 * pings stop with them (HikariCP sends them only on idle connections): the server then sends nothing to the database
 * until the next request, which opens a connection again.
 */
fun hikariConfig(config: DatabaseConfig): HikariConfig =
    HikariConfig().apply {
        jdbcUrl = config.url
        username = config.user
        password = config.password
        maximumPoolSize = config.maxPoolSize
        minimumIdle = config.minIdle
        idleTimeout = config.idleTimeoutMs
        poolName = "firebook"
    }

/**
 * Connects Exposed to [dataSource]. Repositories run their queries through it, so values are always
 * sent as bound parameters and never written into SQL text.
 */
fun connectExposed(dataSource: DataSource): Database = Database.connect(dataSource)

/** Runs several repository calls as one unit: all of them are saved, or none. */
interface Transactor {
    fun <T> inTransaction(block: () -> T): T
}

/** The repositories' own transactions join this one, so everything run inside commits or rolls back together. */
class PostgresTransactor(private val database: Database) : Transactor {
    override fun <T> inTransaction(block: () -> T): T = transaction(database) { block() }
}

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
