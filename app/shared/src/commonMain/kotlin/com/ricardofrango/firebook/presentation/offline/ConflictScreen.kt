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
import com.ricardofrango.firebook.offline.ConflictKind
import com.ricardofrango.firebook.offline.FailureReason
import com.ricardofrango.firebook.offline.SyncState
import com.ricardofrango.firebook.presentation.components.ConfirmDialog
import com.ricardofrango.firebook.presentation.components.MessageDialog
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.sync_conclude_again
import firebook.app.shared.generated.resources.sync_conflict_in_other_installation
import firebook.app.shared.generated.resources.sync_conflict_message
import firebook.app.shared.generated.resources.sync_conflict_not_in_progress
import firebook.app.shared.generated.resources.sync_conflict_visit_in_progress
import firebook.app.shared.generated.resources.sync_discard_cancel
import firebook.app.shared.generated.resources.sync_discard_confirm
import firebook.app.shared.generated.resources.sync_discard_local_confirm
import firebook.app.shared.generated.resources.sync_discard_local_message
import firebook.app.shared.generated.resources.sync_discard_message
import firebook.app.shared.generated.resources.sync_duplicate_number
import firebook.app.shared.generated.resources.sync_duplicate_serial
import firebook.app.shared.generated.resources.sync_failed
import firebook.app.shared.generated.resources.sync_remove_added
import firebook.app.shared.generated.resources.sync_remove_added_message
import firebook.app.shared.generated.resources.sync_remove_added_replaces_another
import firebook.app.shared.generated.resources.sync_keep_mine
import firebook.app.shared.generated.resources.sync_retry
import firebook.app.shared.generated.resources.sync_signers_refused
import firebook.app.shared.generated.resources.sync_use_server
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the sync needs from the user: a conflict (keep mine, or see the server's version after a confirmation) or a
 * failure (try again; for an extinguisher added on the device and refused as a duplicate, remove it after a
 * confirmation; for a submission refused for its signers, conclude the visit again). Shows nothing for any other state.
 */
@Composable
fun ConflictScreen(viewModel: SyncViewModel, state: SyncUiState, modifier: Modifier = Modifier) {
    val openConclusion = LocalOpenVisitConclusion.current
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
        onRemoveAdded = { viewModel.askRemoveAdded(it) },
        onConfirmRemoveAdded = { viewModel.confirmRemoveAdded() },
        onCancelRemoveAdded = viewModel::cancelRemoveAdded,
        onDismissRemoveAddedRefused = viewModel::dismissRemoveAddedRefused,
        onConcludeAgain = { viewModel.concludeAgain(it, openConclusion) },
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
    onRemoveAdded: (extinguisherId: String) -> Unit,
    onConfirmRemoveAdded: () -> Unit,
    onCancelRemoveAdded: () -> Unit,
    onDismissRemoveAddedRefused: () -> Unit,
    onConcludeAgain: (visitId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sync = state.sync
    when (sync) {
        is SyncState.Conflict -> Card(modifier) {
            Text(stringResource(sync.kind.message()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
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
            val duplicate = when (sync.reason) {
                FailureReason.DUPLICATE_NUMBER -> Res.string.sync_duplicate_number
                FailureReason.DUPLICATE_SERIAL -> Res.string.sync_duplicate_serial
                else -> null
            }
            val explained = duplicate ?: Res.string.sync_signers_refused.takeIf { sync.reason == FailureReason.SIGNERS_REFUSED }
            Text(
                explained?.let { stringResource(it) } ?: sync.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton(stringResource(Res.string.sync_retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            // Only for a visit the server no longer has: retrying cannot help, and the user may drop it
            if (sync.reason == FailureReason.VISIT_GONE) {
                SecondaryButton(stringResource(Res.string.sync_discard_local_confirm), onClick = { onDiscardLocal(sync.visitId) }, modifier = Modifier.fillMaxWidth())
            }
            // A signer who can no longer sign is refused on every retry: the technician concludes again and chooses
            if (sync.reason == FailureReason.SIGNERS_REFUSED) {
                PrimaryButton(
                    stringResource(Res.string.sync_conclude_again),
                    onClick = { onConcludeAgain(sync.visitId) },
                    loading = false,
                    loadingDescription = stringResource(Res.string.loading),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // A duplicate is refused on every retry: the user may remove only that extinguisher and its records
            val added = sync.extinguisherId
            if (duplicate != null && added != null) {
                SecondaryButton(stringResource(Res.string.sync_remove_added), onClick = { onRemoveAdded(added) }, modifier = Modifier.fillMaxWidth())
            }
        }
        else -> Unit
    }
    // Taking the server's side drops this device's changes for the visit: only after the user confirms
    state.confirmingDiscard?.let { visitId ->
        ConfirmDialog(
            message = stringResource(Res.string.sync_discard_message, state.pendingCountFor(visitId)),
            confirmText = stringResource(Res.string.sync_discard_confirm),
            dismissText = stringResource(Res.string.sync_discard_cancel),
            onConfirm = onConfirmDiscard,
            onDismiss = onCancelDiscard,
        )
    }
    state.confirmingDiscardLocal?.let { visitId ->
        ConfirmDialog(
            message = stringResource(Res.string.sync_discard_local_message, state.pendingCountFor(visitId)),
            confirmText = stringResource(Res.string.sync_discard_local_confirm),
            dismissText = stringResource(Res.string.sync_discard_cancel),
            onConfirm = onConfirmDiscardLocal,
            onDismiss = onCancelDiscardLocal,
        )
    }
    if (state.confirmingRemoveAdded != null) {
        ConfirmDialog(
            message = stringResource(Res.string.sync_remove_added_message),
            confirmText = stringResource(Res.string.sync_remove_added),
            dismissText = stringResource(Res.string.sync_discard_cancel),
            onConfirm = onConfirmRemoveAdded,
            onDismiss = onCancelRemoveAdded,
        )
    }
    // Another extinguisher of the visit is replaced by this one: removing it would leave that record refused for good
    if (state.removeAddedRefused != null) {
        MessageDialog(
            message = stringResource(Res.string.sync_remove_added_replaces_another),
            closeText = stringResource(Res.string.action_close),
            onDismiss = onDismissRemoveAddedRefused,
        )
    }
}

/** One message per kind of conflict: only a change made elsewhere says so. */
private fun ConflictKind.message(): StringResource = when (this) {
    ConflictKind.VISIT_CHANGED -> Res.string.sync_conflict_message
    ConflictKind.VISIT_NOT_IN_PROGRESS -> Res.string.sync_conflict_not_in_progress
    ConflictKind.VISIT_IN_PROGRESS -> Res.string.sync_conflict_visit_in_progress
    ConflictKind.IN_OTHER_INSTALLATION -> Res.string.sync_conflict_in_other_installation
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
