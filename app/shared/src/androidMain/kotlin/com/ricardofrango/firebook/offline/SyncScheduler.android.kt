package com.ricardofrango.firebook.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Triggers [SyncEngine.syncOnce] on Android:
 * - when a network becomes available (also right after [start] when the device is already online);
 * - every 15 minutes through WorkManager ([SyncWorker], needs a connection), kept only while changes can be sent: not
 *   for changes in conflict or refused by the server, which wait on the user (HIGH-005);
 *
 * It also refreshes the offline package ([OfflinePackageRefresher]), which downloads it again when it is older than
 * [OfflineConfig.packageMaxAge]: at start, after the pending changes are sent when a network becomes available, and
 * through WorkManager every [OfflineConfig.packageMaxAge] ([PackageRefreshWorker], needs a connection).
 */
class SyncScheduler(
    context: Context,
    private val engine: SyncEngine,
    private val refresher: OfflinePackageRefresher,
) {

    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    @Synchronized
    fun start() {
        if (started) return
        started = true
        SyncWorker.engine = engine
        PackageRefreshWorker.refresher = refresher

        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        connectivity.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    // Pending changes go first, so the refresh never waits behind them
                    scope.launch {
                        engine.syncOnce()
                        refresher.refreshIfDue()
                    }
                }
            },
        )

        scope.launch { refresher.refreshIfDue() }
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PACKAGE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<PackageRefreshWorker>(OfflineConfig.packageMaxAge.inWholeMinutes, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )

        scope.launch {
            engine.sendableCount().map { it > 0 }.distinctUntilChanged().collect { pending ->
                val workManager = WorkManager.getInstance(context)
                if (pending) {
                    val request = PeriodicWorkRequestBuilder<SyncWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
                } else {
                    // Never while a pass runs: cancelling the job would cancel the worker's pass midway
                    engine.whenNotSyncing {
                        if (engine.sendableCount().first() == 0) workManager.cancelUniqueWork(WORK_NAME)
                    }
                }
            }
        }
    }

    private companion object {
        const val WORK_NAME = "offline-visits-sync"
        const val PERIOD_MINUTES = 15L
        const val PACKAGE_WORK_NAME = "offline-package-refresh"
    }
}
