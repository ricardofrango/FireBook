package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import com.ricardofrango.firebook.offline.offlineAvailable
import org.koin.compose.viewmodel.koinViewModel

@Composable
actual fun OfflinePrepareSlot() {
    if (offlineAvailable()) PrepareCard(koinViewModel<PrepareViewModel>()) else OfflineUnavailableCard()
}
