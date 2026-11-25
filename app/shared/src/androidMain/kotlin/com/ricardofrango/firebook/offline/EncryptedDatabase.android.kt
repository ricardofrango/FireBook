package com.ricardofrango.firebook.offline

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val DATABASE_NAME = "firebook_offline.db"

/**
 * The offline database, encrypted with SQLCipher using the Keystore-protected [DatabaseKey]. Opened here, not on
 * first use, so a lost key is found now: the database and key are then deleted and a new database is created, and
 * [notice] tells the technician that unsent changes were lost (see [openOfflineDatabase]).
 */
fun createEncryptedDriver(context: Context, notice: DatabaseResetNotice): SqlDriver {
    System.loadLibrary("sqlcipher")
    return openOfflineDatabase(
        key = DatabaseKey(context),
        open = { passphrase -> openDriver(context, passphrase) },
        deleteDatabase = { context.deleteDatabase(DATABASE_NAME) },
        notice = notice,
    )
}

private fun openDriver(context: Context, passphrase: ByteArray): SqlDriver {
    val factory: SupportSQLiteOpenHelper.Factory = SupportOpenHelperFactory(passphrase)
    val driver = AndroidSqliteDriver(schema = FireBookDatabase.Schema, context = context, name = DATABASE_NAME, factory = factory)
    try {
        // The first read opens the file; SQLCipher checks the key then
        driver.executeQuery(null, "SELECT count(*) FROM sqlite_master", { QueryResult.Unit }, 0)
    } catch (e: Exception) {
        driver.close()
        if (generateSequence<Throwable>(e) { it.cause }.any { it is SQLiteNotADatabaseException }) {
            throw DatabaseKeyLostException("The offline database does not decrypt with its key", e)
        }
        throw e
    }
    return driver
}
