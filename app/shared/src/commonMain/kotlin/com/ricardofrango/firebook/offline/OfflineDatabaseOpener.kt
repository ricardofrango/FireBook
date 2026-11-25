package com.ricardofrango.firebook.offline

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The key of the offline database is gone for good: the Keystore key that wraps it no longer exists (see [isKeyLost]).
 * The only error that leads [openOfflineDatabase] to delete the database.
 */
class DatabaseKeyLostException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Whether the Keystore key that wraps the stored database key is gone for good. [wrappingKey] is the result of
 * loading it from the Keystore. Only a load that succeeds and finds nothing (the alias is absent) is a lost key.
 * A load that fails is never one, whatever the exception: on Android, passing Keystore errors (busy, restarting,
 * binder failures) arrive as `UnrecoverableKeyException`, and deleting on them would lose a good database.
 */
fun isKeyLost(wrappingKey: Result<Any?>): Boolean = wrappingKey.isSuccess && wrappingKey.getOrNull() == null

/**
 * Whether the stored database key is gone for good while there is a database it was protecting: no key is stored
 * ([keyStored] false) but the database file exists ([databaseExists]). Like a missing Keystore alias, nothing can
 * open that database again; a new key would only fail to decrypt it on every start.
 */
fun isStoredKeyMissing(keyStored: Boolean, databaseExists: Boolean): Boolean = !keyStored && databaseExists

/** Where the offline database key is kept (on Android, wrapped by the Keystore). */
interface DatabaseKeySource {
    /** Whether a key is stored (it may still fail to unwrap). */
    fun isStored(): Boolean

    /** The key, created on first use. Throws [DatabaseKeyLostException] only when [isKeyLost]; any other error as it is. */
    fun get(): ByteArray

    /** Removes the stored key, so the next [get] creates a new one. */
    fun delete()
}

/** A yes/no value that survives a restart and is not kept in the offline database. */
interface PersistentFlag {
    fun get(): Boolean
    fun set(value: Boolean)
}

/**
 * Whether the technician still has to be told that the offline database was deleted, with the changes not yet sent.
 * Recorded before the database is deleted and kept until the technician dismisses the notice, so a crash or a restart
 * in between does not lose it.
 */
class DatabaseResetNotice(private val flag: PersistentFlag) {
    private val _pending = MutableStateFlow(flag.get())
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun record() {
        flag.set(true)
        _pending.value = true
    }

    fun dismiss() {
        flag.set(false)
        _pending.value = false
    }
}

/**
 * Opens the offline database with the key from [key]. [open] creates the driver and reads from the database.
 *
 * When the key is lost ([DatabaseKeyLostException], or [isStoredKeyMissing]) the app must not stay locked out: if there was a database
 * ([databaseExists]), [notice] is recorded first; then the database ([deleteDatabase]) and the key are deleted, and a
 * new empty database is opened with a new key. The changes that were waiting in the outbox are lost; the notice is how
 * the technician learns it. Any other error, a database that does not decrypt included, is thrown as it is and deletes
 * nothing.
 */
fun openOfflineDatabase(
    key: DatabaseKeySource,
    open: (ByteArray) -> SqlDriver,
    databaseExists: () -> Boolean,
    deleteDatabase: () -> Unit,
    notice: DatabaseResetNotice,
): SqlDriver {
    try {
        if (isStoredKeyMissing(key.isStored(), databaseExists())) {
            throw DatabaseKeyLostException("No key is stored for the existing offline database")
        }
        return open(key.get())
    } catch (e: DatabaseKeyLostException) {
        // Recorded before deleting: if the app stops in between, the notice is still shown
        if (databaseExists()) notice.record()
        deleteDatabase()
        key.delete()
    }
    return open(key.get())
}

/** The offline database as the app started with it: open, or not available on this run. */
sealed interface OfflineStorage {
    class Ready(val driver: SqlDriver) : OfflineStorage

    /** The database could not be opened; it and its key are kept. The online app works; the offline parts say so. */
    class Unavailable(val error: Throwable) : OfflineStorage
}

/**
 * Runs [open] and never throws: an error leaves the offline parts unavailable for this run instead of stopping the
 * app at start (and on every start after). [onError] is told, for the logs.
 */
fun openOfflineStorage(open: () -> SqlDriver, onError: (Throwable) -> Unit): OfflineStorage =
    try {
        OfflineStorage.Ready(open())
    } catch (e: Exception) {
        onError(e)
        OfflineStorage.Unavailable(e)
    }

/**
 * Runs [block] up to [attempts] times, waiting [backoffMillis] times the attempt number between tries, for errors that
 * may pass (the Keystore restarting). A [DatabaseKeyLostException] is final and is not retried. The last error is
 * thrown.
 */
fun <T> retrying(attempts: Int, backoffMillis: Long, sleep: (Long) -> Unit, block: () -> T): T {
    var attempt = 1
    while (true) {
        try {
            return block()
        } catch (e: DatabaseKeyLostException) {
            throw e
        } catch (e: Exception) {
            if (attempt >= attempts) throw e
            sleep(backoffMillis * attempt)
            attempt++
        }
    }
}
