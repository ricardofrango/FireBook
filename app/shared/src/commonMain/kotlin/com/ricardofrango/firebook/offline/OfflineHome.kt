package com.ricardofrango.firebook.offline

import kotlin.time.Instant

/** What the home screen shows from the device when the server cannot be reached: the downloaded package. */
data class OfflineHome(
    val downloadedAt: Instant,
    /** The installations of the package, by customer then name. */
    val installations: List<OfflineHomeInstallation>,
)

data class OfflineHomeInstallation(
    val id: String,
    val installationName: String,
    val customerName: String,
    /** What the device holds for this month's visit of the installation. */
    val visitState: OfflineVisitState,
)

enum class OfflineVisitState {
    /** No visit this month on the device: the action starts one. */
    NOT_STARTED,

    /** A visit is open on the device: the action continues it. */
    IN_PROGRESS,

    /** Concluded this month, and its submit is still waiting to be sent: nothing to start. */
    SUBMIT_WAITING,

    /**
     * Concluded this month, but the server refused its changes or they are in conflict: it is not sent until the user
     * resolves it on the "Sincronização" screen.
     */
    SUBMIT_REFUSED,

    /** Concluded this month and sent to the server: nothing to start. */
    SENT,
}

/** Where the offline home comes from. Null when this platform keeps no offline data, or none was downloaded. */
interface OfflineHomeSource {
    suspend fun load(): OfflineHome?
}

/** For the platforms without an offline database (iOS and the web): the home shows the error, as before. */
object NoOfflineHome : OfflineHomeSource {
    override suspend fun load(): OfflineHome? = null
}
