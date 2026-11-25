package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.koin.compose.viewmodel.koinViewModel

actual val offlineModeEnabled: Boolean = true

@Composable
actual fun OfflineSyncChipSlot(modifier: Modifier) {
    SyncStatusChip(koinViewModel<SyncViewModel>(), onClick = LocalOpenSync.current, modifier = modifier)
}

@Composable
actual fun OfflineSyncScreenSlot(onBack: () -> Unit) {
    PendingChangesScreen(koinViewModel<SyncViewModel>(), onBack = onBack)
}
