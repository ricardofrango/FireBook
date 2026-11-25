package com.ricardofrango.firebook.offline

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.visits.data.VisitsRepositoryImpl
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Offline visits on Android: the encrypted database, the store, the sync engine and its scheduler, and the
 * offline-first [VisitsRepository] that replaces the online one. Passed to `initKoin` by the Android app only; iOS and
 * the web never load it. `SyncScheduler.start()` is called by the application once Koin is started.
 */
fun offlineModule(context: Context): Module {
    val appContext = context.applicationContext
    return module {
        single { DatabaseResetNotice(PreferencesFlag(appContext, RESET_NOTICE_PREFERENCES, RESET_NOTICE_KEY)) }
        single<SqlDriver> { createEncryptedDriver(appContext, get()) }
        single { SyncScheduler(appContext, get()) }
        includes(offlineCoreModule())
    }
}

/**
 * The part of [offlineModule] that needs no Android context: everything above the [SqlDriver] and the
 * [DatabaseResetNotice]. Split out so the host tests can check the graph with an in-memory driver.
 */
@OptIn(ExperimentalUuidApi::class)
internal fun offlineCoreModule(): Module = module {
    includes(prepareOfflineModule, syncOfflineModule)
    single { FireBookDatabase(get()) }
    single { OfflineVisitStore(get(), ApiJson) }
    // One engine for the scheduler, the worker and the screens: its state and its lock are shared
    single { SyncEngine(get(), get(), ApiJson) }
    // Replaces the online binding of the shared data module, which it wraps
    single<VisitsRepository> {
        val session = get<SessionStore>()
        OfflineVisitsRepository(
            store = get(),
            online = VisitsRepositoryImpl(get()),
            currentUser = { session.user.value?.let { UserRef(it.id, it.name) } },
            clock = Clock.System,
            newId = { Uuid.random().toString() },
        )
    }
}

/**
 * Starts the offline sync: resolves the [SyncScheduler] (which opens the offline database, recovering from a lost key)
 * and starts it. Called by the application right after `initKoin` with [offlineModule]; the WorkManager job relies on
 * it having run in the process.
 */
fun startOfflineSync() {
    KoinPlatformTools.defaultContext().get().get<SyncScheduler>().start()
}

private const val RESET_NOTICE_PREFERENCES = "firebook_offline_notices"
private const val RESET_NOTICE_KEY = "database_reset"

/** A [PersistentFlag] in app-private preferences, outside the offline database it reports on. */
private class PreferencesFlag(context: Context, file: String, private val key: String) : PersistentFlag {
    private val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    override fun get(): Boolean = preferences.getBoolean(key, false)

    override fun set(value: Boolean) {
        // commit(): the notice must be on disk before the database is deleted
        check(preferences.edit().putBoolean(key, value).commit()) { "Could not store the offline notice" }
    }
}
