package com.ricardofrango.firebook.offline

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import java.io.File
import java.nio.file.Files
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Schema 1 (builds up to 64144d4) to 2 (local_visit.opened_by). The database is a file at version 1 with rows, opened
 * again with the current schema, which runs the migration as the Android driver does on upgrade. SQLCipher is not
 * available on the host, so the file is plain SQLite; the key handling is unchanged by the migration.
 */
class OfflineDatabaseMigrationTest {

    private val dir: File = Files.createTempDirectory("firebook-migration").toFile()
    private val file = File(dir, "offline.db")
    private val url = "jdbc:sqlite:${file.absolutePath}"

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun schemaVersion_isFour() {
        assertEquals(4L, FireBookDatabase.Schema.version)
    }

    @Test
    fun version2Database_upgradesInPlace_andItsQueuedChangesAreNotRefused() {
        JdbcSqliteDriver(url).use { old ->
            SCHEMA_2.forEach { old.execute(null, it, 0) }
            old.execute(null, "INSERT INTO local_visit(id, installation_id, payload, opened_by) VALUES ('v1', 'i1', '{}', 'tech-a')", 0)
            old.execute(
                null,
                "INSERT INTO outbox(visit_id, kind, method, path, body, if_match, attempts, last_error, created_at) " +
                    "VALUES ('v1', 'SUBMIT', 'POST', '/visits/v1/submit', '{}', NULL, 4, 'invalid_request', '2026-12-10T10:00:00Z')",
                0,
            )
            old.execute(null, "PRAGMA user_version = 2", 0)
        }

        JdbcSqliteDriver(url, Properties(), FireBookDatabase.Schema).use { driver ->
            assertEquals(4L, driver.userVersion())
            val entry = OfflineVisitStore(FireBookDatabase(driver), ApiJson).pending().single()
            assertEquals("/visits/v1/submit", entry.change.path)
            assertEquals(4, entry.attempts)
            assertEquals("invalid_request", entry.lastError)
            // A change that failed under an earlier build is tried once more before it can be parked
            assertEquals(false, entry.refused)
            assertEquals(null, entry.refusedMessage)
        }
    }

    @Test
    fun version3Database_upgradesInPlace_andItsPackageHasNoSignersUntilTheNextDownload() {
        JdbcSqliteDriver(url).use { old ->
            SCHEMA_3.forEach { old.execute(null, it, 0) }
            old.execute(null, "INSERT INTO package_meta(id, downloaded_at, workshops, rejection_reasons) VALUES (1, '2026-12-10T08:00:00Z', '[]', '[]')", 0)
            old.execute(null, "PRAGMA user_version = 3", 0)
        }

        JdbcSqliteDriver(url, Properties(), FireBookDatabase.Schema).use { driver ->
            assertEquals(4L, driver.userVersion())
            val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson)
            assertEquals(null, store.signers())
            assertNotNull(store.packageInfo())
        }
    }

    @Test
    fun version1Database_upgradesInPlace_andKeepsItsRows() {
        JdbcSqliteDriver(url).use { old ->
            SCHEMA_1.forEach { old.execute(null, it, 0) }
            old.execute(null, "INSERT INTO local_visit(id, installation_id, payload) VALUES ('v1', 'i1', '{\"a\":1}')", 0)
            old.execute(
                null,
                "INSERT INTO outbox(visit_id, kind, method, path, body, if_match, created_at) " +
                    "VALUES ('v1', 'SAVE_RECORD', 'PUT', '/visits/v1/records/e1', '{}', 3, '2026-11-20T10:00:00Z')",
                0,
            )
            old.execute(null, "PRAGMA user_version = 1", 0)
        }

        JdbcSqliteDriver(url, Properties(), FireBookDatabase.Schema).use { driver ->
            assertEquals(4L, driver.userVersion())
            val queries = FireBookDatabase(driver).offlineQueries

            val visit = queries.selectVisit("v1").executeAsOne()
            assertEquals("i1", visit.installation_id)
            assertEquals("{\"a\":1}", visit.payload)
            // No owner was recorded before: '' is no user, so nothing is sent under a guessed technician
            assertEquals("", visit.opened_by)

            val outbox = queries.pendingOutbox().executeAsList().single()
            assertEquals("v1", outbox.visit_id)
            assertEquals("/visits/v1/records/e1", outbox.path)
            assertEquals(3L, outbox.if_match)
            assertEquals(0L, outbox.attempts)

            val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson)
            assertEquals("", store.visitOwner("v1"))
            assertEquals(1, store.pending().size)

            // New rows written after the upgrade carry their owner
            queries.upsertVisit("v2", "i2", "{}", "tech-a")
            assertEquals("tech-a", queries.selectVisit("v2").executeAsOne().opened_by)
        }
    }

    @Test
    fun freshDatabase_opensAtTheCurrentVersion() {
        JdbcSqliteDriver(url, Properties(), FireBookDatabase.Schema).use { driver ->
            assertEquals(FireBookDatabase.Schema.version, driver.userVersion())
            val queries = FireBookDatabase(driver).offlineQueries
            queries.upsertVisit("v1", "i1", "{}", "tech-a")
            assertEquals("tech-a", queries.selectVisit("v1").executeAsOne().opened_by)
        }
    }

    private fun SqlDriver.userVersion(): Long =
        executeQuery(null, "PRAGMA user_version", { cursor -> cursor.next(); QueryResult.Value(cursor.getLong(0)!!) }, 0).value

    private companion object {
        /** The schema as of 64144d4 (version 1). */
        val SCHEMA_1 = listOf(
            """
            CREATE TABLE package_meta (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                downloaded_at TEXT NOT NULL,
                workshops TEXT NOT NULL,
                rejection_reasons TEXT NOT NULL
            )
            """,
            "CREATE TABLE package_installation (installation_id TEXT PRIMARY KEY, payload TEXT NOT NULL)",
            "CREATE TABLE local_visit (id TEXT PRIMARY KEY, installation_id TEXT NOT NULL, payload TEXT NOT NULL)",
            "CREATE INDEX local_visit_installation ON local_visit(installation_id)",
            """
            CREATE TABLE outbox (
                seq INTEGER PRIMARY KEY AUTOINCREMENT,
                visit_id TEXT NOT NULL,
                kind TEXT NOT NULL,
                method TEXT NOT NULL,
                path TEXT NOT NULL,
                body TEXT,
                if_match INTEGER,
                attempts INTEGER NOT NULL DEFAULT 0,
                last_error TEXT,
                conflict INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL
            )
            """,
            "CREATE INDEX outbox_visit ON outbox(visit_id)",
            """
            CREATE TABLE sync_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                at TEXT NOT NULL,
                visit_id TEXT NOT NULL,
                kind TEXT NOT NULL,
                outcome TEXT NOT NULL,
                message TEXT
            )
            """,
        )

        /** Version 2: version 1 with local_visit.opened_by (1.sqm). */
        val SCHEMA_2 = SCHEMA_1 + "ALTER TABLE local_visit ADD COLUMN opened_by TEXT NOT NULL DEFAULT ''"

        /** Version 3: version 2 with outbox.refused and refused_message (2.sqm). */
        val SCHEMA_3 = SCHEMA_2 + "ALTER TABLE outbox ADD COLUMN refused INTEGER NOT NULL DEFAULT 0" + "ALTER TABLE outbox ADD COLUMN refused_message TEXT"
    }
}
