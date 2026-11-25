package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.CenteredDialog
import com.ricardofrango.firebook.presentation.components.DialogBody
import com.ricardofrango.firebook.presentation.components.DialogButtons
import com.ricardofrango.firebook.presentation.components.DialogTitle
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FieldPair
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.domain.VisitError
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.extinguisher_capacity
import firebook.app.shared.generated.resources.extinguisher_form_agent
import firebook.app.shared.generated.resources.extinguisher_form_unit
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.extinguisher_serial_number
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.review_validate
import firebook.app.shared.generated.resources.review_validate_confirm_body
import firebook.app.shared.generated.resources.review_validate_confirm_title
import firebook.app.shared.generated.resources.visit_add_body
import firebook.app.shared.generated.resources.visit_correct_reason_body
import firebook.app.shared.generated.resources.visit_correct_reason_hint
import firebook.app.shared.generated.resources.visit_correct_reason_label
import firebook.app.shared.generated.resources.visit_correct_reason_title
import firebook.app.shared.generated.resources.visit_correct_save
import firebook.app.shared.generated.resources.visit_add_capacity_invalid
import firebook.app.shared.generated.resources.visit_add_floor
import firebook.app.shared.generated.resources.visit_add_location
import firebook.app.shared.generated.resources.visit_add_location_hint
import firebook.app.shared.generated.resources.visit_add_number
import firebook.app.shared.generated.resources.visit_add_number_hint
import firebook.app.shared.generated.resources.visit_add_submit
import firebook.app.shared.generated.resources.visit_add_title
import firebook.app.shared.generated.resources.visit_elsewhere_body
import firebook.app.shared.generated.resources.visit_elsewhere_hint
import firebook.app.shared.generated.resources.visit_elsewhere_move
import firebook.app.shared.generated.resources.visit_elsewhere_registered
import firebook.app.shared.generated.resources.visit_elsewhere_title
import firebook.app.shared.generated.resources.visit_outcome_inaccessible
import firebook.app.shared.generated.resources.visit_outcome_inaccessible_hint
import firebook.app.shared.generated.resources.visit_outcome_link
import firebook.app.shared.generated.resources.visit_outcome_not_found
import firebook.app.shared.generated.resources.visit_outcome_not_found_hint
import firebook.app.shared.generated.resources.visit_outcome_replaced
import firebook.app.shared.generated.resources.visit_outcome_replaced_by
import firebook.app.shared.generated.resources.visit_outcome_replaced_hint
import firebook.app.shared.generated.resources.visit_outcome_replaced_none
import firebook.app.shared.generated.resources.visit_outcome_workshop
import firebook.app.shared.generated.resources.visit_outcome_workshop_hint
import firebook.app.shared.generated.resources.visit_quick_outcome_body
import firebook.app.shared.generated.resources.visit_quick_outcome_title
import firebook.app.shared.generated.resources.visit_save_next
import org.jetbrains.compose.resources.stringResource

/** A bottom sheet on phones (closer to the thumb, on site), a centered dialog on wide screens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisitSheet(onDismiss: () -> Unit, working: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (LocalWideLayout.current) {
        CenteredDialog(onDismiss, working, content = content)
    } else {
        ModalBottomSheet(
            onDismissRequest = { if (!working) onDismiss() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    }
}

/** "Cancelar" and the confirmation: side by side and full width on phones, on the right on wide screens. */
@Composable
private fun SheetButtons(confirmText: String, working: Boolean, enabled: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    if (LocalWideLayout.current) {
        DialogButtons(confirmText, destructive = false, working = working, onDismiss = onDismiss, onConfirm = onConfirm, enabled = enabled)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
            SecondaryButton(stringResource(Res.string.action_cancel), onClick = onDismiss, enabled = !working, modifier = Modifier.weight(1f))
            PrimaryButton(confirmText, onClick = onConfirm, enabled = enabled, loading = working, loadingDescription = stringResource(Res.string.loading), modifier = Modifier.weight(1f))
        }
    }
}

/**
 * "Saída rápida": accounting for an extinguisher without verifying it. "Substituir por outro" needs the extinguisher
 * of the visit that replaces it, usually one just added on site.
 */
