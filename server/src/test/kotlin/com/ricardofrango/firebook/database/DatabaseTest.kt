package com.ricardofrango.firebook.database

import kotlin.test.*

class DatabaseTest {

    @Test
    fun migrate_appliesAllMigrationsToEmptyDatabase() {
        createDataSource(TestDatabase.newDatabase()).use { dataSource ->
            val applied = migrate(dataSource)

            assertTrue(applied > 0)
            assertEquals(applied, successfulMigrationCount(dataSource))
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

    private fun successfulMigrationCount(dataSource: javax.sql.DataSource): Int =
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT count(*) FROM flyway_schema_history WHERE success").use {
                    it.next()
                    it.getInt(1)
                }
            }
        }
}
