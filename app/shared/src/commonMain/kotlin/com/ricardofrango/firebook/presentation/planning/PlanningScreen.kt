package com.ricardofrango.firebook.presentation.planning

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import com.ricardofrango.firebook.planning.domain.PlanningEntry
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningPage
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.presentation.common.CustomerStatusChip
import com.ricardofrango.firebook.presentation.common.MaintenanceStatusTag
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.monthOfYear
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.visit_validated
import firebook.app.shared.generated.resources.visit_awaiting_validation
import firebook.app.shared.generated.resources.visit_in_progress
import com.ricardofrango.firebook.presentation.common.IconChip
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.planning_apply
import firebook.app.shared.generated.resources.planning_apply_count
import firebook.app.shared.generated.resources.planning_clear
import firebook.app.shared.generated.resources.planning_clear_filters
import firebook.app.shared.generated.resources.planning_column_city
import firebook.app.shared.generated.resources.planning_column_customer
import firebook.app.shared.generated.resources.planning_column_extinguishers
import firebook.app.shared.generated.resources.planning_column_last
import firebook.app.shared.generated.resources.planning_column_month
import firebook.app.shared.generated.resources.planning_column_status
import firebook.app.shared.generated.resources.planning_column_technician
import firebook.app.shared.generated.resources.planning_count_one
import firebook.app.shared.generated.resources.planning_count_other
import firebook.app.shared.generated.resources.planning_empty_month
import firebook.app.shared.generated.resources.planning_empty_overdue
import firebook.app.shared.generated.resources.planning_empty_unscheduled
import firebook.app.shared.generated.resources.planning_error_load
import firebook.app.shared.generated.resources.planning_export
import firebook.app.shared.generated.resources.planning_extinguishers_one
import firebook.app.shared.generated.resources.planning_extinguishers_other
import firebook.app.shared.generated.resources.planning_filter_all
import firebook.app.shared.generated.resources.planning_filter_all_cities
import firebook.app.shared.generated.resources.planning_filter_city
import firebook.app.shared.generated.resources.planning_filter_municipality
import firebook.app.shared.generated.resources.planning_filter_technician
import firebook.app.shared.generated.resources.planning_filters
import firebook.app.shared.generated.resources.planning_last_short
import firebook.app.shared.generated.resources.planning_next_month
import firebook.app.shared.generated.resources.planning_no_results
import firebook.app.shared.generated.resources.planning_no_results_hint
import firebook.app.shared.generated.resources.planning_no_technician
import firebook.app.shared.generated.resources.planning_not_implemented
import firebook.app.shared.generated.resources.planning_previous_month
import firebook.app.shared.generated.resources.planning_search_hint
import firebook.app.shared.generated.resources.planning_tab_month
import firebook.app.shared.generated.resources.planning_tab_overdue
import firebook.app.shared.generated.resources.planning_tab_unscheduled
import firebook.app.shared.generated.resources.planning_this_month
import firebook.app.shared.generated.resources.planning_title
import firebook.app.shared.generated.resources.users_search
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * "Planeamento": the installations due in a month, overdue, or unscheduled, with search and filters (REQUIREMENTS
 * section 5.3), for every profile. "Exportar" is not available yet and says so.
 */