@Composable
internal fun QuickOutcomeDialog(state: VisitRecordUiState.Content, onDismiss: () -> Unit, onConfirm: (QuickOutcome, replacedById: String?) -> Unit) {
    val current = state.extinguisher
    var outcome by remember { mutableStateOf(current.record.outcome) }
    var replacedBy by remember { mutableStateOf(current.record.replacedById) }
    // Newly added extinguishers first: they are the usual replacements
    val candidates = state.visit.extinguishers.filter { it.id != current.id }.sortedByDescending { it.addedOnSite }
    VisitSheet(onDismiss, working = state.saving) {
        DialogTitle(stringResource(Res.string.visit_quick_outcome_title, current.number))
        DialogBody(stringResource(Res.string.visit_quick_outcome_body))
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickOutcome.entries.forEach { option ->
                OutcomeRow(option, selected = outcome == option) { outcome = option }
            }
        }
        if (outcome == QuickOutcome.REPLACED) {
            if (candidates.isEmpty()) {
                HintText(stringResource(Res.string.visit_outcome_replaced_none))
            } else {
                FireBookSelectField(
                    label = stringResource(Res.string.visit_outcome_replaced_by),
                    selected = candidates.firstOrNull { it.id == replacedBy },
                    options = candidates,
                    optionLabel = { stringResource(Res.string.extinguisher_number, it.number) + " · " + typeLine(it.agent, it.agentDescription, it.capacity, it.capacityUnit) },
                    onSelect = { replacedBy = it.id },
                    placeholder = "",
                )
                candidates.firstOrNull { it.id == replacedBy }?.let {
                    Text(stringResource(Res.string.visit_outcome_link, current.number, it.number), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        state.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
        val chosen = outcome
        SheetButtons(
            confirmText = stringResource(Res.string.visit_save_next),
            working = state.saving,
            enabled = chosen != null && (chosen != QuickOutcome.REPLACED || replacedBy != null),
            onDismiss = onDismiss,
        ) { chosen?.let { onConfirm(it, if (it == QuickOutcome.REPLACED) replacedBy else null) } }
    }
}

@Composable
private fun OutcomeRow(outcome: QuickOutcome, selected: Boolean, onClick: () -> Unit) {
    val (title, hint) = when (outcome) {
        QuickOutcome.NOT_FOUND -> Res.string.visit_outcome_not_found to Res.string.visit_outcome_not_found_hint
        QuickOutcome.INACCESSIBLE -> Res.string.visit_outcome_inaccessible to Res.string.visit_outcome_inaccessible_hint
        QuickOutcome.REMOVED_TO_WORKSHOP -> Res.string.visit_outcome_workshop to Res.string.visit_outcome_workshop_hint
        QuickOutcome.REPLACED -> Res.string.visit_outcome_replaced to Res.string.visit_outcome_replaced_hint
    }
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(if (selected) colors.primaryContainer else colors.surface, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

/** "Adicionar extintor": one missing from the customer's registry, registered in this visit. */
@Composable
internal fun AddExtinguisherDialog(
    state: AddExtinguisherState,
    onChange: ((AddExtinguisherState) -> AddExtinguisherState) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    VisitSheet(onDismiss, working = state.working) {
        DialogTitle(stringResource(Res.string.visit_add_title))
        DialogBody(stringResource(Res.string.visit_add_body))
        val enabled = !state.working
        FieldPair(
            first = { m ->
                FireBookTextField(
                    value = state.number,
                    onValueChange = { v -> onChange { it.copy(number = v) } },
                    label = stringResource(Res.string.visit_add_number),
                    placeholder = stringResource(Res.string.visit_add_number_hint),
                    enabled = enabled,
                    isError = state.error == VisitError.MISSING_NUMBER || state.error == VisitError.NUMBER_IN_USE,
                    errorMessage = state.error?.takeIf { it == VisitError.MISSING_NUMBER || it == VisitError.NUMBER_IN_USE }?.let { stringResource(it.message()) },
                    modifier = m,
                )
            },
            second = { m ->
                FireBookTextField(
                    value = state.serialNumber,
                    onValueChange = { v -> onChange { it.copy(serialNumber = v) } },
                    label = stringResource(Res.string.extinguisher_serial_number),
                    enabled = enabled,
                    isError = state.error == VisitError.SERIAL_NUMBER_IN_USE,
                    errorMessage = state.error?.takeIf { it == VisitError.SERIAL_NUMBER_IN_USE }?.let { stringResource(it.message()) },
                    modifier = m,
                )
            },
        )
        FireBookSelectField(
            label = stringResource(Res.string.extinguisher_form_agent),
            selected = state.agent,
            options = ExtinguisherAgent.entries.filter { it != ExtinguisherAgent.OTHER },
            optionLabel = { stringResource(it.label()) },
            onSelect = { a -> onChange { it.copy(agent = a) } },
            placeholder = "",
            enabled = enabled,
            height = 56.dp,
        )
        FieldPair(
            firstWeight = 1.4f,
            first = { m ->
                FireBookTextField(
                    value = state.capacity,
                    onValueChange = { v -> onChange { it.copy(capacity = v) } },
                    label = stringResource(Res.string.extinguisher_capacity),
                    enabled = enabled,
                    isError = state.capacityInvalid,
                    errorMessage = if (state.capacityInvalid) stringResource(Res.string.visit_add_capacity_invalid) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = m,
                )
            },
            second = { m ->
                FireBookSelectField(
                    label = stringResource(Res.string.extinguisher_form_unit),
                    selected = state.capacityUnit,
                    options = CapacityUnit.entries,
                    optionLabel = { stringResource(it.label()) },
                    onSelect = { u -> onChange { it.copy(capacityUnit = u) } },
                    placeholder = "",
                    enabled = enabled,
                    height = 64.dp,
                    modifier = m,
                )
            },
        )
        FieldPair(
            firstWeight = 0.6f,
            first = { m -> FireBookTextField(value = state.floor, onValueChange = { v -> onChange { it.copy(floor = v) } }, label = stringResource(Res.string.visit_add_floor), enabled = enabled, modifier = m) },
            second = { m ->
                FireBookTextField(
                    value = state.locationDetail,
                    onValueChange = { v -> onChange { it.copy(locationDetail = v) } },
                    label = stringResource(Res.string.visit_add_location),
                    placeholder = stringResource(Res.string.visit_add_location_hint),
                    enabled = enabled,
                    modifier = m,
                )
            },
        )
        state.error?.takeIf { it != VisitError.MISSING_NUMBER && it != VisitError.NUMBER_IN_USE && it != VisitError.SERIAL_NUMBER_IN_USE }?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
        SheetButtons(stringResource(Res.string.visit_add_submit), working = state.working, enabled = true, onDismiss = onDismiss, onConfirm = onConfirm)
    }
}

/** "Extintor de outra instalação": the number typed belongs to an extinguisher registered elsewhere. */
@Composable
internal fun ElsewhereDialog(state: AddExtinguisherState, onDismiss: () -> Unit, onMove: () -> Unit) {
    val elsewhere = state.elsewhere ?: return
    CenteredDialog(onDismiss, state.working) {
        DialogTitle(stringResource(Res.string.visit_elsewhere_title))
        DialogBody(stringResource(Res.string.visit_elsewhere_body))
        VisitCard {
            Text(stringResource(Res.string.extinguisher_number, elsewhere.number), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(typeLine(elsewhere.agent, null, elsewhere.capacity, elsewhere.capacityUnit), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val place = "${elsewhere.customerName} — ${elsewhere.installationName}" + (elsewhere.city?.let { " ($it)" } ?: "")
            Text(stringResource(Res.string.visit_elsewhere_registered, place), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HintText(stringResource(Res.string.visit_elsewhere_hint))
        state.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
        DialogButtons(stringResource(Res.string.visit_elsewhere_move), destructive = false, working = state.working, onDismiss = onDismiss, onConfirm = onMove)
    }
}

/** "Motivo da correção": required to change a visit that was already submitted (REQUIREMENTS section 9). */
@Composable
internal fun CorrectionReasonDialog(onDismiss: () -> Unit, onConfirm: (reason: String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    VisitSheet(onDismiss, working = false) {
        DialogTitle(stringResource(Res.string.visit_correct_reason_title))
        DialogBody(stringResource(Res.string.visit_correct_reason_body))
        FireBookTextField(
            value = reason,
            onValueChange = { reason = it },
            label = stringResource(Res.string.visit_correct_reason_label),
            placeholder = stringResource(Res.string.visit_correct_reason_hint),
            singleLine = false,
            minLines = 2,
        )
        SheetButtons(stringResource(Res.string.visit_correct_save), working = false, enabled = reason.isNotBlank(), onDismiss = onDismiss) { onConfirm(reason) }
    }
}

/** "Validar esta manutenção?": says what follows, since it cannot be undone. */
@Composable
internal fun ValidateVisitDialog(working: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    VisitSheet(onDismiss, working = working) {
        DialogTitle(stringResource(Res.string.review_validate_confirm_title))
        DialogBody(stringResource(Res.string.review_validate_confirm_body))
        SheetButtons(stringResource(Res.string.review_validate), working = working, enabled = true, onDismiss = onDismiss, onConfirm = onConfirm)
    }
}
