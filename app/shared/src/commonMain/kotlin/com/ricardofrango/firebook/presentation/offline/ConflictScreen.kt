package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.offline.SyncState
import com.ricardofrango.firebook.offline.FailureReason
import com.ricardofrango.firebook.presentation.components.ConfirmDialog
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.sync_conflict_message
import firebook.app.shared.generated.resources.sync_discard_cancel
import firebook.app.shared.generated.resources.sync_discard_confirm
import firebook.app.shared.generated.resources.sync_discard_local_confirm
import firebook.app.shared.generated.resources.sync_discard_local_message
import firebook.app.shared.generated.resources.sync_discard_message
import firebook.app.shared.generated.resources.sync_failed
import firebook.app.shared.generated.resources.sync_keep_mine
import firebook.app.shared.generated.resources.sync_retry
import firebook.app.shared.generated.resources.sync_use_server
import org.jetbrains.compose.resources.stringResource

/**
 * What the sync needs from the user: a conflict (keep mine, or see the server's version after a confirmation) or a
 * failure (try again). Shows nothing for any other state.
 */
@Composable
fun ConflictScreen(viewModel: SyncViewModel, state: SyncUiState, modifier: Modifier = Modifier) {
    ConflictContent(
        state = state,
        onKeepMine = viewModel::keepMine,
        onUseServer = viewModel::askUseServer,
        onRetry = { viewModel.retry() },
        onConfirmDiscard = { viewModel.confirmUseServer() },
        onCancelDiscard = viewModel::cancelUseServer,
        onDiscardLocal = viewModel::askDiscardLocal,
        onConfirmDiscardLocal = { viewModel.confirmDiscardLocal() },
        onCancelDiscardLocal = viewModel::cancelDiscardLocal,
        modifier = modifier,
    )
}

@Composable
fun ConflictContent(
    state: SyncUiState,
    onKeepMine: (visitId: String) -> Unit,
    onUseServer: (visitId: String) -> Unit,
    onRetry: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onCancelDiscard: () -> Unit,
    onDiscardLocal: (visitId: String) -> Unit,
    onConfirmDiscardLocal: () -> Unit,
    onCancelDiscardLocal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sync = state.sync
    when (sync) {
        is SyncState.Conflict -> Card(modifier) {
            Text(stringResource(Res.string.sync_conflict_message), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            PrimaryButton(
                stringResource(Res.string.sync_keep_mine),
                onClick = { onKeepMine(sync.visitId) },
                loading = false,
                loadingDescription = stringResource(Res.string.loading),
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryButton(stringResource(Res.string.sync_use_server), onClick = { onUseServer(sync.visitId) }, modifier = Modifier.fillMaxWidth())
        }
        is SyncState.Failed -> Card(modifier) {
            Text(stringResource(Res.string.sync_failed), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(sync.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SecondaryButton(stringResource(Res.string.sync_retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            // Only for a visit the server no longer has: retrying cannot help, and the user may drop it
            if (sync.reason == FailureReason.VISIT_GONE) {
                SecondaryButton(stringResource(Res.string.sync_discard_local_confirm), onClick = { onDiscardLocal(sync.visitId) }, modifier = Modifier.fillMaxWidth())
            }
        }
        else -> Unit
    }
    // Taking the server's side drops this device's changes for the visit: only after the user confirms
    if (state.confirmingDiscard != null) {
        ConfirmDialog(
            message = stringResource(Res.string.sync_discard_message),
            confirmText = stringResource(Res.string.sync_discard_confirm),
            dismissText = stringResource(Res.string.sync_discard_cancel),
            onConfirm = onConfirmDiscard,
            onDismiss = onCancelDiscard,
        )
    }
    if (state.confirmingDiscardLocal != null) {
        ConfirmDialog(
            message = stringResource(Res.string.sync_discard_local_message),
            confirmText = stringResource(Res.string.sync_discard_local_confirm),
            dismissText = stringResource(Res.string.sync_discard_cancel),
            onConfirm = onConfirmDiscardLocal,
            onDismiss = onCancelDiscardLocal,
        )
    }
}

@Composable
private fun Card(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
