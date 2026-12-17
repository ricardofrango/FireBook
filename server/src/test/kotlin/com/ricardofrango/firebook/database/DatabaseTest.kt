package com.ricardofrango.firebook.database

import com.ricardofrango.firebook.config.DatabaseConfig
import org.flywaydb.core.Flyway
import kotlin.test.*

class DatabaseTest {

    private val settings = DatabaseConfig(
        url = "jdbc:postgresql://db.example.com:5432/firebook_stg",
        user = "firebook",
        password = "secret",
        maxPoolSize = 3,
        minIdle = 0,
        idleTimeoutMs = 10_000,
    )

    @Test
    fun hikariConfig_takesThePoolSettings() {
        val hikari = hikariConfig(settings)

        assertEquals(3, hikari.maximumPoolSize)
        assertEquals(0, hikari.minimumIdle)
        assertEquals(10_000L, hikari.idleTimeout)
        assertEquals("firebook", hikari.poolName)
    }

    @Test
    fun hikariConfig_byDefault_keepsThePoolFull() {
        val hikari = hikariConfig(settings.copy(minIdle = 3, idleTimeoutMs = 600_000))

        assertEquals(hikari.maximumPoolSize, hikari.minimumIdle)
        assertEquals(600_000L, hikari.idleTimeout)
    }

    @Test
    fun migrate_appliesAllMigrationsToEmptyDatabase() {
        createDataSource(TestDatabase.newDatabase()).use { dataSource ->
            val applied = migrate(dataSource)

            assertTrue(applied > 0)
            assertEquals(applied, appliedMigrationCount(dataSource))
        }
    }

    @Test
    fun migrate_appliesNothingWhenUpToDate() {
        createDataSource(TestDatabase.newDatabase()).use { dataSource ->
            migrate(dataSource)

            assertEquals(0, migrate(dataSource))
        }
    }

    @Test
    fun isReachable_trueForRunningDatabase() {
        createDataSource(TestDatabase.newDatabase()).use { dataSource ->
            assertTrue(dataSource.isReachable())
        }
    }

    @Test
    fun isReachable_falseForClosedPool() {
        val dataSource = createDataSource(TestDatabase.newDatabase())
        dataSource.close()

        assertFalse(dataSource.isReachable())
    }

    private fun appliedMigrationCount(dataSource: javax.sql.DataSource): Int =
        Flyway.configure().dataSource(dataSource).load().info().applied().count { it.state.isApplied }
}
