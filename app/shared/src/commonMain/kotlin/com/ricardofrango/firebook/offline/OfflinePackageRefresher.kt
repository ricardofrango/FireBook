package com.ricardofrango.firebook.offline

import kotlin.time.Clock
import kotlin.time.Duration

/**
 * Downloads the offline package again when it is due (see [isPackageDue]). Runs inside [SyncEngine.whenNotSyncing],
 * so a download never overlaps a sync pass. A failed download keeps the package on the device.
 */
class OfflinePackageRefresher(
    private val store: OfflineVisitStore,
    private val download: DownloadOfflinePackageUseCase,
    private val engine: SyncEngine,
    private val clock: Clock,
    private val maxAge: Duration,
) {
    /**
     * Null when nothing was due (including a technician who never prepared), otherwise the download's result. After a
     * download, the server was just reached: the refused changes are tried again ([SyncEngine.retryRefused]), after the
     * engine's lock is released.
     */
    suspend fun refreshIfDue(): DownloadResult? {
        val result = engine.whenNotSyncing {
            val downloadedAt = store.packageInfo()?.downloadedAt
            if (isPackageDue(downloadedAt, clock.now(), maxAge, hasSigners = store.signers() != null)) download() else null
        }
        if (result is DownloadResult.Done) engine.retryRefused()
        return result
    }
}