@Composable
fun PlanningScreen(viewModel: PlanningViewModel, onOpenInstallation: (installationId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val technicians by viewModel.technicians.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val onExport: () -> Unit = { scope.launch { snackbar.showSnackbar(getString(Res.string.planning_not_implemented)) } }
    val wide = LocalWideLayout.current
    var showFilters by remember { mutableStateOf(false) }
    val page = (uiState as? PlanningUiState.Content)?.page

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (wide) {
                Column(modifier = Modifier.padding(start = 48.dp, end = 48.dp, top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Title(wide = true, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(Res.string.planning_export), onClick = onExport, modifier = Modifier.width(160.dp))
                    }
                    MonthSelector(query.month, query.month == query.currentMonth, viewModel::previousMonth, viewModel::nextMonth, viewModel::goToThisMonth)
                    ViewTabs(query.view, page, viewModel::onViewChanged, Modifier)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SearchField(query.filter.query, viewModel::onQueryChanged, Modifier.width(300.dp))
                        InlineFilters(query.filter, page, technicians, viewModel::applyFilters, Modifier.weight(1f))
                        if (query.filter.count > 0 || query.filter.query.isNotBlank()) {
                            TextButton(onClick = viewModel::clearFilters, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(Res.string.planning_clear_filters), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Title(wide = false, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showFilters = true }) {
                        BadgedBox(badge = { if (query.filter.count > 0) Badge { Text(query.filter.count.toString()) } }) {
                            Icon(FireBookIcons.Filter, contentDescription = stringResource(Res.string.planning_filters))
                        }
                    }
                    IconButton(onClick = onExport) { Icon(FireBookIcons.Download, contentDescription = stringResource(Res.string.planning_export)) }
                }
                Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MonthSelector(query.month, query.month == query.currentMonth, viewModel::previousMonth, viewModel::nextMonth, viewModel::goToThisMonth)
                    ViewTabs(query.view, page, viewModel::onViewChanged, Modifier.fillMaxWidth())
                    SearchField(query.filter.query, viewModel::onQueryChanged, Modifier.fillMaxWidth())
                }
            }
            if ((uiState as? PlanningUiState.Content)?.refreshing == true) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (wide) 48.dp else 20.dp).padding(top = 12.dp, bottom = if (wide) 32.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Body(uiState, query, wide, onOpenInstallation, onRetry = { viewModel.refresh() }, onClearFilters = viewModel::clearFilters)
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (showFilters && !wide) {
        FiltersSheet(query.filter, page, technicians, onDismiss = { showFilters = false }) { city, municipality, technician ->
            showFilters = false
            viewModel.applyFilters(city, municipality, technician)
        }
    }
}

@Composable
private fun Title(wide: Boolean, modifier: Modifier) {
    Text(
        stringResource(Res.string.planning_title),
        style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}

/** "‹ novembro de 2026 ›" and "Este mês". */
@Composable
private fun MonthSelector(month: CalendarMonth, isThisMonth: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, onThisMonth: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) { Icon(FireBookIcons.ChevronLeft, contentDescription = stringResource(Res.string.planning_previous_month)) }
        Text(
            monthOfYear(month),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(170.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(onClick = onNext) { Icon(FireBookIcons.ChevronRight, contentDescription = stringResource(Res.string.planning_next_month)) }
        if (!isThisMonth) {
            TextButton(onClick = onThisMonth, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.planning_this_month), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ViewTabs(view: PlanningView, page: PlanningPage?, onViewChanged: (PlanningView) -> Unit, modifier: Modifier) {
    val views = PlanningView.entries
    SegmentedControl(
        options = listOf(
            stringResource(Res.string.planning_tab_month, page?.monthCount ?: 0),
            stringResource(Res.string.planning_tab_overdue, page?.overdueCount ?: 0),
            stringResource(Res.string.planning_tab_unscheduled, page?.unscheduledCount ?: 0),
        ),
        selected = views.indexOf(view),
        onSelect = { onViewChanged(views[it]) },
        modifier = modifier,
        fill = !LocalWideLayout.current,
    )
}

@Composable
private fun SearchField(query: String, onQueryChanged: (String) -> Unit, modifier: Modifier) {
    FireBookTextField(
        value = query,
        onValueChange = onQueryChanged,
        label = stringResource(Res.string.users_search),
        placeholder = stringResource(Res.string.planning_search_hint),
        leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        minHeight = 56.dp,
        modifier = modifier,
    )
}

@Composable
private fun technicianLabel(choice: TechnicianChoice, technicians: List<Technician>): String = when (choice) {
    TechnicianChoice.Any -> stringResource(Res.string.planning_filter_all)
    TechnicianChoice.None -> stringResource(Res.string.planning_no_technician)
    is TechnicianChoice.Is -> technicians.firstOrNull { it.id == choice.id }?.name.orEmpty()
}

/** City, municipality, and technician selects, applied at once (wide screens). */
@Composable
private fun InlineFilters(
    filter: PlanningFilter,
    page: PlanningPage?,
    technicians: List<Technician>,
    onApply: (String?, String?, TechnicianChoice) -> Unit,
    modifier: Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilterSelects(filter.city, filter.municipality, filter.technician, page, technicians, Modifier.weight(1f)) { city, municipality, technician ->
            onApply(city, municipality, technician)
        }
    }
}

@Composable
private fun FilterSelects(
    city: String?,
    municipality: String?,
    technician: TechnicianChoice,
    page: PlanningPage?,
    technicians: List<Technician>,
    modifier: Modifier,
    onChange: (String?, String?, TechnicianChoice) -> Unit,
) {
    val allCities = stringResource(Res.string.planning_filter_all_cities)
    val all = stringResource(Res.string.planning_filter_all)
    FireBookSelectField(
        label = stringResource(Res.string.planning_filter_city),
        selected = city,
        options = listOf<String?>(null) + page?.cities.orEmpty(),
        optionLabel = { it ?: allCities },
        onSelect = { onChange(it, municipality, technician) },
        placeholder = allCities,
        height = 56.dp,
        modifier = modifier,
    )
    FireBookSelectField(
        label = stringResource(Res.string.planning_filter_municipality),
        selected = municipality,
        options = listOf<String?>(null) + page?.municipalities.orEmpty(),
        optionLabel = { it ?: all },
        onSelect = { onChange(city, it, technician) },
        placeholder = all,
        height = 56.dp,
        modifier = modifier,
    )
    FireBookSelectField(
        label = stringResource(Res.string.planning_filter_technician),
        selected = technician,
        options = listOf(TechnicianChoice.Any, TechnicianChoice.None) + technicians.map { TechnicianChoice.Is(it.id) },
        optionLabel = { technicianLabel(it, technicians) },
        onSelect = { onChange(city, municipality, it) },
        placeholder = all,
        height = 56.dp,
        modifier = modifier,
    )
}

/** The filters on phones: chosen in a bottom sheet, applied with "Aplicar". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FiltersSheet(
    filter: PlanningFilter,
    page: PlanningPage?,
    technicians: List<Technician>,
    onDismiss: () -> Unit,
    onApply: (String?, String?, TechnicianChoice) -> Unit,
) {
    var city by remember { mutableStateOf(filter.city) }
    var municipality by remember { mutableStateOf(filter.municipality) }
    var technician by remember { mutableStateOf(filter.technician) }
    val count = listOf(city != null, municipality != null, technician != TechnicianChoice.Any).count { it }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.planning_filters), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = { city = null; municipality = null; technician = TechnicianChoice.Any }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.planning_clear), style = MaterialTheme.typography.labelLarge)
                }
            }
            FilterSelects(city, municipality, technician, page, technicians, Modifier.fillMaxWidth()) { c, m, t ->
                city = c
                municipality = m
                technician = t
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                SecondaryButton(stringResource(Res.string.action_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                PrimaryButton(
                    if (count > 0) stringResource(Res.string.planning_apply_count, count) else stringResource(Res.string.planning_apply),
                    onClick = { onApply(city, municipality, technician) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Body(
    uiState: PlanningUiState,
    query: PlanningQuery,
    wide: Boolean,
    onOpenInstallation: (String) -> Unit,
    onRetry: () -> Unit,
    onClearFilters: () -> Unit,
) {
    when (uiState) {
        PlanningUiState.Loading -> Card { repeat(4) { Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.5f)); SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.8f)) } } }
        is PlanningUiState.Error -> LoadErrorState(
            icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            title = stringResource(Res.string.planning_error_load),
            message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            retryText = stringResource(Res.string.action_retry),
            onRetry = onRetry,
        )
        is PlanningUiState.Content -> {
            val items = uiState.page.items
            val count = items.size
            Text(
                stringResource(if (count == 1) Res.string.planning_count_one else Res.string.planning_count_other, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            val filtered = query.filter.count > 0 || query.filter.query.isNotBlank()
            when {
                items.isEmpty() && filtered -> Message(
                    FireBookIcons.Search,
                    stringResource(Res.string.planning_no_results),
                    stringResource(Res.string.planning_no_results_hint),
                    stringResource(Res.string.planning_clear_filters) to onClearFilters,
                )
                items.isEmpty() -> Message(
                    FireBookIcons.Calendar,
                    when (query.view) {
                        PlanningView.MONTH -> stringResource(Res.string.planning_empty_month, monthOfYear(query.month))
                        PlanningView.OVERDUE -> stringResource(Res.string.planning_empty_overdue)
                        PlanningView.UNSCHEDULED -> stringResource(Res.string.planning_empty_unscheduled)
                    },
                )
                wide -> Card {
                    TableHeader()
                    LazyColumn { items(items, key = { it.installationId }) { TableRow(it, query.currentMonth) { onOpenInstallation(it.installationId) } } }
                }
                else -> Card {
                    LazyColumn {
                        items(items, key = { it.installationId }) { entry ->
                            ListRow(entry, query.currentMonth, divider = entry != items.last()) { onOpenInstallation(entry.installationId) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large),
        content = content,
    )
}

@Composable
private fun ColumnScope.Message(icon: androidx.compose.ui.graphics.vector.ImageVector, message: String, hint: String? = null, action: Pair<String, () -> Unit>? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        action?.let { (label, onClick) -> TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(label, style = MaterialTheme.typography.labelLarge) } }
    }
}

@Composable
private fun dueText(entry: PlanningEntry): String = entry.nextMaintenance.month?.let { monthOfYear(it, capitalized = true) } ?: "—"

@Composable
private fun technicianText(entry: PlanningEntry): String = entry.technician?.name ?: stringResource(Res.string.planning_no_technician)

@Composable
private fun extinguishersText(count: Int): String =
    stringResource(if (count == 1) Res.string.planning_extinguishers_one else Res.string.planning_extinguishers_other, count)

@Composable
private fun Tags(entry: PlanningEntry, currentMonth: CalendarMonth, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MaintenanceStatusTag(entry.nextMaintenance, currentMonth)
        entry.visitStatus?.let { VisitTag(it) }
        if (entry.customerStatus == CustomerStatus.BLOCKED) CustomerStatusChip(entry.customerStatus)
    }
}

/** The latest visit this month: being carried out, awaiting validation, or validated (REQUIREMENTS section 5.3). */
@Composable
private fun VisitTag(status: PlanningVisitStatus) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        PlanningVisitStatus.IN_PROGRESS -> IconChip(stringResource(Res.string.visit_in_progress), FireBookIcons.Clock, colors.tertiaryContainer, colors.onTertiaryContainer)
        PlanningVisitStatus.AWAITING_VALIDATION -> IconChip(stringResource(Res.string.visit_awaiting_validation), FireBookIcons.Clock, colors.tertiaryContainer, colors.onTertiaryContainer)
        PlanningVisitStatus.VALIDATED -> IconChip(stringResource(Res.string.visit_validated), FireBookIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
    }
}

/** An installation on phones: customer, installation, place, due month and last maintenance, technician and extinguishers, tags. */
@Composable
private fun ListRow(entry: PlanningEntry, currentMonth: CalendarMonth, divider: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(entry.customerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Secondary(listOfNotNull(entry.installationName, placeText(entry)).joinToString(" · "))
                Secondary(listOfNotNull(dueText(entry), entry.lastMaintenanceOn?.let { stringResource(Res.string.planning_last_short, it.format()) }).joinToString(" · "))
                Secondary("${technicianText(entry)} · ${extinguishersText(entry.activeExtinguishers)}")
                Tags(entry, currentMonth, Modifier.padding(top = 4.dp))
            }
            Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        if (divider) HorizontalDivider(color = colors.outlineVariant)
    }
}

private fun placeText(entry: PlanningEntry): String? = listOfNotNull(entry.city, entry.municipality).joinToString(" · ").ifBlank { null }

@Composable
private fun Secondary(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TableHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderCell(stringResource(Res.string.planning_column_customer), CUSTOMER)
        HeaderCell(stringResource(Res.string.planning_column_city), CITY)
        HeaderCell(stringResource(Res.string.planning_column_month), MONTH)
        HeaderCell(stringResource(Res.string.planning_column_last), LAST)
        HeaderCell(stringResource(Res.string.planning_column_technician), TECHNICIAN)
        HeaderCell(stringResource(Res.string.planning_column_extinguishers), EXTINGUISHERS)
        HeaderCell(stringResource(Res.string.planning_column_status), STATUS)
        Box(modifier = Modifier.width(20.dp))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun TableRow(entry: PlanningEntry, currentMonth: CalendarMonth, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    @Composable
    fun RowScope.Cell(text: String, weight: Float) =
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(weight))
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(CUSTOMER)) {
                Text(entry.customerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(entry.installationName, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Cell(placeText(entry) ?: "—", CITY)
            Cell(dueText(entry), MONTH)
            Cell(entry.lastMaintenanceOn?.format() ?: "—", LAST)
            Cell(technicianText(entry), TECHNICIAN)
            Cell(entry.activeExtinguishers.toString(), EXTINGUISHERS)
            Tags(entry, currentMonth, Modifier.weight(STATUS))
            Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

private const val CUSTOMER = 2.4f
private const val CITY = 1.4f
private const val MONTH = 1.2f
private const val LAST = 1.1f
private const val TECHNICIAN = 1.2f
private const val EXTINGUISHERS = 0.8f
private const val STATUS = 1.7f
