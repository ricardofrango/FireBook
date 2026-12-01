package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.offline.SyncState
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.sync_all_sent
import firebook.app.shared.generated.resources.sync_held_for_technician
import firebook.app.shared.generated.resources.sync_offline_pending
import firebook.app.shared.generated.resources.sync_pending
import firebook.app.shared.generated.resources.sync_sending
import org.jetbrains.compose.resources.stringResource

/** The sync status in the top bars; opens the sync screen. */
@Composable
fun SyncStatusChip(viewModel: SyncViewModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncStatusChipContent(state, onClick, modifier)
}

@Composable
fun SyncStatusChipContent(state: SyncUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val attention = state.sync is SyncState.Conflict || state.sync is SyncState.Failed || state.sync is SyncState.HeldForTechnician || !state.online
    val container = if (attention) colors.errorContainer else colors.surfaceVariant
    val content = if (attention) colors.onErrorContainer else colors.onSurfaceVariant
    // The touch target is 48dp tall; the pill inside it is smaller
    Box(modifier = modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.background(container, MaterialTheme.shapes.extraLarge).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (state.online) FireBookIcons.Check else FireBookIcons.Offline,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(16.dp),
            )
            Text(syncHeadline(state), style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The one line that says where the sync stands: used by the chip and the top of the sync screen. */
@Composable
internal fun syncHeadline(state: SyncUiState): String {
    val sync = state.sync
    return when {
        sync is SyncState.Sending -> stringResource(Res.string.sync_sending, sync.done + 1, sync.total)
        !state.online -> stringResource(Res.string.sync_offline_pending, state.pending.size)
        sync is SyncState.HeldForTechnician -> stringResource(Res.string.sync_held_for_technician, sync.pending)
        state.pending.isNotEmpty() -> stringResource(Res.string.sync_pending)
        else -> stringResource(Res.string.sync_all_sent)
    }
}
