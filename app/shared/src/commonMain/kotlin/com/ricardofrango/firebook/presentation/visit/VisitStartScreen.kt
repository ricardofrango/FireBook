package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailRow
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.domain.PlannedExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.installation_error_not_found
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.visit_error_prepare
import firebook.app.shared.generated.resources.visit_installation_line
import firebook.app.shared.generated.resources.visit_open_contacts
import firebook.app.shared.generated.resources.visit_open_contacts_confirm
import firebook.app.shared.generated.resources.visit_open_date
import firebook.app.shared.generated.resources.visit_open_no_contacts
import firebook.app.shared.generated.resources.visit_open_no_workshop
import firebook.app.shared.generated.resources.visit_open_submit
import firebook.app.shared.generated.resources.visit_open_technician
import firebook.app.shared.generated.resources.visit_open_title
import firebook.app.shared.generated.resources.visit_open_workshop
import firebook.app.shared.generated.resources.visit_prepare_annual
import firebook.app.shared.generated.resources.visit_prepare_annual_last
import firebook.app.shared.generated.resources.visit_prepare_charge_last
import firebook.app.shared.generated.resources.visit_prepare_charges
import firebook.app.shared.generated.resources.visit_prepare_charges_one
import firebook.app.shared.generated.resources.visit_prepare_confirm
import firebook.app.shared.generated.resources.visit_prepare_correct
import firebook.app.shared.generated.resources.visit_prepare_correct_hint
import firebook.app.shared.generated.resources.visit_prepare_hint
import firebook.app.shared.generated.resources.visit_prepare_hydraulic_last
import firebook.app.shared.generated.resources.visit_prepare_hydraulic_tests
import firebook.app.shared.generated.resources.visit_prepare_hydraulic_tests_one
import firebook.app.shared.generated.resources.visit_prepare_never
import firebook.app.shared.generated.resources.visit_prepare_new
import firebook.app.shared.generated.resources.visit_prepare_new_one
import firebook.app.shared.generated.resources.visit_prepare_new_reason
import firebook.app.shared.generated.resources.visit_prepare_title
import firebook.app.shared.generated.resources.visit_prepare_total
import firebook.app.shared.generated.resources.visit_prepare_total_one
import firebook.app.shared.generated.resources.extinguisher_number
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * "Iniciar manutenção": the totals by operation ("Preparar manutenção"), then the workshop and contacts ("Nova
 * manutenção"). [onOpened] goes to the visit once it is open, or at once when one is already in progress.
 * [technicianName] is the signed-in user, who opens the visit.
 */
@Composable
fun VisitStartScreen(viewModel: VisitStartViewModel, technicianName: String?, onBack: () -> Unit, onOpened: (visitId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val opened by viewModel.openedVisitId.collectAsStateWithLifecycle()
    LaunchedEffect(opened) { opened?.let(onOpened) }
    VisitStartContent(
        uiState = uiState,
        technicianName = technicianName,
        actions = VisitStartActions(
            onBack = { if (!viewModel.back()) onBack() },
            onRetry = viewModel::load,
            onToggleGroup = viewModel::toggleGroup,
            onCorrect = viewModel::correct,
            onToggleCharge = viewModel::toggleCharge,
            onToggleHydraulicTest = viewModel::toggleHydraulicTest,
            onConfirm = viewModel::confirmPlan,
            onSelectWorkshop = viewModel::selectWorkshop,
            onToggleContacts = viewModel::toggleContactsConfirmed,
            onOpen = viewModel::open,
        ),
    )
}

class VisitStartActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onToggleGroup: (PlanGroup) -> Unit,
    val onCorrect: () -> Unit,
    val onToggleCharge: (String) -> Unit,
    val onToggleHydraulicTest: (String) -> Unit,
    val onConfirm: () -> Unit,
    val onSelectWorkshop: (String) -> Unit,
    val onToggleContacts: () -> Unit,
    val onOpen: () -> Unit,
)

@Composable
fun VisitStartContent(uiState: VisitStartUiState, technicianName: String?, actions: VisitStartActions) {
    val wide = LocalWideLayout.current
    val content = uiState as? VisitStartUiState.Content
    val title = stringResource(if (content?.step == StartStep.OPEN) Res.string.visit_open_title else Res.string.visit_prepare_title)
    val subtitle = content?.preparation?.installation?.let { stringResource(Res.string.visit_installation_line, it.name, it.customerNumber) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), actions.onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val column = if (wide) Modifier.widthIn(max = 720.dp) else Modifier
            if (wide) {
                BackLink(content?.preparation?.installation?.name.orEmpty(), actions.onBack)
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (uiState) {
                VisitStartUiState.Loading -> Column(modifier = column, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeletonBlock(18.dp, Modifier.fillMaxWidth(0.6f))
                    repeat(4) { SkeletonBlock(56.dp, Modifier.fillMaxWidth()) }
                }
                is VisitStartUiState.Error -> LoadErrorState(
                    icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                    title = stringResource(if (uiState.error == LoadError.NOT_FOUND) Res.string.installation_error_not_found else Res.string.visit_error_prepare),
                    message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                    retryText = if (uiState.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                    onRetry = actions.onRetry,
                    modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                )
                is VisitStartUiState.Content -> Column(modifier = column, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (uiState.step) {
                        StartStep.PREPARE -> Prepare(uiState, actions)
                        StartStep.OPEN -> Open(uiState, technicianName, actions)
                    }
                }
            }
        }
        if (content != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, if (wide) Alignment.End else Alignment.Start),
            ) {
                Footer(content, wide, actions)
            }
        }
    }
}

