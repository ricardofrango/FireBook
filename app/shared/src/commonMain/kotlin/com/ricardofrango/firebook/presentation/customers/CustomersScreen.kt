package com.ricardofrango.firebook.presentation.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.CustomerSummary
import com.ricardofrango.firebook.presentation.common.CustomerStatusChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.installationCount
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.InitialsAvatar
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_number
import firebook.app.shared.generated.resources.customer_number_tax
import firebook.app.shared.generated.resources.customers_all_statuses
import firebook.app.shared.generated.resources.customers_column_city
import firebook.app.shared.generated.resources.customers_column_customer
import firebook.app.shared.generated.resources.customers_column_number
import firebook.app.shared.generated.resources.customers_column_status
import firebook.app.shared.generated.resources.customers_empty
import firebook.app.shared.generated.resources.customers_error_load
import firebook.app.shared.generated.resources.customers_new
import firebook.app.shared.generated.resources.customers_no_results
import firebook.app.shared.generated.resources.customers_no_results_hint
import firebook.app.shared.generated.resources.customers_no_results_status
import firebook.app.shared.generated.resources.customers_search_hint
import firebook.app.shared.generated.resources.customers_status_filter
import firebook.app.shared.generated.resources.customers_title
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.users_clear_search
import firebook.app.shared.generated.resources.users_search
import org.jetbrains.compose.resources.stringResource

/**
 * "Clientes": the customer list with search and a status filter. [canEdit] shows "Novo cliente" (administrators,
 * coordinators, administrative staff); maintenance technicians only look customers up.
 */
@Composable
fun CustomersScreen(viewModel: CustomersViewModel, canEdit: Boolean, onOpen: (CustomerSummary) -> Unit, onCreate: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    CustomersContent(
        uiState = uiState,
        filter = filter,
        canEdit = canEdit,
        onQueryChanged = viewModel::onQueryChanged,
        onStatusChanged = viewModel::onStatusChanged,
        onClearFilter = viewModel::clearFilter,
        onRetry = { viewModel.refresh() },
        onOpen = onOpen,
        onCreate = onCreate,
    )
}

@Composable
fun CustomersContent(
    uiState: CustomersUiState,
    filter: CustomersFilter,
    canEdit: Boolean,
    onQueryChanged: (String) -> Unit,
    onStatusChanged: (CustomerStatus?) -> Unit,
    onClearFilter: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (CustomerSummary) -> Unit,
    onCreate: () -> Unit,
) {
    val wide = LocalWideLayout.current
    if (wide) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 48.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Title(wide = true, modifier = Modifier.weight(1f))
                if (canEdit) PrimaryButton(stringResource(Res.string.customers_new), onClick = onCreate, modifier = Modifier.widthIn(min = 200.dp))
            }
            if (uiState !is CustomersUiState.Error) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SearchField(filter.query, onQueryChanged, Modifier.width(360.dp))
                    StatusFilter(filter.status, onStatusChanged, Modifier.width(280.dp))
                }
            }
            Body(uiState, filter, onRetry, onClearFilter, onOpen, wide = true)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                    Title(wide = false)
                }
                Column(modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState !is CustomersUiState.Error) {
                        SearchField(filter.query, onQueryChanged, Modifier.fillMaxWidth())
                        StatusFilter(filter.status, onStatusChanged, Modifier.fillMaxWidth())
                    }
                    Body(uiState, filter, onRetry, onClearFilter, onOpen, wide = false)
                }
            }
            if (canEdit) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    icon = { Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text(stringResource(Res.string.customers_new), style = MaterialTheme.typography.titleMedium) },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                )
            }
        }
    }
}

@Composable
private fun Title(wide: Boolean, modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.customers_title),
        style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun SearchField(query: String, onQueryChanged: (String) -> Unit, modifier: Modifier) {
    FireBookTextField(
        value = query,
        onValueChange = onQueryChanged,
        label = stringResource(Res.string.users_search),
        placeholder = stringResource(Res.string.customers_search_hint),
        leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        minHeight = 56.dp,
        modifier = modifier,
    )
}

@Composable
private fun StatusFilter(status: CustomerStatus?, onStatusChanged: (CustomerStatus?) -> Unit, modifier: Modifier) {
    val all = stringResource(Res.string.customers_all_statuses)
    FireBookSelectField(
        label = stringResource(Res.string.customers_status_filter),
        selected = status,
        options = listOf<CustomerStatus?>(null) + CustomerStatus.entries,
        optionLabel = { it?.let { option -> stringResource(option.label()) } ?: all },
        onSelect = onStatusChanged,
        placeholder = all,
        height = 56.dp,
        modifier = modifier,
    )
}

