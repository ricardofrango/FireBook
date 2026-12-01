package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

actual val offlineModeEnabled: Boolean = false

@Composable
actual fun OfflineSyncChipSlot(modifier: Modifier) {
    // Offline visits are Android only
}

@Composable
actual fun OfflineSyncScreenSlot(onBack: () -> Unit) {
    // Offline visits are Android only
}

@Composable
actual fun OfflineNoticeSlot() {
    // Offline visits are Android only
}
