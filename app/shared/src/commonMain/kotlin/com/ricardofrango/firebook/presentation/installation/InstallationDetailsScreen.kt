package com.ricardofrango.firebook.presentation.installation

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.formatCoordinates
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.presentation.common.AddressBlock
import com.ricardofrango.firebook.presentation.common.BlockedCustomerNotice
import com.ricardofrango.firebook.presentation.common.InstallationStatusChip
import com.ricardofrango.firebook.presentation.common.isEmpty
import com.ricardofrango.firebook.presentation.common.placeSummary
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.ExtinguisherListRow
import com.ricardofrango.firebook.presentation.common.ExtinguisherTableHeader
import com.ricardofrango.firebook.presentation.common.ExtinguisherTableRow
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.common.MaintenanceStatusTag
import com.ricardofrango.firebook.presentation.common.monthOfYear
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import androidx.compose.foundation.layout.FlowRow
import com.ricardofrango.firebook.presentation.common.monthName
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.EditIconButton
import com.ricardofrango.firebook.presentation.components.DetailRow
import com.ricardofrango.firebook.presentation.components.DetailRows
import com.ricardofrango.firebook.presentation.components.DetailSection
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.NavigationRow
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.components.rememberReportOpening
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_form_contact_name
import firebook.app.shared.generated.resources.customer_form_phone
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.installation_access_instructions
import firebook.app.shared.generated.resources.installation_coordinates
import firebook.app.shared.generated.resources.installation_customer
import firebook.app.shared.generated.resources.installation_edit
import firebook.app.shared.generated.resources.installation_error_load
import firebook.app.shared.generated.resources.installation_error_not_found
import firebook.app.shared.generated.resources.extinguishers_empty
import firebook.app.shared.generated.resources.extinguishers_error_load
import firebook.app.shared.generated.resources.extinguishers_new
import firebook.app.shared.generated.resources.extinguishers_section_count
import firebook.app.shared.generated.resources.extinguishers_open_list
import firebook.app.shared.generated.resources.extinguishers_view_all
import firebook.app.shared.generated.resources.installation_none
import firebook.app.shared.generated.resources.installation_last_maintenance
import firebook.app.shared.generated.resources.installation_next_maintenance
import firebook.app.shared.generated.resources.installation_open_map
import firebook.app.shared.generated.resources.installation_periodicity
import firebook.app.shared.generated.resources.installation_place
import firebook.app.shared.generated.resources.installation_planned_month
import firebook.app.shared.generated.resources.installation_section_access
import firebook.app.shared.generated.resources.installation_section_extinguishers
import firebook.app.shared.generated.resources.installation_section_location
import firebook.app.shared.generated.resources.installation_section_maintenance
import firebook.app.shared.generated.resources.installation_section_site_contact
import firebook.app.shared.generated.resources.installation_section_technical_notes
import firebook.app.shared.generated.resources.installation_undefined
import firebook.app.shared.generated.resources.installation_usual_technician
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import firebook.app.shared.generated.resources.visit_start

/**
 * An installation: its customer, location, access, site contact, maintenance plan, notes, and the first of its
 * extinguishers. [canEdit] shows "Editar instalação"; [canManageExtinguishers] shows "Novo extintor";
 * [canDoMaintenance] shows "Iniciar manutenção" on active installations.
 */
