package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.offline.DatabaseResetNotice
import com.ricardofrango.firebook.offline.offlineAvailable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** On only when this run opened the offline database; otherwise the visits work online, as on iOS. */
actual val offlineModeEnabled: Boolean get() = offlineAvailable()

@Composable
actual fun OfflineSyncChipSlot(modifier: Modifier) {
    if (offlineAvailable()) {
        SyncStatusChip(koinViewModel<SyncViewModel>(), onClick = LocalOpenSync.current, modifier = modifier)
    } else {
        OfflineUnavailableChip(onClick = LocalOpenSync.current, modifier = modifier)
    }
}

@Composable
actual fun OfflineSyncScreenSlot(onBack: () -> Unit) {
    if (offlineAvailable()) PendingChangesScreen(koinViewModel<SyncViewModel>(), onBack = onBack) else OfflineUnavailableScreen(onBack)
}

@Composable
actual fun OfflineNoticeSlot() {
    val notice = koinInject<DatabaseResetNotice>()
    val pending by notice.pending.collectAsStateWithLifecycle()
    if (pending) DatabaseResetNoticeDialog(onAcknowledge = notice::dismiss)
}
