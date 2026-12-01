package com.ricardofrango.firebook.offline

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val DATABASE_NAME = "firebook_offline.db"

/**
 * The offline database, encrypted with SQLCipher using the Keystore-protected [DatabaseKey]. Opened here, not on
 * first use, so a problem is found at start. Only a lost key deletes the database (with [notice] telling the
 * technician, see [openOfflineDatabase]); any other error, a database that does not decrypt included, is thrown and
 * keeps the database and its key.
 */
fun createEncryptedDriver(context: Context, notice: DatabaseResetNotice): SqlDriver {
    try {
        System.loadLibrary("sqlcipher")
    } catch (e: UnsatisfiedLinkError) {
        // An Exception, so the start-up catch (openOfflineStorage) turns it into "offline unavailable"
        throw IllegalStateException("SQLCipher could not be loaded", e)
    }
    return openOfflineDatabase(
        key = DatabaseKey(context),
        open = { passphrase -> openDriver(context, passphrase) },
        databaseExists = { context.getDatabasePath(DATABASE_NAME).exists() },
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
        throw e
    }
    return driver
}
