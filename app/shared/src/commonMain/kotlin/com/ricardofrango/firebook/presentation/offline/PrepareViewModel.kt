package com.ricardofrango.firebook.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.offline.DownloadOfflinePackageUseCase
import com.ricardofrango.firebook.offline.DownloadResult
import com.ricardofrango.firebook.offline.OfflineVisitStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

enum class PrepareError { NO_CONNECTION, FAILED }

/** The "Preparar para sair" card: when the package was downloaded, how many installations it holds, and the last failure. */
data class PrepareUiState(
    val lastDownloadedAt: Instant? = null,
    val installations: Int = 0,
    /** Downloaded more than 7 days ago. */
    val stale: Boolean = false,
    val working: Boolean = false,
    val error: PrepareError? = null,
)

/** Downloads the offline package on request and tells how old the one on the device is. */
class PrepareViewModel(
    private val download: DownloadOfflinePackageUseCase,
    private val store: OfflineVisitStore,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(read(PrepareUiState()))
    val state: StateFlow<PrepareUiState> = _state.asStateFlow()

    /** Reads the package on the device again, which also re-evaluates [PrepareUiState.stale]. */
    fun refresh() = _state.update { read(it) }

    private var running: Job? = null

    /** Downloads the package; the returned job ends when the state is final. Does nothing while a download is running. */
    fun prepare(): Job {
        running?.takeIf { it.isActive }?.let { return it }
        _state.update { it.copy(working = true, error = null) }
        return viewModelScope.launch {
            val error = when (download()) {
                is DownloadResult.Done -> null
                DownloadResult.NoConnection -> PrepareError.NO_CONNECTION
                DownloadResult.Failed -> PrepareError.FAILED
            }
            _state.update { read(it).copy(working = false, error = error) }
        }.also { running = it }
    }

    private fun read(previous: PrepareUiState): PrepareUiState {
        val info = store.packageInfo() ?: return previous.copy(lastDownloadedAt = null, installations = 0, stale = false)
        return previous.copy(
            lastDownloadedAt = info.downloadedAt,
            installations = info.installationIds.size,
            stale = clock.now() - info.downloadedAt > STALE_AFTER,
        )
    }

    private companion object {
        val STALE_AFTER = 7.days
    }
}
