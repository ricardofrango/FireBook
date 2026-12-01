package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.locationLine
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.offline.OfflineSyncChipSlot
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.users_clear_search
import firebook.app.shared.generated.resources.users_search
import firebook.app.shared.generated.resources.visit_add
import firebook.app.shared.generated.resources.visit_added_on_site
import firebook.app.shared.generated.resources.visit_all_verified
import firebook.app.shared.generated.resources.visit_conclude
import firebook.app.shared.generated.resources.visit_error_load
import firebook.app.shared.generated.resources.visit_error_not_found
import firebook.app.shared.generated.resources.visit_filter_all
import firebook.app.shared.generated.resources.visit_filter_by_status
import firebook.app.shared.generated.resources.visit_filter_count
import firebook.app.shared.generated.resources.visit_filter_done
import firebook.app.shared.generated.resources.visit_filter_pending
import firebook.app.shared.generated.resources.visit_filter_rejected
import firebook.app.shared.generated.resources.visit_in_progress
import firebook.app.shared.generated.resources.visit_installation_line
import firebook.app.shared.generated.resources.visit_no_results
import firebook.app.shared.generated.resources.visit_no_results_filter
import firebook.app.shared.generated.resources.visit_pending_left_one
import firebook.app.shared.generated.resources.visit_pending_left_other
import firebook.app.shared.generated.resources.visit_progress
import firebook.app.shared.generated.resources.visit_search_hint
import firebook.app.shared.generated.resources.visit_select_hint
import firebook.app.shared.generated.resources.visit_submitted
import firebook.app.shared.generated.resources.visit_title
import org.jetbrains.compose.resources.stringResource

/**
 * "Manutenção em curso": the visit's extinguishers with their status, search and filters, "Adicionar extintor", and
 * "Concluir manutenção". On phones a row opens [onOpenExtinguisher]; on wide screens [recordPanel] shows the chosen
 * extinguisher beside the list, and calls back with the next one to verify (or null) after saving.
 */
