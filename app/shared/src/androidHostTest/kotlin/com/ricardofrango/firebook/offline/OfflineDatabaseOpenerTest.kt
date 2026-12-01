package com.ricardofrango.firebook.offline

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import java.io.IOException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Opening the offline database (R29, Task 10 fix C1/I1): only a Keystore that no longer has the wrapping key deletes
 * the database, and the technician is told once; every other failure keeps the database and its key, and leaves the
 * offline parts unavailable instead of stopping the app. The Keystore and SQLCipher are replaced by fakes: [FakeKey]
 * stands for the wrapped key, and [FakeDatabaseFile] for the encrypted file, which opens only with the key it was
 * created with.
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
        var aliasGone = false
        var failure: Exception? = null
        var created = 0
        var deleted = 0

        override fun isStored() = stored != null

        override fun get(): ByteArray {
            failure?.let { throw it }
            if (aliasGone) throw DatabaseKeyLostException("The Keystore key is gone")
            return stored ?: byteArrayOf((++created).toByte()).also { stored = it }
        }

        override fun delete() {
            deleted++
            stored = null
            aliasGone = false
        }
    }

    /** The encrypted file: created with the first key it is opened with, and readable only with that key. */
    private class FakeDatabaseFile {
        var createdWith: ByteArray? = null
        var deleted = 0

        fun exists() = createdWith != null

        fun open(key: ByteArray): SqlDriver {
            val existing = createdWith
            if (existing != null && !existing.contentEquals(key)) {
                // What SQLCipher reports for a wrong key: an ordinary open error, not a lost key
                throw IllegalStateException("file is not a database")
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

    private fun open(): SqlDriver = openOfflineDatabase(key, file::open, file::exists, file::delete, notice)

    // isKeyLost

    @Test
    fun isKeyLost_whenTheAliasIsAbsent() {
        assertTrue(isKeyLost(Result.success(null)))
    }

    @Test
    fun isKeyLost_notWhenTheKeyIsThere() {
        assertFalse(isKeyLost(Result.success(SecretKeySpec(ByteArray(32), "AES"))))
    }

    @Test
    fun isKeyLost_notForAnUnrecoverableKeyWrappingAKeystoreError() {
        // How Android 12+ reports a busy or restarting Keystore
        val transient = UnrecoverableKeyException("Failed to load information about key").apply { initCause(KeyStoreException("SYSTEM_ERROR")) }
        assertFalse(isKeyLost(Result.failure(transient)))
    }

    @Test
    fun isKeyLost_notForAnyOtherError() {
        listOf(UnrecoverableKeyException("x"), KeyStoreException("x"), ProviderException("x"), AEADBadTagException("x"), IOException("x"), IllegalStateException("x"))
            .forEach { assertFalse(isKeyLost(Result.failure(it)), it.toString()) }
    }

    @Test
    fun isStoredKeyMissing_onlyWhenNoKeyIsStoredForAnExistingDatabase() {
        assertTrue(isStoredKeyMissing(keyStored = false, databaseExists = true))
        assertFalse(isStoredKeyMissing(keyStored = true, databaseExists = true))
        assertFalse(isStoredKeyMissing(keyStored = false, databaseExists = false), "first start")
        assertFalse(isStoredKeyMissing(keyStored = true, databaseExists = false))
    }

    // openOfflineDatabase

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
    fun aliasGone_deletesDatabaseAndKey_opensANewOne_andTells() {
        open()
        key.aliasGone = true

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
    fun aliasGone_withNoDatabase_resetsTheKey_withNoNotice() {
        key.aliasGone = true

        open()

        assertEquals(1, key.deleted)
        assertFalse(notice.pending.value, "nothing was lost")
    }

    @Test
    fun storedKeyMissing_withADatabase_deletesDatabaseAndLeftoverKey_opensANewOne_andTells() {
        open()
        // The preferences entry is gone; the file (and perhaps the Keystore alias) are left
        key.stored = null

        open()

        assertEquals(1, file.deleted)
        assertEquals(1, key.deleted, "the leftover key entry is removed too")
        assertContentEquals(key.stored, file.createdWith, "the new database uses the new key")
        assertTrue(notice.pending.value)
        // The next start opens normally, with no second notice
        notice.dismiss()
        open()
        assertEquals(1, file.deleted)
        assertFalse(notice.pending.value)
    }

    @Test
    fun databaseThatDoesNotDecrypt_withAPresentKey_deletesNothing_andIsThrown() {
        open()
        // A key that unwraps but is not the one the file was created with
        key.stored = byteArrayOf(99)

        assertFailsWith<IllegalStateException> { open() }

        assertEquals(0, file.deleted)
        assertEquals(0, key.deleted)
        assertFalse(notice.pending.value)
    }

    @Test
    fun keystoreErrors_deleteNothing_andAreThrown() {
        open()
        key.failure = UnrecoverableKeyException("Failed to load information about key").apply { initCause(KeyStoreException("BACKEND_BUSY")) }

        assertFailsWith<UnrecoverableKeyException> { open() }

        assertEquals(0, file.deleted)
        assertEquals(0, key.deleted)
        assertFalse(notice.pending.value)
    }

    @Test
    fun notice_isRecordedBeforeTheDatabaseIsDeleted() {
        open()
        key.aliasGone = true
        var pendingWhenDeleting: Boolean? = null

        openOfflineDatabase(key, file::open, file::exists, { pendingWhenDeleting = flag.value; file.delete() }, notice)

        assertEquals(true, pendingWhenDeleting)
    }

    // The notice

    @Test
    fun notice_appearsAfterALostKey_andItsButtonClearsIt() {
        open()
        key.aliasGone = true
        open()
        assertTrue(notice.pending.value, "the root slot shows the dialog while pending")

        // What the dialog's "Compreendi" calls (OfflineNoticeSlot passes notice::dismiss)
        notice.dismiss()

        assertFalse(notice.pending.value)
        assertFalse(flag.value)
    }

    @Test
    fun notice_staysUntilDismissed_acrossRestarts() {
        open()
        key.aliasGone = true
        open()

        // The next start reads the stored flag
        val afterRestart = DatabaseResetNotice(flag)
        assertTrue(afterRestart.pending.value)

        afterRestart.dismiss()

        assertFalse(afterRestart.pending.value)
        assertFalse(DatabaseResetNotice(flag).pending.value, "shown once: gone after it was dismissed")
    }

    // openOfflineStorage (start-up never stops on an open error)

    @Test
    fun storage_isReady_whenTheDatabaseOpens() {
        val storage = openOfflineStorage(open = { open() }, onError = { throw AssertionError("no error expected") })

        assertIs<OfflineStorage.Ready>(storage)
    }

    @Test
    fun storage_isUnavailable_onAnOpenError_andKeepsTheDatabase() {
        open()
        key.failure = ProviderException("Keystore unavailable")
        val logged = mutableListOf<Throwable>()

        val storage = openOfflineStorage(open = { open() }, onError = { logged += it })

        assertIs<OfflineStorage.Unavailable>(storage)
        val failure: Throwable = key.failure!!
        assertSame(failure, storage.error)
        assertEquals(listOf(failure), logged)
        assertEquals(0, file.deleted)
        assertEquals(0, key.deleted)
    }

    // retrying (the Keystore read)

    @Test
    fun retrying_succeedsAfterAPassingError() {
        var calls = 0
        val waits = mutableListOf<Long>()

        val result = retrying(3, 100, { waits += it }) { if (++calls < 3) throw KeyStoreException("busy") else "key" }

        assertEquals("key", result)
        assertEquals(listOf(100L, 200L), waits)
    }

    @Test
    fun retrying_throwsTheLastError_afterTheAttempts() {
        var calls = 0

        assertFailsWith<KeyStoreException> { retrying<Unit>(3, 100, {}) { calls++; throw KeyStoreException("busy") } }

        assertEquals(3, calls)
    }

    @Test
    fun retrying_doesNotRetryALostKey() {
        var calls = 0

        assertFailsWith<DatabaseKeyLostException> { retrying<Unit>(3, 100, {}) { calls++; throw DatabaseKeyLostException("gone") } }

        assertEquals(1, calls)
    }
}