@Composable
fun InstallationDetailsScreen(
    viewModel: InstallationDetailsViewModel,
    canEdit: Boolean,
    canManageExtinguishers: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenCustomer: (customerId: String) -> Unit,
    onOpenExtinguishers: () -> Unit,
    onOpenExtinguisher: (extinguisherId: String) -> Unit,
    onCreateExtinguisher: () -> Unit,
    canDoMaintenance: Boolean = false,
    onStartMaintenance: () -> Unit = {},
    onOpenReports: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val extinguishers by viewModel.extinguishers.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val reportState by viewModel.reportOpening.state.collectAsStateWithLifecycle()
    val openReport = rememberReportOpening(viewModel.reportOpening)
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    val installation = (uiState as? InstallationDetailsUiState.Content)?.installation
    val wide = LocalWideLayout.current
    val showStart = canDoMaintenance && installation?.status == InstallationStatus.ACTIVE
    // Above the system navigation bar: there is no bottom bar to keep the content clear of it
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) {
            DetailsTopBar(installation?.name.orEmpty(), stringResource(Res.string.action_back), onBack) {
                if (canEdit && installation != null) EditIconButton(stringResource(Res.string.installation_edit), onEdit)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (wide) BackLink(installation?.customerName.orEmpty(), onBack)
            when (val state = uiState) {
                InstallationDetailsUiState.Loading -> repeat(3) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.3f))
                        SkeletonBlock(18.dp, Modifier.fillMaxWidth(0.8f))
                    }
                }
                is InstallationDetailsUiState.Error -> LoadErrorState(
                    icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                    title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.installation_error_not_found else Res.string.installation_error_load),
                    message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                    retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                )
                is InstallationDetailsUiState.Content -> {
                    Details(state.installation, canEdit, wide, onEdit, onOpenCustomer, if (showStart) onStartMaintenance else null)
                    ExtinguishersSection(extinguishers, canManageExtinguishers, wide, onOpenExtinguishers, onOpenExtinguisher, onCreateExtinguisher, onRetry = { viewModel.refresh(quietly = true) })
                    ReportsSection(reports, reportState, onOpen = { openReport(it.visitId, it.fileName) }, onOpenAll = onOpenReports, onRetry = { viewModel.refresh(quietly = true) })
                }
            }
        }
        if (showStart && !wide) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp, vertical = 12.dp)) {
                PrimaryButton(stringResource(Res.string.visit_start), onClick = onStartMaintenance, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ColumnScope.Details(
    installation: Installation,
    canEdit: Boolean,
    wide: Boolean,
    onEdit: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onStartMaintenance: (() -> Unit)?,
) {
    val place = placeSummary(installation.building, installation.block, installation.floor, installation.zone)
    val blocked = installation.customerStatus == CustomerStatus.BLOCKED
    val statusLine: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InstallationStatusChip(installation.status)
            if (place.isNotBlank()) Text(place, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (wide) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(installation.name, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
                statusLine(Modifier.padding(top = 6.dp))
            }
            if (canEdit) EditIconButton(stringResource(Res.string.installation_edit), onEdit)
            onStartMaintenance?.let { PrimaryButton(stringResource(Res.string.visit_start), onClick = it, modifier = Modifier.widthIn(min = 200.dp)) }
        }
        if (blocked) BlockedCustomerNotice()
        // Maintenance first, on the left: it is what the installation details are mostly opened for
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                MaintenanceSection(installation)
                NotesSection(installation)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                LocationSection(installation, place)
                AccessSection(installation)
                SiteContactSection(installation)
            }
        }
    } else {
        statusLine(Modifier)
        if (blocked) BlockedCustomerNotice()
        DetailSection(stringResource(Res.string.installation_customer)) {
            NavigationRow(installation.customerName, emptyList(), onClick = { onOpenCustomer(installation.customerId) }, divider = false)
        }
        LocationSection(installation, place)
        AccessSection(installation)
        SiteContactSection(installation)
        MaintenanceSection(installation)
        NotesSection(installation)
    }
}