@Composable
private fun RowScope.Footer(state: VisitStartUiState.Content, wide: Boolean, actions: VisitStartActions) {
    val buttonModifier = if (wide) Modifier.widthIn(min = 180.dp) else Modifier.weight(1f)
    when (state.step) {
        StartStep.PREPARE -> {
            if (!state.correcting && (state.preparation.charges.isNotEmpty() || state.preparation.hydraulicTests.isNotEmpty())) {
                SecondaryButton(stringResource(Res.string.visit_prepare_correct), onClick = actions.onCorrect, modifier = buttonModifier)
            }
            PrimaryButton(stringResource(Res.string.visit_prepare_confirm), onClick = actions.onConfirm, modifier = buttonModifier)
        }
        StartStep.OPEN -> {
            if (wide) SecondaryButton(stringResource(Res.string.action_cancel), onClick = actions.onBack, enabled = !state.opening, modifier = buttonModifier)
            PrimaryButton(
                stringResource(Res.string.visit_open_submit),
                onClick = actions.onOpen,
                enabled = state.workshopId != null,
                loading = state.opening,
                loadingDescription = stringResource(Res.string.loading),
                modifier = buttonModifier,
            )
        }
    }
}

@Composable
private fun ColumnScope.Prepare(state: VisitStartUiState.Content, actions: VisitStartActions) {
    val preparation = state.preparation
    Text(stringResource(Res.string.visit_prepare_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.correcting) HintText(stringResource(Res.string.visit_prepare_correct_hint))
    VisitCard {
        PlanRow(count(preparation.extinguisherCount, Res.string.visit_prepare_total_one, Res.string.visit_prepare_total), expanded = null, onToggle = null)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlanGroupRows(
            title = stringResource(Res.string.visit_prepare_annual, preparation.annualMaintenance.size),
            group = PlanGroup.ANNUAL, state = state, items = preparation.annualMaintenance,
            lastText = Res.string.visit_prepare_annual_last, selected = null, onToggleItem = null, actions = actions,
        )
        PlanGroupRows(
            title = count(preparation.charges.size, Res.string.visit_prepare_charges_one, Res.string.visit_prepare_charges),
            group = PlanGroup.CHARGES, state = state, items = preparation.charges,
            lastText = Res.string.visit_prepare_charge_last, selected = state.charges, onToggleItem = actions.onToggleCharge, actions = actions,
        )
        PlanGroupRows(
            title = count(preparation.hydraulicTests.size, Res.string.visit_prepare_hydraulic_tests_one, Res.string.visit_prepare_hydraulic_tests),
            group = PlanGroup.HYDRAULIC_TESTS, state = state, items = preparation.hydraulicTests,
            lastText = Res.string.visit_prepare_hydraulic_last, selected = state.hydraulicTests, onToggleItem = actions.onToggleHydraulicTest, actions = actions,
        )
        PlanGroupRows(
            title = count(preparation.newForecast.size, Res.string.visit_prepare_new_one, Res.string.visit_prepare_new),
            group = PlanGroup.NEW, state = state, items = preparation.newForecast,
            lastText = null, selected = null, onToggleItem = null, actions = actions, divider = false,
        )
    }
}

/** A total by operation that expands to its extinguishers; while correcting, charges and tests get a checkbox. */
@Composable
private fun PlanGroupRows(
    title: String,
    group: PlanGroup,
    state: VisitStartUiState.Content,
    items: List<PlannedExtinguisher>,
    lastText: StringResource?,
    selected: Set<String>?,
    onToggleItem: ((String) -> Unit)?,
    actions: VisitStartActions,
    divider: Boolean = true,
) {
    val expanded = group in state.expanded && items.isNotEmpty()
    PlanRow(title, expanded = if (items.isEmpty()) null else expanded, onToggle = { actions.onToggleGroup(group) })
    if (expanded) {
        Column(modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)) {
            items.forEach { item ->
                val detail = when {
                    lastText == null -> stringResource(Res.string.visit_prepare_new_reason)
                    item.lastOn == null -> stringResource(Res.string.visit_prepare_never)
                    else -> stringResource(lastText, item.lastOn.monthYear())
                }
                val checkable = state.correcting && selected != null && onToggleItem != null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .then(if (checkable) Modifier.toggleable(value = item.id in selected!!, role = Role.Checkbox) { onToggleItem!!(item.id) } else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (checkable) Checkbox(checked = item.id in selected!!, onCheckedChange = null)
                    Text(stringResource(Res.string.extinguisher_number, item.number), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
        }
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun PlanRow(title: String, expanded: Boolean?, onToggle: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (expanded != null && onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (expanded != null) {
            Icon(
                if (expanded) FireBookIcons.ChevronDown else FireBookIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ColumnScope.Open(state: VisitStartUiState.Content, technicianName: String?, actions: VisitStartActions) {
    val preparation: VisitPreparation = state.preparation
    val now = remember { Clock.System.now() }
    VisitCard {
        DetailRow(stringResource(Res.string.visit_open_date), "${CalendarDate.inPortugal(now).format()} · ${timeInPortugal(now)}")
        DetailRow(stringResource(Res.string.visit_open_technician), technicianName ?: "—", divider = false)
    }

    SectionTitle(stringResource(Res.string.visit_open_workshop))
    if (preparation.workshops.isEmpty()) {
        HintText(stringResource(Res.string.visit_open_no_workshop))
    } else {
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            preparation.workshops.forEach { workshop ->
                val selected = workshop.id == state.workshopId
                val shape = MaterialTheme.shapes.large
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                        .selectable(selected = selected, enabled = !state.opening, role = Role.RadioButton) { actions.onSelectWorkshop(workshop.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(workshop.kind.label()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        val detail = listOfNotNull(workshop.name.takeIf { it != stringResource(workshop.kind.label()) }, workshop.address, workshop.licensePlate).joinToString(" · ")
                        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(Res.string.visit_open_contacts))
    VisitCard {
        if (preparation.contacts.isEmpty()) {
            Text(stringResource(Res.string.visit_open_no_contacts), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        }
        preparation.contacts.forEach { contact ->
            DetailRow(contact.name, listOfNotNull(contact.role, contact.phone).joinToString(" · ").ifBlank { "—" })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = state.contactsConfirmed, enabled = !state.opening, role = Role.Checkbox) { actions.onToggleContacts() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = state.contactsConfirmed, onCheckedChange = null)
            Text(stringResource(Res.string.visit_open_contacts_confirm), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    state.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 4.dp).semantics { heading() },
    )
}

/** "1 carregamento" or "3 carregamentos". */
@Composable
private fun count(value: Int, one: StringResource, other: StringResource): String = if (value == 1) stringResource(one) else stringResource(other, value)

/** "03/2021". */
internal fun CalendarDate.monthYear(): String = "${month.toString().padStart(2, '0')}/$year"
