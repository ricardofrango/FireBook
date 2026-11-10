package com.ricardofrango.firebook.presentation.extinguishers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.presentation.common.ExtinguisherListRow
import com.ricardofrango.firebook.presentation.common.ExtinguisherSkeletonListRow
import com.ricardofrango.firebook.presentation.common.ExtinguisherSkeletonTableRow
import com.ricardofrango.firebook.presentation.common.ExtinguisherTableHeader
import com.ricardofrango.firebook.presentation.common.ExtinguisherTableRow
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguishers_count_one
import firebook.app.shared.generated.resources.extinguishers_count_other
import firebook.app.shared.generated.resources.extinguishers_empty
import firebook.app.shared.generated.resources.extinguishers_empty_hint
import firebook.app.shared.generated.resources.extinguishers_error_load
import firebook.app.shared.generated.resources.extinguishers_filter
import firebook.app.shared.generated.resources.extinguishers_filter_active
import firebook.app.shared.generated.resources.extinguishers_filter_all
import firebook.app.shared.generated.resources.extinguishers_filter_out_of_service
import firebook.app.shared.generated.resources.extinguishers_new
import firebook.app.shared.generated.resources.extinguishers_no_results
import firebook.app.shared.generated.resources.extinguishers_no_results_filter
import firebook.app.shared.generated.resources.extinguishers_no_results_hint
import firebook.app.shared.generated.resources.extinguishers_results_one
import firebook.app.shared.generated.resources.extinguishers_results_other
import firebook.app.shared.generated.resources.extinguishers_search_hint
import firebook.app.shared.generated.resources.extinguishers_title
import firebook.app.shared.generated.resources.installation_error_not_found
import firebook.app.shared.generated.resources.users_clear_search
import firebook.app.shared.generated.resources.users_search
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * An installation's extinguishers, with search and a status filter. [canEdit] shows "Novo extintor"
 * (administrators and coordinators); everyone else only looks them up.
 */
@Composable
fun ExtinguishersScreen(viewModel: ExtinguishersViewModel, canEdit: Boolean, onBack: () -> Unit, onOpen: (ExtinguisherSummary) -> Unit, onCreate: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    ExtinguishersContent(
        uiState = uiState,
        filter = filter,
        header = header,
        canEdit = canEdit,
        onBack = onBack,
        onQueryChanged = viewModel::onQueryChanged,
        onFilterChanged = viewModel::onFilterChanged,
        onClearFilter = viewModel::clearFilter,
        onRetry = { viewModel.refresh() },
        onOpen = onOpen,
        onCreate = onCreate,
    )
}

@Composable
fun ExtinguishersContent(
    uiState: ExtinguishersUiState,
    filter: ExtinguishersFilter,
    header: ListHeader?,
    canEdit: Boolean,
    onBack: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onFilterChanged: (ExtinguisherFilter) -> Unit,
    onClearFilter: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (ExtinguisherSummary) -> Unit,
    onCreate: () -> Unit,
) {
    val wide = LocalWideLayout.current
    if (wide) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 48.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BackLink(header?.let { "${it.customerName} · ${it.installationName}" }.orEmpty(), onBack)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.extinguishers_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (canEdit) PrimaryButton(stringResource(Res.string.extinguishers_new), onClick = onCreate, modifier = Modifier.widthIn(min = 200.dp))
            }
            if (uiState !is ExtinguishersUiState.Error) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(filter.query, onQueryChanged, Modifier.width(360.dp))
                    StatusFilter(filter.filter, onFilterChanged, Modifier.width(240.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Count(uiState) }
                }
            }
            Body(uiState, filter, canEdit, onRetry, onClearFilter, onOpen, onCreate, wide = true)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_back)) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.extinguishers_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (header != null) {
                            Text(header.installationName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.5f))
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState !is ExtinguishersUiState.Error) {
                        SearchField(filter.query, onQueryChanged, Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatusFilter(filter.filter, onFilterChanged, Modifier.width(190.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Count(uiState) }
                        }
                    }
                    Body(uiState, filter, canEdit, onRetry, onClearFilter, onOpen, onCreate, wide = false)
                }
            }
            if (canEdit && uiState !is ExtinguishersUiState.Error) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    icon = { Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text(stringResource(Res.string.extinguishers_new), style = MaterialTheme.typography.titleMedium) },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    // Above the system navigation bar: this screen has no tab bar to keep it clear
                    modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.navigationBars).padding(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChanged: (String) -> Unit, modifier: Modifier) {
    FireBookTextField(
        value = query,
        onValueChange = onQueryChanged,
        label = stringResource(Res.string.users_search),
        placeholder = stringResource(Res.string.extinguishers_search_hint),
        leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        trailing = if (query.isNotEmpty()) {
            { IconButton(onClick = { onQueryChanged("") }) { Icon(FireBookIcons.Close, contentDescription = stringResource(Res.string.users_clear_search), modifier = Modifier.size(20.dp)) } }
        } else {
            null
        },
        minHeight = 56.dp,
        modifier = modifier,
    )
}

