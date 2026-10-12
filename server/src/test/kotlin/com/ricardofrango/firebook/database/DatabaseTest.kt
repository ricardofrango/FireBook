package com.ricardofrango.firebook.database

import org.flywaydb.core.Flyway
import kotlin.test.*

class DatabaseTest {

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
