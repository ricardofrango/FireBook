package com.ricardofrango.firebook.offline

import android.content.Context
import android.util.Log
import app.cash.sqldelight.db.SqlDriver
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.visits.data.VisitsRepositoryImpl
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Offline visits on Android: the encrypted database, the store, the sync engine and its scheduler, and the
 * offline-first [VisitsRepository] that replaces the online one. Passed to `initKoin` by the Android app only; iOS and
 * the web never load it. [startOfflineSync] is called by the application once Koin is started.
 *
 * If the database cannot be opened, [OfflineStorage] is [OfflineStorage.Unavailable] for this run: the app starts, the
 * visits go online as on iOS, the offline parts show a message, and the database and its key are kept.
 */
fun offlineModule(context: Context): Module {
    val appContext = context.applicationContext
    return module {
        single { DatabaseResetNotice(PreferencesFlag(appContext, RESET_NOTICE_PREFERENCES, RESET_NOTICE_KEY)) }
        single<OfflineStorage> {
            val notice = get<DatabaseResetNotice>()
            openOfflineStorage(
                open = { createEncryptedDriver(appContext, notice) },
                onError = { Log.e(LOG_TAG, "The offline database cannot be opened; offline visits are off for this run", it) },
            )
        }
        single { SyncScheduler(appContext, get<SyncEngine>(), get<OfflinePackageRefresher>()) }
        includes(offlineCoreModule())
    }
}

/**
 * The part of [offlineModule] that needs no Android context: everything above [OfflineStorage] and the
 * [DatabaseResetNotice]. Split out so the host tests can check the graph with an in-memory driver.
 * The database bindings resolve only when the storage is [OfflineStorage.Ready]; callers check it first.
 */
@OptIn(ExperimentalUuidApi::class)
internal fun offlineCoreModule(): Module = module {
    includes(prepareOfflineModule, syncOfflineModule)
    single<SqlDriver> {
        when (val storage = get<OfflineStorage>()) {
            is OfflineStorage.Ready -> storage.driver
            is OfflineStorage.Unavailable -> throw IllegalStateException("The offline database is not available", storage.error)
        }
    }
    single { FireBookDatabase(get()) }
    single { OfflineVisitStore(get(), ApiJson) }
    // One engine for the scheduler, the worker and the screens: its state and its lock are shared
    single {
        val session = get<SessionStore>()
        val auth = get<AuthRepository>()
        // The signed-in user, loaded from the server when the app has not loaded it yet (a background pass). A pass
        // with nothing to send uses only the user the app holds, so it makes no request
        SyncEngine(get(), get(), ApiJson, knownUserId = { session.user.value?.id }) {
            session.user.value?.id ?: (auth.currentUser() as? CurrentUserResult.Success)?.user?.id
        }
    }
    single {
        OfflinePackageRefresher(
            store = get<OfflineVisitStore>(),
            download = get<DownloadOfflinePackageUseCase>(),
            engine = get<SyncEngine>(),
            clock = Clock.System,
            maxAge = OfflineConfig.packageMaxAge,
        )
    }
    // Logout is refused while changes wait to be sent; with no offline database there are none
    // The offline home (the package's installations) when this run has its database; the home screen falls back otherwise
    single<OfflineHomeSource> {
        if (get<OfflineStorage>() !is OfflineStorage.Ready) return@single NoOfflineHome
        OfflineHomeRepository(get())
    }
    single<PendingOfflineChanges> {
        if (get<OfflineStorage>() !is OfflineStorage.Ready) return@single PendingOfflineChanges.None
        val engine = get<SyncEngine>()
        val session = get<SessionStore>()
        object : PendingOfflineChanges {
            // Read again whenever the outbox or the signed-in user changes
            override val changes: Flow<PendingChanges> =
                combine(engine.pendingCount(), session.user) { _, user -> engine.pendingChanges(user?.id) }
            override val online: Flow<Boolean> = engine.state.map { it !is SyncState.Waiting }
            // The user asked to send before logging out: refused changes are tried again too
            override suspend fun sendNow() = engine.syncOnce(retryRefused = true)
        }
    }
    // Replaces the online binding of the shared data module. With no offline database, the online one as on iOS
    single<VisitsRepository> {
        val online = VisitsRepositoryImpl(get())
        if (get<OfflineStorage>() !is OfflineStorage.Ready) return@single online
        val session = get<SessionStore>()
        OfflineVisitsRepository(
            store = get(),
            online = online,
            currentUser = { session.user.value?.let { UserRef(it.id, it.name) } },
            clock = Clock.System,
            newId = { Uuid.random().toString() },
        )
    }
}

/** True when this run has its offline database: the offline screens and the sync may be used. */
fun offlineAvailable(): Boolean =
    KoinPlatformTools.defaultContext().getOrNull()?.getOrNull<OfflineStorage>() is OfflineStorage.Ready

/**
 * Opens the offline database (recovering from a lost key) and, if it opened, starts the [SyncScheduler]. Never throws:
 * a failure leaves the offline parts unavailable and the rest of the app working. Called by the application right
 * after `initKoin` with [offlineModule]; the WorkManager job relies on it having run (with no engine it retries).
 */
fun startOfflineSync() {
    try {
        val koin = KoinPlatformTools.defaultContext().get()
        if (koin.get<OfflineStorage>() is OfflineStorage.Ready) koin.get<SyncScheduler>().start()
    } catch (e: Exception) {
        Log.e(LOG_TAG, "Could not start the offline sync", e)
    }
}

private const val LOG_TAG = "FireBookOffline"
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
