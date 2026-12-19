package com.ricardofrango.firebook.presentation.extinguisher

import androidx.compose.runtime.saveable.rememberSaveable
import com.ricardofrango.firebook.photos.rememberPhotoPicker
import com.ricardofrango.firebook.extinguishers.PhotoKind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.presentation.common.DueChip
import com.ricardofrango.firebook.presentation.common.ExtinguisherStatusChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.agentText
import com.ricardofrango.firebook.presentation.common.capacityText
import com.ricardofrango.firebook.presentation.common.formatDate
import com.ricardofrango.firebook.presentation.common.formatDecimal
import com.ricardofrango.firebook.presentation.common.placeSummary
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.EditIconButton
import com.ricardofrango.firebook.presentation.components.DetailRow
import com.ricardofrango.firebook.presentation.components.DetailRows
import com.ricardofrango.firebook.presentation.components.DetailSection
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryItem
import com.ricardofrango.firebook.presentation.components.ReportOpenError
import com.ricardofrango.firebook.presentation.components.ReportOpenState
import com.ricardofrango.firebook.presentation.components.rememberReportOpening
import com.ricardofrango.firebook.presentation.components.reportFileName
import firebook.app.shared.generated.resources.report_number
import androidx.compose.material3.CircularProgressIndicator
import com.ricardofrango.firebook.presentation.visit.VisitStatusChip
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.NavigationRow
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_audit
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_action_reactivate
import firebook.app.shared.generated.resources.extinguisher_action_remove
import firebook.app.shared.generated.resources.extinguisher_action_replace
import firebook.app.shared.generated.resources.extinguisher_action_scrap
import firebook.app.shared.generated.resources.extinguisher_action_transfer
import firebook.app.shared.generated.resources.extinguisher_agent
import firebook.app.shared.generated.resources.extinguisher_brand
import firebook.app.shared.generated.resources.extinguisher_capacity
import firebook.app.shared.generated.resources.extinguisher_destination
import firebook.app.shared.generated.resources.extinguisher_edit
import firebook.app.shared.generated.resources.extinguisher_error_load
import firebook.app.shared.generated.resources.extinguisher_error_not_found
import firebook.app.shared.generated.resources.extinguisher_expected_weight
import firebook.app.shared.generated.resources.extinguisher_form_installation
import firebook.app.shared.generated.resources.extinguisher_history_placeholder
import firebook.app.shared.generated.resources.extinguisher_history_empty
import firebook.app.shared.generated.resources.extinguisher_history_error
import firebook.app.shared.generated.resources.extinguisher_history_pressure
import firebook.app.shared.generated.resources.extinguisher_history_weight
import firebook.app.shared.generated.resources.extinguisher_history_batch
import firebook.app.shared.generated.resources.extinguisher_history_corrected
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.visit_summary_reason_recorded
import firebook.app.shared.generated.resources.extinguisher_in_service_on
import firebook.app.shared.generated.resources.extinguisher_last_charge
import firebook.app.shared.generated.resources.extinguisher_last_hydraulic_test
import firebook.app.shared.generated.resources.extinguisher_location_detail
import firebook.app.shared.generated.resources.extinguisher_manufactured_on
import firebook.app.shared.generated.resources.extinguisher_more_actions
import firebook.app.shared.generated.resources.extinguisher_no_reason
import firebook.app.shared.generated.resources.extinguisher_nominal_charge
import firebook.app.shared.generated.resources.extinguisher_number_label
import firebook.app.shared.generated.resources.extinguisher_pressure
import firebook.app.shared.generated.resources.extinguisher_reason
import firebook.app.shared.generated.resources.extinguisher_registered_by
import firebook.app.shared.generated.resources.extinguisher_registry_number
import firebook.app.shared.generated.resources.extinguisher_removed_on
import firebook.app.shared.generated.resources.extinguisher_removed_reason
import firebook.app.shared.generated.resources.extinguisher_replaced_by
import firebook.app.shared.generated.resources.extinguisher_replaces
import firebook.app.shared.generated.resources.extinguisher_scrapped_on
import firebook.app.shared.generated.resources.extinguisher_scrapped_reason
import firebook.app.shared.generated.resources.extinguisher_section_characteristics
import firebook.app.shared.generated.resources.extinguisher_section_dates
import firebook.app.shared.generated.resources.extinguisher_section_history
import firebook.app.shared.generated.resources.extinguisher_section_identification
import firebook.app.shared.generated.resources.extinguisher_section_location
import firebook.app.shared.generated.resources.extinguisher_section_notes
import firebook.app.shared.generated.resources.extinguisher_section_replacement
import firebook.app.shared.generated.resources.extinguisher_section_transfer
import firebook.app.shared.generated.resources.extinguisher_serial_number
import firebook.app.shared.generated.resources.extinguisher_tare
import firebook.app.shared.generated.resources.extinguisher_title
import firebook.app.shared.generated.resources.extinguisher_transferred_to
import firebook.app.shared.generated.resources.installation_place
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What "Mais ações" offers for an extinguisher in [this] status (see the design). Scrapped and replaced: nothing. */
internal fun ExtinguisherStatus.actions(): List<StatusAction> = when (this) {
    ExtinguisherStatus.ACTIVE -> listOf(StatusAction.REMOVE, StatusAction.REPLACE, StatusAction.TRANSFER, StatusAction.SCRAP)
    ExtinguisherStatus.REMOVED -> listOf(StatusAction.REACTIVATE, StatusAction.TRANSFER, StatusAction.SCRAP)
    ExtinguisherStatus.REPLACED, ExtinguisherStatus.SCRAPPED, ExtinguisherStatus.TRANSFERRED -> emptyList()
}

