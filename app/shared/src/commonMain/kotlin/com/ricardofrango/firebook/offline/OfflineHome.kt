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
    /** A visit of this installation is open on the device: the action continues it. */
    val visitInProgress: Boolean,
)

/** Where the offline home comes from. Null when this platform keeps no offline data, or none was downloaded. */
interface OfflineHomeSource {
    suspend fun load(): OfflineHome?
}

/** For the platforms without an offline database (iOS and the web): the home shows the error, as before. */
object NoOfflineHome : OfflineHomeSource {
    override suspend fun load(): OfflineHome? = null
}
