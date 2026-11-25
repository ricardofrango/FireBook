package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.offline.DatabaseResetNotice
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

actual val offlineModeEnabled: Boolean = true

@Composable
actual fun OfflineSyncChipSlot(modifier: Modifier) {
    SyncStatusChip(koinViewModel<SyncViewModel>(), onClick = LocalOpenSync.current, modifier = modifier)
    // The chip is on the home and visit top bars, so the notice of lost offline data is seen on the first screen
    val notice = koinInject<DatabaseResetNotice>()
    val pending by notice.pending.collectAsStateWithLifecycle()
    if (pending) DatabaseResetNoticeDialog(onAcknowledge = notice::dismiss)
}

@Composable
actual fun OfflineSyncScreenSlot(onBack: () -> Unit) {
    PendingChangesScreen(koinViewModel<SyncViewModel>(), onBack = onBack)
}
