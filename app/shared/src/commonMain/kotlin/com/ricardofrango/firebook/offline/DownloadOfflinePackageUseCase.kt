package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.isSuccess

/** How a download of the offline package ended. */
sealed interface DownloadResult {
    /** The package was stored, with [installations] installations. */
    data class Done(val installations: Int) : DownloadResult

    /** The server could not be reached; the package on the device is unchanged. */
    data object NoConnection : DownloadResult

    /** The server refused or sent something unreadable; the package on the device is unchanged. */
    data object Failed : DownloadResult
}

/** Downloads `GET /technician/offline-package` and replaces the package on the device in one transaction. */
class DownloadOfflinePackageUseCase(
    private val client: HttpClient,
    private val store: OfflineVisitStore,
) {
    suspend operator fun invoke(): DownloadResult {
        val response = sendOrNull { client.get("technician/offline-package") } ?: return DownloadResult.NoConnection
        if (!response.status.isSuccess()) return DownloadResult.Failed
        val pkg = response.bodyOrNull<OfflinePackageResponse>() ?: return DownloadResult.Failed
        return try {
            store.replacePackage(pkg)
            DownloadResult.Done(pkg.installations.size)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            // The transaction rolled back, so the old package is still there
            DownloadResult.Failed
        }
    }
}
