package com.ricardofrango.firebook.offline

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The open path of the offline database when its key is lost (R29): the database and key are deleted, a new database
 * opens, and the technician is told once. The Keystore and SQLCipher are replaced by fakes: [FakeKey] stands for the
 * wrapped key, and [FakeDatabaseFile] for the encrypted file, which opens only with the key it was created with.
 */
class OfflineDatabaseOpenerTest {

    private class MemoryFlag(var value: Boolean = false) : PersistentFlag {
        override fun get() = value
        override fun set(value: Boolean) {
            this.value = value
        }
    }

    private class FakeKey : DatabaseKeySource {
        var stored: ByteArray? = null
        var lost = false
        var created = 0
        var deleted = 0

        override fun get(): ByteArray {
            if (lost) throw DatabaseKeyLostException("The Keystore key is gone")
            return stored ?: byteArrayOf((++created).toByte()).also { stored = it }
        }

        override fun delete() {
            deleted++
            stored = null
            lost = false
        }
    }

    /** The encrypted file: created with the first key it is opened with, and readable only with that key. */
    private class FakeDatabaseFile {
        var createdWith: ByteArray? = null
        var deleted = 0
        var failure: Exception? = null

        fun open(key: ByteArray): SqlDriver {
            failure?.let { throw it }
            val existing = createdWith
            if (existing != null && !existing.contentEquals(key)) {
                throw DatabaseKeyLostException("The offline database does not decrypt with its key")
            }
            createdWith = key
            return JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
        }

        fun delete() {
            deleted++
            createdWith = null
        }
    }

    private val key = FakeKey()
    private val file = FakeDatabaseFile()
    private val flag = MemoryFlag()
    private val notice = DatabaseResetNotice(flag)

    private fun open(): SqlDriver = openOfflineDatabase(key, file::open, file::delete, notice)

    @Test
    fun open_withItsKey_deletesNothingAndTellsNothing() {
        open()
        open()

        assertEquals(0, file.deleted)
        assertEquals(0, key.deleted)
        assertEquals(1, key.created)
        assertFalse(notice.pending.value)
    }

    @Test
    fun keyThatCannotBeRead_deletesDatabaseAndKey_opensANewOne_andTells() {
        open()
        key.lost = true

        val driver = open()

        assertEquals(1, file.deleted)
        assertEquals(1, key.deleted)
        assertContentEquals(key.stored, file.createdWith, "the new database uses the new key")
        assertTrue(notice.pending.value)
        assertTrue(flag.value, "kept for the next start")
        // The new database works
        FireBookDatabase(driver).offlineQueries.pendingOutbox().executeAsList()
    }

    @Test
    fun databaseThatDoesNotDecrypt_deletesDatabaseAndKey_opensANewOne_andTells() {
        open()
        // A key that unwraps but is not the one the file was created with (e.g. the key alone was reset)
        key.stored = byteArrayOf(99)

        open()

        assertEquals(1, file.deleted)
        assertEquals(1, key.deleted)
        assertContentEquals(key.stored, file.createdWith)
        assertTrue(notice.pending.value)
    }

    @Test
    fun otherFailures_deleteNothing_andAreThrown() {
        open()
        file.failure = IllegalStateException("disk full")

        assertFailsWith<IllegalStateException> { open() }

        assertEquals(0, file.deleted)
        assertEquals(0, key.deleted)
        assertFalse(notice.pending.value)
    }

    @Test
    fun notice_isRecordedBeforeTheDatabaseIsDeleted() {
        open()
        key.lost = true
        var pendingWhenDeleting: Boolean? = null

        openOfflineDatabase(key, file::open, { pendingWhenDeleting = flag.value; file.delete() }, notice)

        assertEquals(true, pendingWhenDeleting)
    }

    @Test
    fun notice_staysUntilDismissed_acrossRestarts() {
        open()
        key.lost = true
        open()

        // The next start reads the stored flag
        val afterRestart = DatabaseResetNotice(flag)
        assertTrue(afterRestart.pending.value)

        afterRestart.dismiss()

        assertFalse(afterRestart.pending.value)
        assertFalse(DatabaseResetNotice(flag).pending.value, "shown once: gone after it was dismissed")
    }
}
