package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.common.formatDate
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.offline_prepare_action
import firebook.app.shared.generated.resources.offline_prepare_error_failed
import firebook.app.shared.generated.resources.offline_prepare_error_no_connection
import firebook.app.shared.generated.resources.offline_prepare_last
import firebook.app.shared.generated.resources.offline_prepare_never
import firebook.app.shared.generated.resources.offline_prepare_stale
import org.jetbrains.compose.resources.stringResource

/** "Preparar para sair": downloads the data for working with no connection and says how fresh it is. */
@Composable
fun PrepareCard(viewModel: PrepareViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    PrepareCardContent(state, onPrepare = viewModel::prepare, modifier = modifier)
}

@Composable
fun PrepareCardContent(state: PrepareUiState, onPrepare: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val last = state.lastDownloadedAt
        Text(
            if (last == null) stringResource(Res.string.offline_prepare_never)
            else stringResource(Res.string.offline_prepare_last, formatDate(last), timeInPortugal(last), state.installations),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        if (state.stale) {
            Text(stringResource(Res.string.offline_prepare_stale), style = MaterialTheme.typography.bodyMedium, color = colors.error)
        }
        state.error?.let { error ->
            Text(
                stringResource(if (error == PrepareError.NO_CONNECTION) Res.string.offline_prepare_error_no_connection else Res.string.offline_prepare_error_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.error,
            )
        }
        OutlinedButton(onClick = onPrepare, enabled = !state.working, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.offline_prepare_action))
        }
    }
}
