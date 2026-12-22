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

    @Test
    fun migration13_keepsEveryUsersProfile() {
        createDataSource(TestDatabase.newDatabase()).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target("12").load().migrate()
            val profiles = listOf("administrator", "coordinator_technician", "technician_in_charge", "maintenance_technician", "administrative")
            dataSource.connection.use { connection ->
                profiles.forEachIndexed { index, role ->
                    connection.prepareStatement(
                        "INSERT INTO users (id, email, name, password_hash, role, active, must_change_password, created_at, updated_at) " +
                            "VALUES (gen_random_uuid(), ?, ?, 'hash', ?, true, false, now(), now())",
                    ).use {
                        it.setString(1, "u$index@alarmes24.pt")
                        it.setString(2, "User $index")
                        it.setString(3, role)
                        it.executeUpdate()
                    }
                }
            }

            migrate(dataSource)

            val migrated = dataSource.connection.use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT u.email, r.role FROM users u JOIN user_roles r ON r.user_id = u.id ORDER BY u.email").use {
                        buildList { while (it.next()) add(it.getString(1) to it.getString(2)) }
                    }
                }
            }
            assertEquals(profiles.mapIndexed { index, role -> "u$index@alarmes24.pt" to role }, migrated)
        }
    }

    private fun appliedMigrationCount(dataSource: javax.sql.DataSource): Int =
        Flyway.configure().dataSource(dataSource).load().info().applied().count { it.state.isApplied }
}
