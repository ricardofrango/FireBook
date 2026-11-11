package com.ricardofrango.firebook.presentation.dueextinguishers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.planning.domain.DueExtinguisher
import com.ricardofrango.firebook.presentation.common.DueTags
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.dashboard_all
import firebook.app.shared.generated.resources.dashboard_mine
import firebook.app.shared.generated.resources.due_extinguishers_column_alert
import firebook.app.shared.generated.resources.due_extinguishers_column_due
import firebook.app.shared.generated.resources.due_extinguishers_empty
import firebook.app.shared.generated.resources.due_extinguishers_empty_hint
import firebook.app.shared.generated.resources.due_extinguishers_empty_overdue
import firebook.app.shared.generated.resources.due_extinguishers_mine_hint
import firebook.app.shared.generated.resources.due_extinguishers_subtitle_overdue
import firebook.app.shared.generated.resources.due_extinguishers_subtitle_soon
import firebook.app.shared.generated.resources.due_extinguishers_tab_due_soon
import firebook.app.shared.generated.resources.due_extinguishers_tab_overdue
import firebook.app.shared.generated.resources.due_extinguishers_title
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.extinguishers_error_load
import firebook.app.shared.generated.resources.nav_home
import firebook.app.shared.generated.resources.planning_column_customer
import firebook.app.shared.generated.resources.planning_filter_city
import firebook.app.shared.generated.resources.extinguishers_column_number
import firebook.app.shared.generated.resources.extinguishers_column_type
import firebook.app.shared.generated.resources.extinguishers_column_capacity
import org.jetbrains.compose.resources.stringResource

/** "Extintores a vencer", opened from the dashboard: due soon or overdue, with "As minhas" for technicians. */
@Composable
fun DueExtinguishersScreen(viewModel: DueExtinguishersViewModel, onBack: () -> Unit, onOpenExtinguisher: (extinguisherId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.load(quietly = true) }
    val wide = LocalWideLayout.current
    val page = (uiState as? DueExtinguishersUiState.Content)?.page

    // Above the system navigation bar: this screen has no tab bar to keep it clear
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(stringResource(Res.string.due_extinguishers_title), stringResource(Res.string.action_back), onBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                BackLink(stringResource(Res.string.nav_home), onBack)
                Text(
                    stringResource(Res.string.due_extinguishers_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (page != null) {
                val count = if (query.overdue) page.overdue else page.dueSoon
                Text(
                    stringResource(if (query.overdue) Res.string.due_extinguishers_subtitle_overdue else Res.string.due_extinguishers_subtitle_soon, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (query.canChooseMine) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SegmentedControl(
                        options = listOf(stringResource(Res.string.dashboard_mine), stringResource(Res.string.dashboard_all)),
                        selected = if (query.mine) 0 else 1,
                        onSelect = { viewModel.onMineChanged(it == 0) },
                        modifier = if (wide) Modifier.width(320.dp) else Modifier.fillMaxWidth(),
                    )
                    if (query.mine) Text(stringResource(Res.string.due_extinguishers_mine_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SegmentedControl(
                options = listOf(
                    stringResource(Res.string.due_extinguishers_tab_due_soon, page?.dueSoon ?: 0),
                    stringResource(Res.string.due_extinguishers_tab_overdue, page?.overdue ?: 0),
                ),
                selected = if (query.overdue) 1 else 0,
                onSelect = { viewModel.onOverdueChanged(it == 1) },
                modifier = if (wide) Modifier.width(360.dp) else Modifier.fillMaxWidth(),
            )
            if ((uiState as? DueExtinguishersUiState.Content)?.refreshing == true) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            }
            Body(uiState, query.overdue, wide, onRetry = { viewModel.load() }, onOpenExtinguisher = onOpenExtinguisher)
        }
    }
}

@Composable
private fun ColumnScope.Body(uiState: DueExtinguishersUiState, overdue: Boolean, wide: Boolean, onRetry: () -> Unit, onOpenExtinguisher: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val card = Modifier
        .weight(1f, fill = false)
        .padding(bottom = 16.dp)
        .fillMaxWidth()
        .background(colors.surface, MaterialTheme.shapes.large)
        .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
        .clip(MaterialTheme.shapes.large)
    when (uiState) {
        DueExtinguishersUiState.Loading -> Column(modifier = card) {
            repeat(4) { Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.3f)); SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.7f)) } }
        }
        is DueExtinguishersUiState.Error -> LoadErrorState(
            icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            title = stringResource(Res.string.extinguishers_error_load),
            message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            retryText = stringResource(Res.string.action_retry),
            onRetry = onRetry,
        )
        is DueExtinguishersUiState.Content -> if (uiState.page.items.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconBadge(FireBookIcons.Extinguisher, colors.surfaceVariant, colors.onSurfaceVariant)
                Text(
                    stringResource(if (overdue) Res.string.due_extinguishers_empty_overdue else Res.string.due_extinguishers_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(stringResource(Res.string.due_extinguishers_empty_hint), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        } else {
            Column(modifier = card) {
                if (wide) TableHeader()
                LazyColumn {
                    items(uiState.page.items, key = { it.id }) { e ->
                        if (wide) TableRow(e) { onOpenExtinguisher(e.id) } else ListRow(e, divider = e != uiState.page.items.last()) { onOpenExtinguisher(e.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListRow(e: DueExtinguisher, divider: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.extinguisher_number, e.number), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.onSurface)
                Text(typeLine(e.agent, e.agentDescription, e.capacity, e.capacityUnit), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text("${e.installation.customerName} · ${e.installation.name}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FlowRow(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DueTags(e.nextHydraulicTest, e.nextCharge)
                }
            }
            Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        if (divider) HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun TableHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderCell(stringResource(Res.string.extinguishers_column_number), 0.6f)
        HeaderCell(stringResource(Res.string.extinguishers_column_type) + " · " + stringResource(Res.string.extinguishers_column_capacity), 1.4f)
        HeaderCell(stringResource(Res.string.planning_column_customer), 2.4f)
        HeaderCell(stringResource(Res.string.planning_filter_city), 1f)
        HeaderCell(stringResource(Res.string.due_extinguishers_column_due), 1f)
        HeaderCell(stringResource(Res.string.due_extinguishers_column_alert), 1.8f)
        Box(modifier = Modifier.width(20.dp))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun TableRow(e: DueExtinguisher, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(Res.string.extinguisher_number, e.number), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.onSurface, modifier = Modifier.weight(0.6f))
            Text(typeLine(e.agent, e.agentDescription, e.capacity, e.capacityUnit), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1.4f))
            Column(modifier = Modifier.weight(2.4f)) {
                Text(e.installation.customerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(e.installation.name, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(e.city ?: "—", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
            Text(e.dueOn.format(), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
            FlowRow(modifier = Modifier.weight(1.8f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DueTags(e.nextHydraulicTest, e.nextCharge)
            }
            Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}
