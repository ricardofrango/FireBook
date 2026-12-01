package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.offline_unavailable_chip
import firebook.app.shared.generated.resources.offline_unavailable_message
import firebook.app.shared.generated.resources.sync_title
import org.jetbrains.compose.resources.stringResource

/*
 * What the offline parts show when this run could not open the offline database: the visits work online, the data on
 * the device is kept, and nothing offline can be used until the database opens again.
 */

/** In place of the sync chip in the top bars; opens the sync screen, which explains. */
@Composable
fun OfflineUnavailableChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.background(colors.errorContainer, MaterialTheme.shapes.extraLarge).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(FireBookIcons.Error, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(16.dp))
            Text(
                stringResource(Res.string.offline_unavailable_chip),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onErrorContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** In place of the "Preparar para sair" card on the home screen. */
@Composable
fun OfflineUnavailableCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(Res.string.offline_unavailable_chip), style = MaterialTheme.typography.titleSmall, color = colors.error)
        Text(stringResource(Res.string.offline_unavailable_message), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

/** In place of the "Sincronização" screen. */
@Composable
fun OfflineUnavailableScreen(onBack: () -> Unit) {
    val wide = LocalWideLayout.current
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
        ) {
            OfflineUnavailableCard()
        }
    }
}