@Composable
fun VisitScreen(
    viewModel: VisitViewModel,
    onBack: () -> Unit,
    onOpenExtinguisher: (extinguisherId: String) -> Unit,
    onConclude: () -> Unit,
    recordPanel: @Composable (extinguisherId: String, onDone: (next: String?) -> Unit) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val add by viewModel.add.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    val wide = LocalWideLayout.current
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val onOpen: (String) -> Unit = if (wide) ({ selectedId = it }) else onOpenExtinguisher

    if (wide) {
        Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.width(500.dp).fillMaxHeight().padding(start = 32.dp, end = 24.dp, top = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val visit = (uiState as? VisitUiState.Content)?.visit
                BackLink(visit?.installation?.name.orEmpty(), onBack)
                Text(stringResource(Res.string.visit_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
                OfflineSyncChipSlot(Modifier.align(Alignment.Start))
                ListBody(uiState, selectedId, viewModel, onOpen, onConclude)
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(modifier = Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
                val id = selectedId
                val content = uiState as? VisitUiState.Content
                if (id != null && content != null && content.visit.extinguishers.any { it.id == id }) {
                    // Keyed on the extinguisher, so each one starts at the top of the panel
                    key(id) { recordPanel(id) { next -> selectedId = next } }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(48.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconBadge(FireBookIcons.Extinguisher, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(Res.string.visit_select_hint), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
            val visit = (uiState as? VisitUiState.Content)?.visit
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_back)) }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.visit_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
                    if (visit != null) {
                        Text(
                            stringResource(Res.string.visit_installation_line, visit.installation.customerName, visit.installation.customerNumber),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OfflineSyncChipSlot()
            }
            Column(modifier = Modifier.weight(1f).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ListBody(uiState, selectedId = null, viewModel, onOpen, onConclude)
            }
        }
    }

    add?.let { state ->
        if (state.elsewhere != null) {
            ElsewhereDialog(state, onDismiss = viewModel::dismissElsewhere, onMove = viewModel::moveHere)
        } else {
            AddExtinguisherDialog(state, onChange = viewModel::updateAdd, onDismiss = viewModel::closeAdd, onConfirm = viewModel::confirmAdd)
        }
    }
}

@Composable
private fun ColumnScope.ListBody(uiState: VisitUiState, selectedId: String?, viewModel: VisitViewModel, onOpen: (String) -> Unit, onConclude: () -> Unit) {
    when (uiState) {
        VisitUiState.Loading -> {
            SkeletonBlock(96.dp, Modifier.fillMaxWidth(), MaterialTheme.shapes.large)
            SkeletonBlock(56.dp, Modifier.fillMaxWidth())
            repeat(4) { SkeletonBlock(64.dp, Modifier.fillMaxWidth()) }
        }
        is VisitUiState.Error -> LoadErrorState(
            icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            title = stringResource(if (uiState.error == LoadError.NOT_FOUND) Res.string.visit_error_not_found else Res.string.visit_error_load),
            message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            retryText = if (uiState.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
            onRetry = { viewModel.refresh() },
            modifier = Modifier.padding(top = 24.dp),
        )
        is VisitUiState.Content -> {
            val visit = uiState.visit
            Summary(visit)
            FireBookTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChanged,
                label = stringResource(Res.string.users_search),
                placeholder = stringResource(Res.string.visit_search_hint),
                leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                trailing = if (uiState.query.isNotEmpty()) {
                    { IconButton(onClick = viewModel::clearSearch) { Icon(FireBookIcons.Close, contentDescription = stringResource(Res.string.users_clear_search), modifier = Modifier.size(20.dp)) } }
                } else {
                    null
                },
                minHeight = 56.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Filters(uiState, viewModel)
            val shown = uiState.shown
            if (shown.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (uiState.query.isNotBlank()) stringResource(Res.string.visit_no_results, uiState.query.trim()) else stringResource(Res.string.visit_no_results_filter),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    if (uiState.query.isNotBlank()) {
                        TextButton(onClick = viewModel::clearSearch, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.users_clear_search), style = MaterialTheme.typography.labelLarge) }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                        .padding(1.dp),
                ) {
                    items(shown, key = { it.id }) { e ->
                        VisitExtinguisherRow(e, selected = e.id == selectedId, divider = e != shown.last()) { onOpen(e.id) }
                    }
                }
            }
            Actions(visit, viewModel::openAdd, onConclude)
        }
    }
}

/** "Em curso · Oficina fixa", "7 de 12 verificados" with a bar, and the day and customer. */
@Composable
private fun Summary(visit: Visit) {
    VisitCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (visit.status == VisitStatus.IN_PROGRESS) {
                IconChip(stringResource(Res.string.visit_in_progress), FireBookIcons.Clock, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            } else {
                IconChip(stringResource(Res.string.visit_submitted), FireBookIcons.Check, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(stringResource(visit.workshop.kind.label()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val total = visit.extinguishers.size
        Text(
            stringResource(Res.string.visit_progress, visit.verifiedCount, total),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else visit.verifiedCount.toFloat() / total },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        Text(
            listOf(visit.visitDate.format(), stringResource(Res.string.visit_installation_line, visit.installation.customerName, visit.installation.customerNumber)).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Todos | Por verificar | Verificados | Rejeitados", and "Filtrar por estado" with how many have each status. */
@Composable
private fun Filters(state: VisitUiState.Content, viewModel: VisitViewModel) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SegmentedControl(
            options = listOf(Res.string.visit_filter_all, Res.string.visit_filter_pending, Res.string.visit_filter_done, Res.string.visit_filter_rejected).map { stringResource(it) },
            selected = if (state.status != null) -1 else state.filter.ordinal,
            onSelect = { viewModel.selectFilter(VisitFilter.entries[it]) },
            modifier = Modifier.weight(1f),
        )
        Box {
            val filtering = state.status != null
            IconButton(onClick = { menu = true }, modifier = Modifier.semantics { selected = filtering }) {
                Icon(
                    FireBookIcons.Filter,
                    contentDescription = stringResource(Res.string.visit_filter_by_status),
                    tint = if (filtering) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = MaterialTheme.colorScheme.surface) {
                Text(
                    stringResource(Res.string.visit_filter_by_status),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                val counts = state.counts
                StatusOption(stringResource(Res.string.visit_filter_count, stringResource(Res.string.visit_filter_all), state.visit.extinguishers.size), state.status == null) {
                    menu = false
                    viewModel.selectStatus(null)
                }
                VisitExtinguisherStatus.entries.filter { (counts[it] ?: 0) > 0 }.forEach { status ->
                    StatusOption(stringResource(Res.string.visit_filter_count, stringResource(status.label()), counts[status] ?: 0), state.status == status) {
                        menu = false
                        viewModel.selectStatus(status)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusOption(text: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        trailingIcon = if (checked) {
            { Icon(FireBookIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
internal fun VisitExtinguisherRow(e: VisitExtinguisher, selected: Boolean, divider: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.extinguisher_number, e.number), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                VisitStatusChip(e.status)
                if (e.addedOnSite) {
                    IconChip(stringResource(Res.string.visit_added_on_site), FireBookIcons.Add, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Text(
                listOf(typeLine(e.agent, e.agentDescription, e.capacity, e.capacityUnit), locationLine(e.building, e.block, e.floor, e.zone, e.locationDetail)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** "Adicionar extintor" and "Concluir manutenção", with how many are left to verify. */
@Composable
private fun Actions(visit: Visit, onAdd: () -> Unit, onConclude: () -> Unit) {
    val pending = visit.extinguishers.count { it.status.pending }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (visit.status == VisitStatus.IN_PROGRESS) SecondaryButton(stringResource(Res.string.visit_add), onClick = onAdd, modifier = Modifier.weight(1f))
            PrimaryButton(stringResource(Res.string.visit_conclude), onClick = onConclude, modifier = Modifier.weight(1f))
        }
        if (visit.status == VisitStatus.IN_PROGRESS) {
            Text(
                when (pending) {
                    0 -> stringResource(Res.string.visit_all_verified)
                    1 -> stringResource(Res.string.visit_pending_left_one)
                    else -> stringResource(Res.string.visit_pending_left_other, pending)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
