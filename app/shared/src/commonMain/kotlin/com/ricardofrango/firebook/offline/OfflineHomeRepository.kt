package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.visits.VisitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/** Reads the offline home from the downloaded package and the visits open on the device ([OfflineVisitStore]). */
class OfflineHomeRepository(
    private val store: OfflineVisitStore,
    private val clock: Clock = Clock.System,
) : OfflineHomeSource {

    override suspend fun load(): OfflineHome? = withContext(Dispatchers.Default) {
        val info = store.packageInfo() ?: return@withContext null
        // The visit date is a yyyy-MM-dd string; the month is taken in UTC
        val thisMonth = clock.now().toString().take(7)
        val installations = info.installationIds.mapNotNull { id ->
            val installation = store.packageInstallation(id)?.preparation?.installation ?: return@mapNotNull null
            OfflineHomeInstallation(
                id = id,
                installationName = installation.name,
                customerName = installation.customerName,
                visitState = visitState(id, thisMonth),
            )
        }.sortedWith(compareBy({ it.customerName }, { it.installationName }))
        OfflineHome(info.downloadedAt, installations)
    }

    private fun visitState(installationId: String, thisMonth: String): OfflineVisitState {
        val visits = store.visitsForInstallation(installationId)
        val concluded = visits.firstOrNull { it.status != VisitStatus.IN_PROGRESS && it.visitDate.startsWith(thisMonth) }
        if (visits.any { it.status == VisitStatus.IN_PROGRESS }) return OfflineVisitState.IN_PROGRESS
        if (concluded == null) return OfflineVisitState.NOT_STARTED
        // Queued changes for the visit: its submit has not reached the server yet
        val queued = store.pendingFor(concluded.id)
        return when {
            queued.isEmpty() -> OfflineVisitState.SENT
            // Refused or in conflict: it waits on the user, not on the connection
            queued.any { it.refused || it.conflict } -> OfflineVisitState.SUBMIT_REFUSED
            else -> OfflineVisitState.SUBMIT_WAITING
        }
    }
}