internal enum class StatusAction(val label: StringResource, val icon: ImageVector) {
    REMOVE(Res.string.extinguisher_action_remove, FireBookIcons.Pause),
    REACTIVATE(Res.string.extinguisher_action_reactivate, FireBookIcons.Check),
    REPLACE(Res.string.extinguisher_action_replace, FireBookIcons.Swap),
    TRANSFER(Res.string.extinguisher_action_transfer, FireBookIcons.ArrowRight),
    SCRAP(Res.string.extinguisher_action_scrap, FireBookIcons.Close),
}

/**
 * An extinguisher: its photos, identification, characteristics, dates with when they are next due, location,
 * replacement, notes, and its latest registry change. [canEdit] shows "Editar extintor", "Mais ações", and adding,
 * replacing, and deleting photos (administrators and coordinators).
 */
@Composable
fun ExtinguisherDetailsScreen(
    viewModel: ExtinguisherDetailsViewModel,
    canEdit: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenInstallation: (installationId: String) -> Unit,
    onOpenExtinguisher: (extinguisherId: String) -> Unit,
    onCreateReplacement: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    val viewer by viewModel.viewer.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val reportState by viewModel.reportOpening.state.collectAsStateWithLifecycle()
    val openReport = rememberReportOpening(viewModel.reportOpening)
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    // The slot a photo is being picked for; kept if Android stops the app while the camera is open
    var pickingFor by rememberSaveable { mutableStateOf<PhotoKind?>(null) }
    var addSheetFor by remember { mutableStateOf<PhotoKind?>(null) }
    val picker = rememberPhotoPicker { image ->
        val kind = pickingFor ?: return@rememberPhotoPicker
        pickingFor = null
        if (image == null) viewModel.onPhotoUnreadable(kind) else viewModel.uploadPhoto(kind, image)
    }
    val addPhoto: (PhotoKind) -> Unit = { kind ->
        if (picker.canTakePhoto) {
            addSheetFor = kind
        } else {
            pickingFor = kind
            picker.choosePhoto()
        }
    }
    val extinguisher = (uiState as? ExtinguisherDetailsUiState.Content)?.extinguisher
    val actions = extinguisher?.status?.actions().orEmpty().takeIf { canEdit }.orEmpty()
    val onAction: (StatusAction) -> Unit = { action ->
        when (action) {
            StatusAction.REMOVE -> viewModel.openRemove()
            StatusAction.REACTIVATE -> viewModel.openReactivate()
            StatusAction.REPLACE -> viewModel.openReplace()
            StatusAction.TRANSFER -> viewModel.openTransfer()
            StatusAction.SCRAP -> viewModel.openScrap()
        }
    }
    val wide = LocalWideLayout.current
    var showActions by remember { mutableStateOf(false) }

    val showFab = !wide && extinguisher != null && actions.isNotEmpty()
    // Above the system navigation bar, the floating button included: there is no bottom bar to keep them clear of it
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!wide) {
                DetailsTopBar(extinguisher?.let { stringResource(Res.string.extinguisher_title, it.number) }.orEmpty(), stringResource(Res.string.action_back), onBack) {
                    if (canEdit && extinguisher != null) EditIconButton(stringResource(Res.string.extinguisher_edit), onEdit)
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
                verticalArrangement = Arrangement.spacedBy(if (wide) 20.dp else 16.dp),
            ) {
                if (wide) BackLink(extinguisher?.installation?.name.orEmpty(), onBack)
                when (val state = uiState) {
                    ExtinguisherDetailsUiState.Loading -> repeat(3) {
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
                    is ExtinguisherDetailsUiState.Error -> LoadErrorState(
                        icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                        title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.extinguisher_error_not_found else Res.string.extinguisher_error_load),
                        message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                        retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                        onRetry = { viewModel.refresh() },
                        modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                    )
                    is ExtinguisherDetailsUiState.Content -> Details(
                        extinguisher = state.extinguisher,
                        wide = wide,
                        history = history,
                        onRetryHistory = viewModel::loadHistory,
                        reportState = reportState,
                        onOpenReport = openReport,
                        headerActions = {
                            if (canEdit) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (actions.isNotEmpty()) {
                                        Box {
                                            SecondaryButton(stringResource(Res.string.extinguisher_more_actions), onClick = { showActions = true }, modifier = Modifier.widthIn(min = 160.dp))
                                            DropdownMenu(expanded = showActions && wide, onDismissRequest = { showActions = false }, containerColor = MaterialTheme.colorScheme.surface) {
                                                actions.forEach { action ->
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(action.label), style = MaterialTheme.typography.bodyLarge) },
                                                        leadingIcon = { ActionIcon(action) },
                                                        onClick = {
                                                            showActions = false
                                                            onAction(action)
                                                        },
                                                        modifier = Modifier.heightIn(min = 48.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    EditIconButton(stringResource(Res.string.extinguisher_edit), onEdit)
                                }
                            }
                        },
                        photos = {
                            PhotosSection(photos, canEdit, onAdd = addPhoto, onOpen = viewModel::openPhoto, onRetry = viewModel::retryPhoto)
                        },
                        onOpenInstallation = onOpenInstallation,
                        onOpenExtinguisher = onOpenExtinguisher,
                    )
                }
                // Keeps the last details clear of the "Mais ações" button
                if (showFab) Spacer(Modifier.height(72.dp))
            }
        }
        if (showFab) {
            ExtendedFloatingActionButton(
                onClick = { showActions = true },
                icon = { Icon(FireBookIcons.More, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { Text(stringResource(Res.string.extinguisher_more_actions), style = MaterialTheme.typography.titleMedium) },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }

    if (!wide && showActions && extinguisher != null) ActionsSheet(extinguisher, actions, onDismiss = { showActions = false }) { action ->
        showActions = false
        onAction(action)
    }
    addSheetFor?.let { kind ->
        AddPhotoSheet(
            kind = kind,
            onTakePhoto = {
                addSheetFor = null
                pickingFor = kind
                picker.takePhoto()
            },
            onChoosePhoto = {
                addSheetFor = null
                pickingFor = kind
                picker.choosePhoto()
            },
            onDismiss = { addSheetFor = null },
        )
    }
    val openPhoto = viewer
    val shownPhoto = openPhoto?.let { photos[it.kind] as? PhotoSlot.Shown }
    if (openPhoto != null && shownPhoto != null && extinguisher != null) {
        PhotoViewerDialog(
            viewer = openPhoto,
            slot = shownPhoto,
            extinguisherNumber = extinguisher.number,
            canEdit = canEdit,
            onClose = viewModel::closePhoto,
            onReplace = {
                viewModel.closePhoto()
                addPhoto(openPhoto.kind)
            },
            onAskDelete = viewModel::askDeletePhoto,
            onCancelDelete = viewModel::cancelDeletePhoto,
            onDelete = viewModel::deletePhoto,
        )
    }
    val open = dialog
    if (open != null && extinguisher != null) {
        StatusDialogHost(
            dialog = open,
            extinguisher = extinguisher,
            onDismiss = viewModel::closeDialog,
            onReasonChanged = viewModel::onReasonChanged,
            onQueryChanged = viewModel::onQueryChanged,
            onSelect = viewModel::select,
            onRetry = viewModel::retryLoading,
            onConfirm = viewModel::confirm,
            onCreateReplacement = {
                viewModel.closeDialog()
                onCreateReplacement()
            },
        )
    }
}

@Composable
private fun ActionIcon(action: StatusAction) {
    val tint = if (action == StatusAction.SCRAP) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Icon(action.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
}

/** "Mais ações" on phones: a bottom sheet with the registry changes for the extinguisher's status. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionsSheet(extinguisher: Extinguisher, actions: List<StatusAction>, onDismiss: () -> Unit, onAction: (StatusAction) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                stringResource(Res.string.extinguisher_title, extinguisher.number),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            actions.forEach { action ->
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(action.label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (action == StatusAction.SCRAP) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    leadingContent = { ActionIcon(action) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.heightIn(min = 56.dp).clickable { onAction(action) }.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Details(
    extinguisher: Extinguisher,
    wide: Boolean,
    headerActions: @Composable () -> Unit,
    photos: @Composable () -> Unit,
    history: ExtinguisherHistoryState,
    onRetryHistory: () -> Unit,
    reportState: ReportOpenState,
    onOpenReport: (visitId: String, fileName: String) -> Unit,
    onOpenInstallation: (String) -> Unit,
    onOpenExtinguisher: (String) -> Unit,
) {
    val statusLine: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtinguisherStatusChip(extinguisher.status)
            Text(
                typeLine(extinguisher.agent, extinguisher.agentDescription, extinguisher.capacity, extinguisher.capacityUnit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (wide) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(Res.string.extinguisher_title, extinguisher.number),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                statusLine()
            }
            headerActions()
        }
        StatusSection(extinguisher, onOpenInstallation)
        photos()
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                IdentificationSection(extinguisher)
                CharacteristicsSection(extinguisher, compact = true)
                DatesSection(extinguisher, compact = true)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                LocationSection(extinguisher)
                ReplacementSection(extinguisher, onOpenExtinguisher)
                NotesSection(extinguisher)
                HistorySection(history, onRetryHistory, reportState, onOpenReport)
            }
        }
    } else {
        statusLine()
        DetailSection(stringResource(Res.string.extinguisher_form_installation)) {
            NavigationRow(extinguisher.installation.name, listOf(extinguisher.installation.customerName), onClick = { onOpenInstallation(extinguisher.installation.id) }, divider = false)
        }
        StatusSection(extinguisher, onOpenInstallation)
        photos()
        IdentificationSection(extinguisher)
        CharacteristicsSection(extinguisher, compact = false)
        DatesSection(extinguisher, compact = false)
        LocationSection(extinguisher)
        ReplacementSection(extinguisher, onOpenExtinguisher)
        NotesSection(extinguisher)
        HistorySection(history, onRetryHistory, reportState, onOpenReport)
    }
    Text(
        stringResource(
            Res.string.customer_audit,
            formatDate(extinguisher.audit.createdAt), extinguisher.audit.createdBy.name,
            formatDate(extinguisher.audit.updatedAt), extinguisher.audit.updatedBy.name,
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

/** Why the extinguisher is out of service, and where it was transferred when that was its latest change. */
@Composable
private fun StatusSection(extinguisher: Extinguisher, onOpenInstallation: (String) -> Unit) {
    val status = extinguisher.statusEvent
    when {
        status != null && extinguisher.status == ExtinguisherStatus.REMOVED ->
            DetailSection(stringResource(Res.string.extinguisher_removed_reason)) {
                DetailRow(null, status.reason ?: stringResource(Res.string.extinguisher_no_reason))
                DetailRow(null, stringResource(Res.string.extinguisher_removed_on, formatDate(status.occurredAt)), divider = false)
            }
        status != null && extinguisher.status == ExtinguisherStatus.SCRAPPED ->
            DetailSection(stringResource(Res.string.extinguisher_scrapped_reason)) {
                DetailRows(
                    stringResource(Res.string.extinguisher_reason) to (status.reason ?: stringResource(Res.string.extinguisher_no_reason)),
                    stringResource(Res.string.extinguisher_scrapped_on) to formatDate(status.occurredAt),
                    stringResource(Res.string.extinguisher_registered_by) to status.occurredBy.name,
                )
            }
    }
    val last = extinguisher.lastEvent
    val destination = last?.toInstallation
    if (last?.type == ExtinguisherEventType.TRANSFERRED && destination != null) {
        DetailSection(stringResource(Res.string.extinguisher_section_transfer)) {
            DetailRow(
                stringResource(Res.string.extinguisher_destination),
                stringResource(Res.string.extinguisher_transferred_to, destination.name, formatDate(last.occurredAt)),
                divider = false,
            ) { onOpenInstallation(destination.id) }
        }
    }
}

@Composable
private fun IdentificationSection(extinguisher: Extinguisher) {
    DetailSection(stringResource(Res.string.extinguisher_section_identification)) {
        DetailRows(
            stringResource(Res.string.extinguisher_number_label) to extinguisher.number,
            stringResource(Res.string.extinguisher_registry_number) to extinguisher.registryNumber,
            stringResource(Res.string.extinguisher_serial_number) to extinguisher.serialNumber,
            stringResource(Res.string.extinguisher_brand) to extinguisher.brand,
        )
    }
}

/** Type, capacity, and weights. [compact] joins pressure, tare, and nominal charge in one row, as on wide screens. */
@Composable
private fun CharacteristicsSection(extinguisher: Extinguisher, compact: Boolean) {
    val pressure = extinguisher.pressureBar?.let { "${formatDecimal(it)} bar" }
    val tare = extinguisher.tareKg?.let { "${formatDecimal(it)} kg" }
    val nominal = extinguisher.nominalChargeKg?.let { "${formatDecimal(it)} kg" }
    val expected = extinguisher.expectedWeightKg?.let { "${formatDecimal(it)} kg" }
    DetailSection(stringResource(Res.string.extinguisher_section_characteristics)) {
        val type = stringResource(Res.string.extinguisher_agent) to agentText(extinguisher.agent, extinguisher.agentDescription)
        val capacity = stringResource(Res.string.extinguisher_capacity) to capacityText(extinguisher.capacity, extinguisher.capacityUnit)
        if (compact) {
            val weights = listOf(Res.string.extinguisher_pressure to pressure, Res.string.extinguisher_tare to tare, Res.string.extinguisher_nominal_charge to nominal)
                .filter { it.second != null }
            DetailRows(
                type,
                capacity,
                weights.map { stringResource(it.first) }.joinToString(" · ") to weights.joinToString(" · ") { it.second!! }.ifEmpty { null },
                stringResource(Res.string.extinguisher_expected_weight) to expected,
            )
        } else {
            DetailRows(
                type,
                capacity,
                stringResource(Res.string.extinguisher_pressure) to pressure,
                stringResource(Res.string.extinguisher_tare) to tare,
                stringResource(Res.string.extinguisher_nominal_charge) to nominal,
                stringResource(Res.string.extinguisher_expected_weight) to expected,
            )
        }
    }
}

/** Dates, with how close the next hydraulic test and charge are (only while the extinguisher is in service). */
@Composable
private fun DatesSection(extinguisher: Extinguisher, compact: Boolean) {
    val inService = extinguisher.status == ExtinguisherStatus.ACTIVE || extinguisher.status == ExtinguisherStatus.REMOVED
    DetailSection(stringResource(Res.string.extinguisher_section_dates)) {
        val manufactured = extinguisher.manufacturedOn?.format()
        val entered = extinguisher.inServiceOn?.format()
        if (compact && manufactured != null && entered != null) {
            DetailRow(stringResource(Res.string.extinguisher_manufactured_on) + " · " + stringResource(Res.string.extinguisher_in_service_on), "$manufactured · $entered")
        } else {
            manufactured?.let { DetailRow(stringResource(Res.string.extinguisher_manufactured_on), it) }
            entered?.let { DetailRow(stringResource(Res.string.extinguisher_in_service_on), it) }
        }
        DueRow(stringResource(Res.string.extinguisher_last_hydraulic_test), extinguisher.lastHydraulicTestOn, extinguisher.nextHydraulicTest.takeIf { inService }, divider = true)
        DueRow(stringResource(Res.string.extinguisher_last_charge), extinguisher.lastChargeOn, extinguisher.nextCharge.takeIf { inService }, divider = false)
    }
}

@Composable
private fun DueRow(label: String, last: CalendarDate?, due: Due?, divider: Boolean) {
    Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(last?.format() ?: "—", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        if (due != null) FlowRow { DueChip(due) }
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun LocationSection(extinguisher: Extinguisher) {
    val place = placeSummary(extinguisher.building, extinguisher.block, extinguisher.floor, extinguisher.zone).ifBlank { null }
    if (place == null && extinguisher.locationDetail == null) return
    DetailSection(stringResource(Res.string.extinguisher_section_location)) {
        DetailRows(
            stringResource(Res.string.installation_place) to place,
            stringResource(Res.string.extinguisher_location_detail) to extinguisher.locationDetail,
        )
    }
}

@Composable
private fun ReplacementSection(extinguisher: Extinguisher, onOpenExtinguisher: (String) -> Unit) {
    if (extinguisher.replaces == null && extinguisher.replacedBy == null) return
    DetailSection(stringResource(Res.string.extinguisher_section_replacement)) {
        extinguisher.replaces?.let { DetailRow(null, stringResource(Res.string.extinguisher_replaces, it.number), divider = extinguisher.replacedBy != null) { onOpenExtinguisher(it.id) } }
        extinguisher.replacedBy?.let { DetailRow(null, stringResource(Res.string.extinguisher_replaced_by, it.number), divider = false) { onOpenExtinguisher(it.id) } }
    }
}

@Composable
private fun NotesSection(extinguisher: Extinguisher) {
    val notes = extinguisher.notes ?: return
    DetailSection(stringResource(Res.string.extinguisher_section_notes)) { DetailRow(null, notes, divider = false) }
}

/** The validated visits of the extinguisher, newest first (REQUIREMENTS section 9). Read-only. */
@Composable
private fun HistorySection(history: ExtinguisherHistoryState, onRetry: () -> Unit, reportState: ReportOpenState, onOpenReport: (visitId: String, fileName: String) -> Unit) {
    DetailSection(stringResource(Res.string.extinguisher_section_history)) {
        when (history) {
            ExtinguisherHistoryState.Loading -> SkeletonBlock(56.dp, Modifier.fillMaxWidth())
            is ExtinguisherHistoryState.Error -> Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(stringResource(Res.string.extinguisher_history_error), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinkButton(stringResource(Res.string.action_retry), onClick = onRetry)
            }
            is ExtinguisherHistoryState.Content -> if (history.items.isEmpty()) {
                Placeholder(stringResource(Res.string.extinguisher_history_placeholder))
                Placeholder(stringResource(Res.string.extinguisher_history_empty))
            } else {
                history.items.forEachIndexed { index, item -> HistoryRow(item, divider = index < history.items.lastIndex, reportState, onOpenReport) }
            }
        }
    }
}

@Composable
private fun HistoryRow(item: ExtinguisherHistoryItem, divider: Boolean, reportState: ReportOpenState, onOpenReport: (visitId: String, fileName: String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${item.visitDate.format()} · ${item.installation.name}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            VisitStatusChip(item.status)
        }
        Text(item.technician.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        item.reportNumber?.let { number -> ReportLink(item.visitId, number, reportState, onOpenReport) }
        val measures = listOfNotNull(
            item.record.pressureBar?.let { stringResource(Res.string.extinguisher_history_pressure, formatDecimal(it)) },
            item.record.finalWeightKg?.let { stringResource(Res.string.extinguisher_history_weight, formatDecimal(it)) },
            item.record.powderBatch?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.extinguisher_history_batch, it) },
        )
        if (measures.isNotEmpty()) Text(measures.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (item.record.rejections.isNotEmpty()) Text(stringResource(Res.string.visit_summary_reason_recorded), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        item.corrections.forEach { correction ->
            Text(
                stringResource(Res.string.extinguisher_history_corrected, correction.correctedBy.name, CalendarDate.inPortugal(correction.correctedAt).format(), correction.reason),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** "Relatório PROV 2026/0001" with a PDF icon: opens the report of that visit; a failed try says why, and tapping again retries. */
@Composable
private fun ReportLink(visitId: String, number: String, state: ReportOpenState, onOpen: (visitId: String, fileName: String) -> Unit) {
    val opening = state is ReportOpenState.Opening && state.visitId == visitId
    Row(
        modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = !opening) { onOpen(visitId, reportFileName(number)) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (opening) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(FireBookIcons.Pdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Text(stringResource(Res.string.report_number, number), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    if (state is ReportOpenState.Failed && state.visitId == visitId) ReportOpenError(state.error)
}

@Composable
private fun Placeholder(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 14.dp))
}
