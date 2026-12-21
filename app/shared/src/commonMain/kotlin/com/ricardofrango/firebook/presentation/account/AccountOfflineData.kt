package com.ricardofrango.firebook.presentation.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.common.formatDate
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.offline.PrepareError
import com.ricardofrango.firebook.presentation.offline.PrepareUiState
import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import com.ricardofrango.firebook.presentation.offline.SyncViewModel
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.account_offline_data
import firebook.app.shared.generated.resources.account_offline_last
import firebook.app.shared.generated.resources.account_offline_last_value
import firebook.app.shared.generated.resources.account_offline_needs_connection
import firebook.app.shared.generated.resources.account_offline_never
import firebook.app.shared.generated.resources.account_offline_pending_link
import firebook.app.shared.generated.resources.account_offline_pending_none
import firebook.app.shared.generated.resources.account_offline_pending_one
import firebook.app.shared.generated.resources.account_offline_pending_other
import firebook.app.shared.generated.resources.account_offline_refresh
import firebook.app.shared.generated.resources.account_offline_refreshing
import firebook.app.shared.generated.resources.offline_prepare_error_failed
import firebook.app.shared.generated.resources.offline_prepare_error_no_connection
import firebook.app.shared.generated.resources.offline_prepare_stale
import org.jetbrains.compose.resources.stringResource

/**
 * "Dados offline" in "A minha conta": when the package was last downloaded, the changes waiting on the device (opening
 * "Alterações pendentes"), and "Atualizar dados offline". The same download and outbox as the home's "Preparar para
 * sair" card and the sync chip ([PrepareViewModel], [SyncViewModel]).
 */
@Composable
fun AccountOfflineData(prepare: PrepareViewModel, sync: SyncViewModel, onOpenPending: () -> Unit) {
    val prepareState by prepare.state.collectAsStateWithLifecycle()
    val syncState by sync.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { prepare.refresh() }
    AccountOfflineDataContent(prepareState, syncState.pending.size, syncState.online, onRefresh = { prepare.prepare() }, onOpenPending = onOpenPending)
}

@Composable
fun AccountOfflineDataContent(prepare: PrepareUiState, pending: Int, online: Boolean, onRefresh: () -> Unit, onOpenPending: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Section(stringResource(Res.string.account_offline_data)) {
        Card {
            val last = prepare.lastDownloadedAt
            ValueRow(
                stringResource(Res.string.account_offline_last),
                if (last == null) stringResource(Res.string.account_offline_never)
                else stringResource(Res.string.account_offline_last_value, formatDate(last), timeInPortugal(last)),
            )
            val pendingText = when (pending) {
                0 -> stringResource(Res.string.account_offline_pending_none)
                1 -> stringResource(Res.string.account_offline_pending_one)
                else -> stringResource(Res.string.account_offline_pending_other, pending)
            }
            ValueRow(pendingText, "", divider = true, trailing = if (pending > 0) {
                { LinkButton(stringResource(Res.string.account_offline_pending_link), onClick = onOpenPending) }
            } else {
                null
            })
            HorizontalDivider(color = colors.outlineVariant)
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                if (prepare.stale) Text(stringResource(Res.string.offline_prepare_stale), style = MaterialTheme.typography.bodyMedium, color = colors.error)
                prepare.error?.let { error ->
                    Text(
                        stringResource(if (error == PrepareError.NO_CONNECTION) Res.string.offline_prepare_error_no_connection else Res.string.offline_prepare_error_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                    )
                }
                if (prepare.working) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.surfaceVariant)
                }
                SecondaryButton(
                    stringResource(if (prepare.working) Res.string.account_offline_refreshing else Res.string.account_offline_refresh),
                    onClick = onRefresh,
                    enabled = online && !prepare.working,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!online) {
                    Text(
                        stringResource(Res.string.account_offline_needs_connection),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}
