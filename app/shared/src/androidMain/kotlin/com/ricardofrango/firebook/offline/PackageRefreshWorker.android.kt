package com.ricardofrango.firebook.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * The periodic WorkManager job of [SyncScheduler] that refreshes the offline package: one [OfflinePackageRefresher]
 * check, which downloads the package only when it is due. A download that could not reach the server asks WorkManager
 * to retry with its backoff; any other result (including a refused download, which keeps the old package) ends the run
 * and waits for the next period.
 */
class PackageRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Set by SyncScheduler.start(), which runs when the app process starts (Application.onCreate)
        val refresher = refresher ?: return Result.retry()
        return if (refresher.refreshIfDue() == DownloadResult.NoConnection) Result.retry() else Result.success()
    }

    internal companion object {
        @Volatile
        var refresher: OfflinePackageRefresher? = null
    }
}
