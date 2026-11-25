package com.ricardofrango.firebook.offline

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The offline database cannot be opened with its key: the key is gone or can no longer be unwrapped, or the database
 * does not decrypt with it. Thrown only for those definite cases, never for a passing error, because it leads to
 * [openOfflineDatabase] deleting the database.
 */
class DatabaseKeyLostException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Where the offline database key is kept (on Android, wrapped by the Keystore). */
interface DatabaseKeySource {
    /** The key, created on first use. Throws [DatabaseKeyLostException] when a stored key cannot be read back. */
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
 * Opens the offline database with the key from [key]. [open] creates the driver and reads from the database, so a
 * key that does not decrypt it fails here with [DatabaseKeyLostException].
 *
 * When the key is lost the app must not stay locked out: [notice] is recorded first, then the database
 * ([deleteDatabase]) and the key are deleted, and a new empty database is opened with a new key. The changes that were
 * waiting in the outbox are lost; the notice is how the technician learns it. Any other error is thrown as it is and
 * deletes nothing.
 */
fun openOfflineDatabase(
    key: DatabaseKeySource,
    open: (ByteArray) -> SqlDriver,
    deleteDatabase: () -> Unit,
    notice: DatabaseResetNotice,
): SqlDriver {
    try {
        return open(key.get())
    } catch (e: DatabaseKeyLostException) {
        // Recorded before deleting: if the app stops in between, the notice is still shown
        notice.record()
        deleteDatabase()
        key.delete()
    }
    return open(key.get())
}
