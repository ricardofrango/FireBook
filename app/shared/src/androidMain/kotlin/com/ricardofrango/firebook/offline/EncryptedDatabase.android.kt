package com.ricardofrango.firebook.offline

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val DATABASE_NAME = "firebook_offline.db"

/** The offline database, encrypted with SQLCipher using the Keystore-protected [DatabaseKey]. */
fun createEncryptedDriver(context: Context): SqlDriver {
    System.loadLibrary("sqlcipher")
    val factory: SupportSQLiteOpenHelper.Factory = SupportOpenHelperFactory(DatabaseKey(context).get())
    return AndroidSqliteDriver(
        schema = FireBookDatabase.Schema,
        context = context,
        name = DATABASE_NAME,
        factory = factory,
    )
}