@Composable
private fun ColumnScope.Body(
    uiState: CustomersUiState,
    filter: CustomersFilter,
    onRetry: () -> Unit,
    onClearFilter: () -> Unit,
    onOpen: (CustomerSummary) -> Unit,
    wide: Boolean,
) {
    when (uiState) {
        CustomersUiState.Loading -> if (wide) TableCard { repeat(4) { SkeletonTableRow() } } else repeat(3) { SkeletonListRow() }
        is CustomersUiState.Error -> LoadErrorState(
            icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            title = stringResource(Res.string.customers_error_load),
            message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            retryText = stringResource(Res.string.action_retry),
            onRetry = onRetry,
            modifier = if (wide) Modifier else Modifier.padding(top = 48.dp),
        )
        is CustomersUiState.Content -> when {
            uiState.customers.isEmpty() && !uiState.filtered -> Message(FireBookIcons.Building, stringResource(Res.string.customers_empty))
            uiState.customers.isEmpty() -> Message(
                FireBookIcons.Search,
                if (filter.query.isBlank()) stringResource(Res.string.customers_no_results_status) else stringResource(Res.string.customers_no_results, filter.query.trim()),
                hint = stringResource(Res.string.customers_no_results_hint),
                action = stringResource(Res.string.users_clear_search) to onClearFilter,
            )
            wide -> TableCard {
                LazyColumn { items(uiState.customers, key = { it.id }) { customer -> CustomerTableRow(customer) { onOpen(customer) } } }
            }
            // Bottom padding keeps the last row clear of the "Novo cliente" button
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                items(uiState.customers, key = { it.id }) { customer -> CustomerListRow(customer) { onOpen(customer) } }
            }
        }
    }
}

@Composable
private fun numberLine(customer: CustomerSummary): String =
    if (customer.taxNumber != null) {
        stringResource(Res.string.customer_number_tax, customer.number, customer.taxNumber)
    } else {
        stringResource(Res.string.customer_number, customer.number)
    }

/** A customer on phones: initials, name and status, number and NIF, city and installations. */
@Composable
private fun CustomerListRow(customer: CustomerSummary, onClick: () -> Unit) {
    val active = customer.status != CustomerStatus.INACTIVE
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InitialsAvatar(customer.name, modifier = Modifier.alpha(if (active) 1f else 0.6f))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    CustomerStatusChip(customer.status)
                }
                Text(numberLine(customer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(
                    listOfNotNull(customer.city, installationCount(customer.installationCount)).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** A customer on wide screens: name with initials, number, city, and status. */
@Composable
private fun CustomerTableRow(customer: CustomerSummary, onClick: () -> Unit) {
    val active = customer.status != CustomerStatus.INACTIVE
    val textColor = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        TableRow {
            Row(modifier = Modifier.weight(NAME_WEIGHT), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InitialsAvatar(customer.name, size = 36.dp, modifier = Modifier.alpha(if (active) 1f else 0.6f))
                Column {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(installationCount(customer.installationCount), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(customer.number, style = MaterialTheme.typography.bodyLarge, color = textColor, maxLines = 1, modifier = Modifier.weight(NUMBER_WEIGHT))
            Text(customer.city.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(CITY_WEIGHT))
            Box(modifier = Modifier.weight(STATUS_WEIGHT)) { CustomerStatusChip(customer.status) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ColumnScope.TableCard(rows: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HeaderCell(stringResource(Res.string.customers_column_customer), NAME_WEIGHT)
            HeaderCell(stringResource(Res.string.customers_column_number), NUMBER_WEIGHT)
            HeaderCell(stringResource(Res.string.customers_column_city), CITY_WEIGHT)
            HeaderCell(stringResource(Res.string.customers_column_status), STATUS_WEIGHT)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        rows()
    }
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun TableRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun SkeletonTableRow() {
    Column {
        TableRow {
            SkeletonBlock(16.dp, Modifier.weight(NAME_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(NUMBER_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(CITY_WEIGHT))
            SkeletonBlock(24.dp, Modifier.weight(STATUS_WEIGHT))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SkeletonListRow() {
    Column {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(40.dp, Modifier.width(40.dp), shape = CircleShape)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.6f))
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.8f))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ColumnScope.Message(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    hint: String? = null,
    action: Pair<String, () -> Unit>? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        action?.let { (label, onClick) ->
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

private const val NAME_WEIGHT = 2.6f
private const val NUMBER_WEIGHT = 1f
private const val CITY_WEIGHT = 1.4f
private const val STATUS_WEIGHT = 1f

private val previewCustomers = listOf(
    CustomerSummary("1", "1042", "Armazéns Silva & Filhos, Lda.", "501234567", "Maia", CustomerStatus.ACTIVE, 3),
    CustomerSummary("2", "1057", "Padaria Sol Nascente", "509876543", "Lisboa", CustomerStatus.BLOCKED, 1),
    CustomerSummary("3", "1063", "Oficina Vale Verde, Lda.", null, "Porto", CustomerStatus.INACTIVE, 2),
)

@Preview
@Composable
private fun CustomersPreview() {
    FireBookTheme { CustomersContent(CustomersUiState.Content(previewCustomers, false), CustomersFilter(), true, {}, {}, {}, {}, {}, {}) }
}