/** "Extintores (12)": the first extinguishers, "Ver todos", and "Novo extintor". */
@Composable
private fun ExtinguishersSection(
    state: InstallationExtinguishers,
    canCreate: Boolean,
    wide: Boolean,
    onOpenAll: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onRetry: () -> Unit,
) {
    val count = (state as? InstallationExtinguishers.Loaded)?.count
    DetailSection(
        title = if (count != null) stringResource(Res.string.extinguishers_section_count, count) else stringResource(Res.string.installation_section_extinguishers),
        modifier = Modifier.padding(bottom = 16.dp),
        action = if (canCreate) {
            {
                TextButton(onClick = onCreate, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(Res.string.extinguishers_new), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
        } else {
            null
        },
    ) {
        when (state) {
            InstallationExtinguishers.Loading -> Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.3f))
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.7f))
            }
            is InstallationExtinguishers.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.extinguishers_error_load),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 16.dp),
                )
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_retry), style = MaterialTheme.typography.labelLarge) }
            }
            is InstallationExtinguishers.Loaded -> if (state.first.isEmpty()) {
                Text(
                    stringResource(Res.string.extinguishers_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                // The rows go edge to edge in the card, like the lists
                Column(modifier = Modifier.bleedHorizontally(if (wide) 20.dp else 16.dp)) {
                    if (wide) {
                        ExtinguisherTableHeader(compact = true)
                        state.first.forEach { ExtinguisherTableRow(it, compact = true) { onOpen(it.id) } }
                    } else {
                        state.first.forEach { ExtinguisherListRow(it, onClick = { onOpen(it.id) }) }
                    }
                }
                TextButton(onClick = onOpenAll, modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp)) {
                    Text(
                        if (state.hasMore) stringResource(Res.string.extinguishers_view_all, state.count) else stringResource(Res.string.extinguishers_open_list),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Icon(FireBookIcons.ChevronRight, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LocationSection(installation: Installation, place: String) {
    val uriHandler = LocalUriHandler.current
    DetailSection(stringResource(Res.string.installation_section_location)) {
        val hasAddress = !installation.address.isEmpty()
        val hasCoordinates = installation.latitude != null && installation.longitude != null
        if (hasAddress) {
            AddressBlock(installation.address)
            if (place.isNotBlank() || hasCoordinates) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (place.isNotBlank()) DetailRow(stringResource(Res.string.installation_place), place, divider = hasCoordinates)
        if (installation.latitude != null && installation.longitude != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    DetailRow(stringResource(Res.string.installation_coordinates), formatCoordinates(installation.latitude, installation.longitude), divider = false)
                }
                TextButton(
                    onClick = { uriHandler.openUri("https://www.google.com/maps/search/?api=1&query=${installation.latitude},${installation.longitude}") },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(Res.string.installation_open_map), style = MaterialTheme.typography.labelLarge) }
            }
        }
        if (!hasAddress && place.isBlank() && !hasCoordinates) DetailRow(null, "—", divider = false)
    }
}

@Composable
private fun AccessSection(installation: Installation) {
    val instructions = installation.accessInstructions ?: return
    DetailSection(stringResource(Res.string.installation_section_access)) {
        DetailRow(stringResource(Res.string.installation_access_instructions), instructions, divider = false)
    }
}

@Composable
private fun SiteContactSection(installation: Installation) {
    if (installation.siteContactName == null && installation.siteContactPhone == null) return
    val uriHandler = LocalUriHandler.current
    DetailSection(stringResource(Res.string.installation_section_site_contact)) {
        installation.siteContactName?.let { DetailRow(stringResource(Res.string.customer_form_contact_name), it, divider = installation.siteContactPhone != null) }
        installation.siteContactPhone?.let { phone ->
            DetailRow(stringResource(Res.string.customer_form_phone), phone, divider = false) { uriHandler.openUri("tel:" + phone.filterNot { it.isWhitespace() }) }
        }
    }
}

@Composable
private fun MaintenanceSection(installation: Installation) {
    DetailSection(stringResource(Res.string.installation_section_maintenance)) {
        DetailRow(stringResource(Res.string.installation_periodicity), stringResource(installation.periodicity.label()))
        DetailRow(
            stringResource(Res.string.installation_planned_month),
            installation.plannedMonth?.let { stringResource(monthName(it)).replaceFirstChar { c -> c.uppercase() } } ?: stringResource(Res.string.installation_undefined),
        )
        DetailRow(stringResource(Res.string.installation_last_maintenance), installation.lastMaintenanceOn?.format() ?: "—")
        installation.nextMaintenance?.let { next ->
            // The month and where it stands: "setembro de 2027" with "Prevista", "Em atraso há 2 meses"…
            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 10.dp)) {
                Text(stringResource(Res.string.installation_next_maintenance), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    next.month?.let { Text(monthOfYear(it), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
                    MaintenanceStatusTag(next, CalendarMonth.of(CalendarDate.today()))
                }
            }
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        DetailRow(stringResource(Res.string.installation_usual_technician), installation.usualTechnician?.name ?: stringResource(Res.string.installation_none), divider = false)
    }
}

@Composable
private fun NotesSection(installation: Installation) {
    val notes = installation.technicalNotes ?: return
    DetailSection(stringResource(Res.string.installation_section_technical_notes)) { DetailRow(null, notes, divider = false) }
}

/** Widens the content by [amount] on each side, over its parent's padding (rows that reach the card's edges). */
private fun Modifier.bleedHorizontally(amount: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val extra = amount.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
}