private fun ExtinguisherFilter.label(): StringResource = when (this) {
    ExtinguisherFilter.ALL -> Res.string.extinguishers_filter_all
    ExtinguisherFilter.ACTIVE -> Res.string.extinguishers_filter_active
    ExtinguisherFilter.OUT_OF_SERVICE -> Res.string.extinguishers_filter_out_of_service
}

@Composable
private fun StatusFilter(filter: ExtinguisherFilter, onFilterChanged: (ExtinguisherFilter) -> Unit, modifier: Modifier) {
    FireBookSelectField(
        label = stringResource(Res.string.extinguishers_filter),
        selected = filter,
        options = ExtinguisherFilter.entries,
        optionLabel = { stringResource(it.label()) },
        onSelect = onFilterChanged,
        placeholder = "",
        height = 56.dp,
        modifier = modifier,
    )
}

/** "12 extintores" (those still in the installation, like its details count them), or "0 resultados" while searching. */
@Composable
private fun Count(uiState: ExtinguishersUiState) {
    val content = uiState as? ExtinguishersUiState.Content ?: return
    val count = if (content.filtered) content.extinguishers.size else content.extinguishers.count { it.status != ExtinguisherStatus.TRANSFERRED }
    val text = when {
        content.filtered -> stringResource(if (count == 1) Res.string.extinguishers_results_one else Res.string.extinguishers_results_other, count)
        else -> stringResource(if (count == 1) Res.string.extinguishers_count_one else Res.string.extinguishers_count_other, count)
    }
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun ColumnScope.Body(
    uiState: ExtinguishersUiState,
    filter: ExtinguishersFilter,
    canEdit: Boolean,
    onRetry: () -> Unit,
    onClearFilter: () -> Unit,
    onOpen: (ExtinguisherSummary) -> Unit,
    onCreate: () -> Unit,
    wide: Boolean,
) {
    when (uiState) {
        ExtinguishersUiState.Loading -> Card { if (wide) { ExtinguisherTableHeader(compact = false); repeat(4) { ExtinguisherSkeletonTableRow() } } else repeat(3) { ExtinguisherSkeletonListRow() } }
        is ExtinguishersUiState.Error -> LoadErrorState(
            icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            title = stringResource(if (uiState.error == LoadError.NOT_FOUND) Res.string.installation_error_not_found else Res.string.extinguishers_error_load),
            message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            retryText = if (uiState.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
            onRetry = onRetry,
            modifier = if (wide) Modifier else Modifier.padding(top = 48.dp),
        )
        is ExtinguishersUiState.Content -> when {
            uiState.extinguishers.isEmpty() && !uiState.filtered -> Message(
                FireBookIcons.Extinguisher,
                stringResource(Res.string.extinguishers_empty),
                hint = if (canEdit) stringResource(Res.string.extinguishers_empty_hint) else null,
                action = if (canEdit && wide) stringResource(Res.string.extinguishers_new) to onCreate else null,
            )
            uiState.extinguishers.isEmpty() -> Message(
                FireBookIcons.Search,
                if (filter.query.isBlank()) stringResource(Res.string.extinguishers_no_results_filter) else stringResource(Res.string.extinguishers_no_results, filter.query.trim()),
                hint = stringResource(Res.string.extinguishers_no_results_hint),
                action = stringResource(Res.string.users_clear_search) to onClearFilter,
            )
            wide -> Card {
                ExtinguisherTableHeader(compact = false)
                LazyColumn { items(uiState.extinguishers, key = { it.id }) { ExtinguisherTableRow(it, compact = false) { onOpen(it) } } }
            }
            // Space below the card, not inside it, keeps the last row clear of the "Novo extintor" button
            else -> Card(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = if (canEdit) 88.dp else 16.dp)) {
                LazyColumn {
                    items(uiState.extinguishers, key = { it.id }) { ExtinguisherListRow(it, onClick = { onOpen(it) }, divider = it != uiState.extinguishers.last()) }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Card(outer: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .then(outer)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(1.dp),
        content = content,
    )
}

@Composable
private fun ColumnScope.Message(icon: ImageVector, message: String, hint: String? = null, action: Pair<String, () -> Unit>? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        action?.let { (label, onClick) ->
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}
