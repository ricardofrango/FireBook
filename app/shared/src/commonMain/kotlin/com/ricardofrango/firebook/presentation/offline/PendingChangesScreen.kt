package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.offline.ChangeKind
import com.ricardofrango.firebook.offline.OutboxEntry
import com.ricardofrango.firebook.offline.SyncState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.sync_change_add_extinguisher
import firebook.app.shared.generated.resources.sync_change_open
import firebook.app.shared.generated.resources.sync_change_save_record
import firebook.app.shared.generated.resources.sync_change_submit
import firebook.app.shared.generated.resources.sync_send_now
import firebook.app.shared.generated.resources.sync_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "Sincronização": where the sending stands, the changes waiting on the device, and what a conflict or failure needs. */
@Composable
fun PendingChangesScreen(viewModel: SyncViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PendingChangesContent(
        state = state,
        onBack = onBack,
        onSendNow = { viewModel.sendNow() },
        conflict = { ConflictScreen(viewModel, state) },
    )
}

@Composable
fun PendingChangesContent(state: SyncUiState, onBack: () -> Unit, onSendNow: () -> Unit, conflict: @Composable () -> Unit) {
    val wide = LocalWideLayout.current
    val sending = state.sync is SyncState.Sending
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_back)) }
            Text(
                stringResource(Res.string.sync_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(syncHeadline(state), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            conflict()
            if (state.pending.isNotEmpty()) {
                PrimaryButton(
                    stringResource(Res.string.sync_send_now),
                    onClick = onSendNow,
                    loading = sending,
                    loadingDescription = stringResource(Res.string.loading),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.pending.forEach { PendingRow(it) }
            }
        }
    }
}

@Composable
private fun PendingRow(entry: OutboxEntry) {
    Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
        Text(stringResource(entry.change.kind.label()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

private fun ChangeKind.label(): StringResource = when (this) {
    ChangeKind.OPEN -> Res.string.sync_change_open
    ChangeKind.SAVE_RECORD -> Res.string.sync_change_save_record
    ChangeKind.ADD_EXTINGUISHER -> Res.string.sync_change_add_extinguisher
    ChangeKind.SUBMIT -> Res.string.sync_change_submit
}
