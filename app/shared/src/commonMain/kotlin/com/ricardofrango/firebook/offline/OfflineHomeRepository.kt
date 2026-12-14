package com.ricardofrango.firebook.offline

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the offline home from the downloaded package and the visits open on the device ([OfflineVisitStore]). */
class OfflineHomeRepository(private val store: OfflineVisitStore) : OfflineHomeSource {

    override suspend fun load(): OfflineHome? = withContext(Dispatchers.Default) {
        val info = store.packageInfo() ?: return@withContext null
        val installations = info.installationIds.mapNotNull { id ->
            val installation = store.packageInstallation(id)?.preparation?.installation ?: return@mapNotNull null
            OfflineHomeInstallation(
                id = id,
                installationName = installation.name,
                customerName = installation.customerName,
                visitInProgress = store.visitInProgress(id) != null,
            )
        }.sortedWith(compareBy({ it.customerName }, { it.installationName }))
        OfflineHome(info.downloadedAt, installations)
    }
}
