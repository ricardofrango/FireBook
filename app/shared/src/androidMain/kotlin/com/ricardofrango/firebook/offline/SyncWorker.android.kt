package com.ricardofrango.firebook.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * The periodic WorkManager job of [SyncScheduler]: one [SyncEngine.syncOnce] pass. A pass that could not reach the
 * server asks WorkManager to retry with its backoff; refusals and conflicts wait for the user, so they end the run.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Set by SyncScheduler.start(), which runs when the app process starts (Application.onCreate)
        val engine = engine ?: return Result.retry()
        engine.syncOnce()
        return if (engine.state.value is SyncState.Waiting) Result.retry() else Result.success()
    }

    internal companion object {
        @Volatile
        var engine: SyncEngine? = null
    }
}
