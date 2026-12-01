package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.common.formatDecimal
import com.ricardofrango.firebook.presentation.common.locationLine
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.DateField
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.offline.offlineModeEnabled
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.RejectionReason
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_ok
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.visit_all_yes
import firebook.app.shared.generated.resources.visit_approve_blocked
import firebook.app.shared.generated.resources.visit_checks_hint
import firebook.app.shared.generated.resources.visit_checks_pending
import firebook.app.shared.generated.resources.visit_checks_pending_block
import firebook.app.shared.generated.resources.visit_checks_title
import firebook.app.shared.generated.resources.visit_clear_date
import firebook.app.shared.generated.resources.visit_condition_not_conforming
import firebook.app.shared.generated.resources.visit_conditions_not_conforming
import firebook.app.shared.generated.resources.visit_conditions_note
import firebook.app.shared.generated.resources.visit_conditions_note_hint
import firebook.app.shared.generated.resources.visit_copied_previous
import firebook.app.shared.generated.resources.visit_copy_previous
import firebook.app.shared.generated.resources.visit_date_hint
import firebook.app.shared.generated.resources.visit_during
import firebook.app.shared.generated.resources.visit_error_load
import firebook.app.shared.generated.resources.visit_error_not_found
import firebook.app.shared.generated.resources.visit_last_charge
import firebook.app.shared.generated.resources.visit_last_hydraulic_test
import firebook.app.shared.generated.resources.visit_measure_invalid
import firebook.app.shared.generated.resources.visit_observations
import firebook.app.shared.generated.resources.visit_operational_on_site
import firebook.app.shared.generated.resources.visit_operations
import firebook.app.shared.generated.resources.visit_planned_operations
import firebook.app.shared.generated.resources.visit_powder_batch
import firebook.app.shared.generated.resources.visit_pressure
import firebook.app.shared.generated.resources.visit_previous_value
import firebook.app.shared.generated.resources.visit_previous_value_date
import firebook.app.shared.generated.resources.visit_reference
import firebook.app.shared.generated.resources.visit_reference_last
import firebook.app.shared.generated.resources.visit_reference_none
import firebook.app.shared.generated.resources.visit_rejection_action
import firebook.app.shared.generated.resources.visit_rejection_add
import firebook.app.shared.generated.resources.visit_rejection_add_long
import firebook.app.shared.generated.resources.visit_rejection_blocking
import firebook.app.shared.generated.resources.visit_rejection_component
import firebook.app.shared.generated.resources.visit_rejection_description
import firebook.app.shared.generated.resources.visit_rejection_description_hint
import firebook.app.shared.generated.resources.visit_rejection_none
import firebook.app.shared.generated.resources.visit_rejection_remove
import firebook.app.shared.generated.resources.visit_rejections_line
import firebook.app.shared.generated.resources.visit_replaced_parts
import firebook.app.shared.generated.resources.visit_result
import firebook.app.shared.generated.resources.visit_result_apv
import firebook.app.shared.generated.resources.visit_result_apv_long
import firebook.app.shared.generated.resources.visit_result_rej
import firebook.app.shared.generated.resources.visit_result_rej_long
import firebook.app.shared.generated.resources.visit_answer_no_long
import firebook.app.shared.generated.resources.visit_answer_yes_long
import firebook.app.shared.generated.resources.visit_correct_banner
import firebook.app.shared.generated.resources.visit_correct_replaced
import firebook.app.shared.generated.resources.visit_correct_save
import firebook.app.shared.generated.resources.visit_correct_title
import firebook.app.shared.generated.resources.visit_quick_outcome
import firebook.app.shared.generated.resources.visit_save
import firebook.app.shared.generated.resources.visit_save_next
import firebook.app.shared.generated.resources.visit_saved_at
import firebook.app.shared.generated.resources.visit_send_now
import firebook.app.shared.generated.resources.visit_serial
import firebook.app.shared.generated.resources.visit_brand
import firebook.app.shared.generated.resources.visit_step_checks
import firebook.app.shared.generated.resources.visit_step_conditions
import firebook.app.shared.generated.resources.visit_step_identification
import firebook.app.shared.generated.resources.visit_step_measures
import firebook.app.shared.generated.resources.visit_step_of
import firebook.app.shared.generated.resources.visit_step_rejections
import firebook.app.shared.generated.resources.visit_step_result
import firebook.app.shared.generated.resources.visit_unsent
import firebook.app.shared.generated.resources.visit_weight
import org.jetbrains.compose.resources.stringResource

/**
 * One extinguisher of a visit on phones, a step at a time ("Guardar e seguinte" saves and moves on). Back goes to
 * the previous step, then leaves. [onNext] opens the next extinguisher still to verify; [onBackToList] when none is.
 */
@Composable
fun VisitRecordScreen(viewModel: VisitRecordViewModel, onBack: () -> Unit, onNext: (extinguisherId: String) -> Unit, onBackToList: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    LaunchedEffect(done) {
        when (val next = done) {
            is RecordDone.Next -> onNext(next.extinguisherId)
            RecordDone.BackToList -> onBackToList()
            null -> return@LaunchedEffect
        }
        viewModel.doneHandled()
    }
    var quickOutcome by remember { mutableStateOf(false) }
    var askReason by remember { mutableStateOf(false) }
    val content = uiState as? VisitRecordUiState.Content
    val editable = content?.editable == true
    val correcting = content?.correcting == true
    // A correction shows every step at once, as wide screens do
    val wide = LocalWideLayout.current
    val allAtOnce = wide || correcting

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))) {
        DetailsTopBar(
            title = content?.let { if (correcting) stringResource(Res.string.visit_correct_title, it.extinguisher.number) else stepTitle(it, it.step.takeUnless { allAtOnce }) }.orEmpty(),
            backDescription = stringResource(Res.string.action_back),
            onBack = { if (allAtOnce || !viewModel.previousStep()) onBack() },
        ) {
            if (editable && !correcting) {
                TextButton(onClick = { quickOutcome = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.visit_quick_outcome), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        when (val state = uiState) {
            VisitRecordUiState.Loading -> Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBlock(18.dp, Modifier.fillMaxWidth(0.4f))
                repeat(4) { SkeletonBlock(64.dp, Modifier.fillMaxWidth()) }
            }
            is VisitRecordUiState.Error -> LoadErrorState(
                icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.visit_error_not_found else Res.string.visit_error_load),
                message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                onRetry = viewModel::load,
                modifier = Modifier.padding(20.dp),
            )
            is VisitRecordUiState.Content -> {
                if (!allAtOnce) {
                    val index = state.steps.indexOf(state.step)
                    Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(progress = { (index + 1f) / state.steps.size }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(Res.string.visit_step_of, index + 1, state.steps.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val column = if (wide) Modifier.widthIn(max = 760.dp) else Modifier
                    Column(modifier = column, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (state.correcting) HintText(stringResource(if (state.replaced) Res.string.visit_correct_replaced else Res.string.visit_correct_banner))
                        if (allAtOnce) RecordSections(state, viewModel, editable) else StepContent(state, viewModel, editable)
                    }
                }
                if (state.correcting) {
                    // Nothing changed: there is nothing to give a reason for
                    RecordFooter(state, editable, primary = Res.string.visit_correct_save, onRetrySave = {}) { if (viewModel.hasChanges()) askReason = true else onBack() }
                } else {
                    RecordFooter(state, editable, primary = if (!wide && state.isLastStep) Res.string.visit_save else Res.string.visit_save_next, onRetrySave = viewModel::retrySave) {
                        if (wide) viewModel.saveAll() else viewModel.saveAndNext()
                    }
                }
            }
        }
    }
    if (quickOutcome && content != null) {
        QuickOutcomeDialog(content, onDismiss = { quickOutcome = false }) { outcome, replacedBy ->
            quickOutcome = false
            viewModel.quickOutcome(outcome, replacedBy)
        }
    }
    if (askReason) {
        CorrectionReasonDialog(onDismiss = { askReason = false }) { reason ->
            askReason = false
            viewModel.saveCorrection(reason)
        }
    }
}

/**
 * One extinguisher beside the visit's list on wide screens: every step at once, "Saída rápida", and "Guardar e
 * seguinte". [onDone] gets the next extinguisher to verify, or null when there is none.
 */
@Composable
fun VisitRecordPanel(viewModel: VisitRecordViewModel, onDone: (nextExtinguisherId: String?) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    LaunchedEffect(done) {
        when (val next = done) {
            is RecordDone.Next -> onDone(next.extinguisherId)
            RecordDone.BackToList -> onDone(null)
            null -> return@LaunchedEffect
        }
        viewModel.doneHandled()
    }
    var quickOutcome by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        when (val state = uiState) {
            VisitRecordUiState.Loading -> Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBlock(24.dp, Modifier.fillMaxWidth(0.4f))
                repeat(4) { SkeletonBlock(64.dp, Modifier.fillMaxWidth()) }
            }
            is VisitRecordUiState.Error -> LoadErrorState(
                icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.visit_error_not_found else Res.string.visit_error_load),
                message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                onRetry = viewModel::load,
                modifier = Modifier.padding(24.dp),
            )
            is VisitRecordUiState.Content -> {
                val editable = state.visit.status == VisitStatus.IN_PROGRESS
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RecordSections(state, viewModel, editable)
                }
                RecordFooter(
                    state,
                    editable,
                    primary = Res.string.visit_save_next,
                    onRetrySave = viewModel::retrySave,
                    secondary = if (editable) stringResource(Res.string.visit_quick_outcome) to { quickOutcome = true } else null,
                    onPrimary = viewModel::saveAll,
                )
                if (quickOutcome) {
                    QuickOutcomeDialog(state, onDismiss = { quickOutcome = false }) { outcome, replacedBy ->
                        quickOutcome = false
                        viewModel.quickOutcome(outcome, replacedBy)
                    }
                }
            }
        }
    }
}

@Composable
private fun stepTitle(state: VisitRecordUiState.Content, step: RecordStep?): String {
    val number = state.extinguisher.number
    return when (step) {
        null, RecordStep.IDENTIFICATION -> stringResource(Res.string.visit_step_identification, number)
        RecordStep.MEASURES -> stringResource(Res.string.visit_step_measures, number)
        RecordStep.CHECKS_FIRST -> stringResource(Res.string.visit_step_checks, 1)
        RecordStep.CHECKS_SECOND -> stringResource(Res.string.visit_step_checks, 2)
        RecordStep.CONDITIONS -> stringResource(Res.string.visit_step_conditions)
        RecordStep.RESULT -> stringResource(Res.string.visit_step_result)
        RecordStep.REJECTIONS -> stringResource(Res.string.visit_step_rejections)
    }
}

@Composable
private fun ColumnScope.StepContent(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    when (state.step) {
        RecordStep.IDENTIFICATION -> Identification(state, wide = false)
        RecordStep.MEASURES -> Measures(state, viewModel, editable)
        RecordStep.CHECKS_FIRST -> Checks(state, FIRST_CHECKS, viewModel, editable)
        RecordStep.CHECKS_SECOND -> Checks(state, SECOND_CHECKS, viewModel, editable)
        RecordStep.CONDITIONS -> Conditions(state, viewModel, editable)
        RecordStep.RESULT -> Result(state, viewModel, editable)
        RecordStep.REJECTIONS -> Rejections(state, viewModel, editable)
    }
    state.error?.takeIf { !state.unsent }?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
}

/** Every step at once, for wide screens. */
@Composable
private fun ColumnScope.RecordSections(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    Identification(state, wide = true)
    SectionTitle(stringResource(Res.string.visit_step_measures, state.extinguisher.number))
    Measures(state, viewModel, editable)
    SectionTitle(stringResource(Res.string.visit_checks_title))
    Checks(state, CheckCode.entries, viewModel, editable)
    SectionTitle(stringResource(Res.string.visit_step_conditions))
    Conditions(state, viewModel, editable)
    SectionTitle(stringResource(Res.string.visit_step_result))
    Result(state, viewModel, editable)
    if (state.draft.result == VisitResult.REJECTED) {
        SectionTitle(stringResource(Res.string.visit_step_rejections))
        Rejections(state, viewModel, editable)
    }
    state.error?.takeIf { !state.unsent }?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
}

/** "Guardado às 09:52", the unsent warning with "Tentar enviar agora", and the main button. */
@Composable
private fun RecordFooter(
    state: VisitRecordUiState.Content,
    editable: Boolean,
    primary: org.jetbrains.compose.resources.StringResource,
    onRetrySave: () -> Unit,
    secondary: Pair<String, () -> Unit>? = null,
    onPrimary: () -> Unit,
) {
    val wide = LocalWideLayout.current
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = if (wide) 24.dp else 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.unsent) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ErrorAlert(stringResource(Res.string.visit_unsent), icon = FireBookIcons.Offline, modifier = Modifier.weight(1f))
            }
            // With the offline mode on, the sync sends it; the manual retry stays on iOS and the web
            if (!offlineModeEnabled) LinkButton(stringResource(Res.string.visit_send_now), onClick = onRetrySave, enabled = !state.saving)
        }
        if (!editable) return@Column
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val savedAt = state.savedAt ?: state.extinguisher.updatedAt
            Text(
                savedAt?.let { stringResource(Res.string.visit_saved_at, timeInPortugal(it)) }.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            secondary?.let { (text, onClick) -> SecondaryButton(text, onClick = onClick, enabled = !state.saving) }
            PrimaryButton(
                stringResource(primary),
                onClick = onPrimary,
                loading = state.saving,
                loadingDescription = stringResource(Res.string.loading),
                modifier = if (wide) Modifier.widthIn(min = 200.dp) else Modifier.weight(2f),
            )
        }
    }
}

@Composable
private fun Identification(state: VisitRecordUiState.Content, wide: Boolean) {
    val e = state.extinguisher
    if (!wide) SectionTitle(stringResource(Res.string.visit_during))
    VisitCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(Res.string.visit_step_identification, e.number),
                style = if (wide) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            VisitStatusChip(e.status)
        }
        val ids = listOfNotNull(e.serialNumber?.let { stringResource(Res.string.visit_serial, it) }, e.brand?.let { stringResource(Res.string.visit_brand, it) }).joinToString(" · ")
        listOf(ids, typeLine(e.agent, e.agentDescription, e.capacity, e.capacityUnit), locationLine(e.building, e.block, e.floor, e.zone, e.locationDetail))
            .filter { it.isNotBlank() }
            .forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
    }
    if (!wide) {
        SectionTitle(stringResource(Res.string.visit_reference))
        VisitCard {
            val previous = e.previous
            Text(stringResource(Res.string.visit_reference_last), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                previous?.let { p -> listOfNotNull(p.visitDate.format(), p.result?.let { stringResource(it.statusLabel()) }).joinToString(" · ") }
                    ?: stringResource(Res.string.visit_reference_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    if (e.plannedOperations.isNotEmpty()) {
        Text(
            stringResource(Res.string.visit_planned_operations) + ": " + e.plannedOperations.sortedBy { it.ordinal }.map { stringResource(it.label()) }.joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun VisitResult.statusLabel() = when (this) {
    VisitResult.APPROVED -> com.ricardofrango.firebook.visits.VisitExtinguisherStatus.APPROVED.label()
    VisitResult.REJECTED -> com.ricardofrango.firebook.visits.VisitExtinguisherStatus.REJECTED.label()
}

@Composable
private fun Measures(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    val m = state.measures
    val previous = state.extinguisher.previous
    val previousDate = previous?.visitDate?.format()
    MeasureField(
        label = stringResource(Res.string.visit_pressure),
        value = m.pressureBar,
        onValueChange = { v -> viewModel.updateMeasures { it.copy(pressureBar = v) } },
        previous = previous?.pressureBar?.let { formatDecimal(it) },
        previousLine = previous?.pressureBar?.let { stringResource(Res.string.visit_previous_value_date, "${formatDecimal(it)} bar", previousDate!!) },
        invalid = m.pressureInvalid,
        decimal = true,
        enabled = editable,
        onCopy = { viewModel.copyPrevious(MeasureField.PRESSURE) },
    )
    MeasureField(
        label = stringResource(Res.string.visit_weight),
        value = m.finalWeightKg,
        onValueChange = { v -> viewModel.updateMeasures { it.copy(finalWeightKg = v) } },
        previous = previous?.finalWeightKg?.let { formatDecimal(it) },
        previousLine = previous?.finalWeightKg?.let { stringResource(Res.string.visit_previous_value_date, "${formatDecimal(it)} kg", previousDate!!) },
        invalid = m.weightInvalid,
        decimal = true,
        enabled = editable,
        onCopy = { viewModel.copyPrevious(MeasureField.WEIGHT) },
    )
    // The chemical powder batch only applies to powder extinguishers
    val powder = state.extinguisher.agent == ExtinguisherAgent.POWDER_ABC || state.extinguisher.agent == ExtinguisherAgent.POWDER_BC
    if (powder) MeasureField(
        label = stringResource(Res.string.visit_powder_batch),
        value = m.powderBatch,
        onValueChange = { v -> viewModel.updateMeasures { it.copy(powderBatch = v) } },
        previous = previous?.powderBatch,
        previousLine = previous?.powderBatch?.let { stringResource(Res.string.visit_previous_value, it) },
        invalid = false,
        decimal = false,
        enabled = editable,
        onCopy = { viewModel.copyPrevious(MeasureField.POWDER_BATCH) },
    )
    MeasureDate(
        label = stringResource(Res.string.visit_last_hydraulic_test),
        value = m.lastHydraulicTestOn,
        registry = state.extinguisher.registryLastHydraulicTestOn,
        enabled = editable,
    ) { v -> viewModel.updateMeasures { it.copy(lastHydraulicTestOn = v) } }
    MeasureDate(
        label = stringResource(Res.string.visit_last_charge),
        value = m.lastChargeOn,
        registry = state.extinguisher.registryLastChargeOn,
        enabled = editable,
    ) { v -> viewModel.updateMeasures { it.copy(lastChargeOn = v) } }
}

/** A measure with the previous visit's value below it and "Igual ao anterior". */
@Composable
private fun MeasureField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    previous: String?,
    previousLine: String?,
    invalid: Boolean,
    decimal: Boolean,
    enabled: Boolean,
    onCopy: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FireBookTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            enabled = enabled,
            isError = invalid,
            errorMessage = if (invalid) stringResource(Res.string.visit_measure_invalid) else null,
            keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        )
        if (previousLine != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (previous != null && value.trim() == previous) {
                    IconChip(stringResource(Res.string.visit_copied_previous), FireBookIcons.Copy, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(previousLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (enabled && previous != null && value.trim() != previous) {
                    LinkButton(stringResource(Res.string.visit_copy_previous), onClick = onCopy)
                }
            }
        }
    }
}

/** A date chosen in the calendar, with the registry's date before this visit as a reference ("Anterior: 10/2016"). */
@Composable
private fun MeasureDate(label: String, value: String, registry: CalendarDate?, enabled: Boolean, onValueChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DateField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = stringResource(Res.string.visit_date_hint),
            clearDescription = stringResource(Res.string.visit_clear_date),
            confirmText = stringResource(Res.string.action_ok),
            dismissText = stringResource(Res.string.action_cancel),
            enabled = enabled,
        )
        if (registry != null) {
            Text(stringResource(Res.string.visit_previous_value, registry.monthYear()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Checks(state: VisitRecordUiState.Content, codes: List<CheckCode>, viewModel: VisitRecordViewModel, editable: Boolean) {
    val pending = codes.count { state.draft.checks[it] == null }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(Res.string.visit_checks_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (pending > 0) {
                Text(
                    stringResource(if (codes.size == CheckCode.entries.size) Res.string.visit_checks_pending else Res.string.visit_checks_pending_block, pending),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (editable) SecondaryButton(stringResource(Res.string.visit_all_yes), onClick = viewModel::allChecksYes)
    }
    VisitCard {
        codes.forEachIndexed { index, code ->
            AnswerRow(code.name, stringResource(code.label()), state.draft.checks[code], { viewModel.setCheck(code, it) }, divider = index < codes.lastIndex, enabled = editable)
        }
    }
}

@Composable
private fun Conditions(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    val e = state.extinguisher
    Text(
        listOf(stringResource(Res.string.visit_step_identification, e.number), locationLine(e.building, e.block, e.floor, e.zone, e.locationDetail)).filter { it.isNotBlank() }.joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val codes = ConditionCode.entries
    VisitCard {
        codes.forEachIndexed { index, code ->
            AnswerRow(
                null,
                stringResource(code.label()),
                state.draft.conditions[code],
                { viewModel.setCondition(code, it) },
                divider = index < codes.lastIndex,
                enabled = editable,
                noIsFinding = code != ConditionCode.LOCATION_CHANGED,
            )
        }
    }
    val failing = codes.filter { code -> state.draft.conditions[code]?.let(code::isNonConforming) == true }
    if (failing.isNotEmpty()) {
        Text(
            if (failing.size == 1) stringResource(Res.string.visit_condition_not_conforming, stringResource(failing.single().label())) else stringResource(Res.string.visit_conditions_not_conforming),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val note = state.draft.conditionsNote.orEmpty()
        FireBookTextField(
            value = note,
            onValueChange = viewModel::setConditionsNote,
            label = stringResource(Res.string.visit_conditions_note),
            placeholder = stringResource(Res.string.visit_conditions_note_hint),
            enabled = editable,
            singleLine = false,
            minLines = 2,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Result(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    val draft = state.draft
    SectionTitle(stringResource(Res.string.visit_operations))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VisitOperation.entries.forEach { operation ->
            val selected = operation in draft.operations
            FilterChip(
                selected = selected,
                onClick = { viewModel.toggleOperation(operation) },
                enabled = editable,
                label = { Text(stringResource(operation.label()), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = if (selected) {
                    { Icon(FireBookIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    if (VisitOperation.PARTS_REPLACED in draft.operations) {
        FireBookTextField(value = draft.replacedParts.orEmpty(), onValueChange = viewModel::setReplacedParts, label = stringResource(Res.string.visit_replaced_parts), enabled = editable)
    }
    FireBookTextField(
        value = draft.observations.orEmpty(),
        onValueChange = viewModel::setObservations,
        label = stringResource(Res.string.visit_observations),
        enabled = editable,
        singleLine = false,
        minLines = 2,
    )
    SectionTitle(stringResource(Res.string.visit_result))
    Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultButton(
            short = stringResource(Res.string.visit_result_apv),
            long = stringResource(Res.string.visit_result_apv_long),
            selected = draft.result == VisitResult.APPROVED,
            enabled = editable && !state.approveBlocked,
            positive = true,
            modifier = Modifier.weight(1f),
        ) { viewModel.setResult(VisitResult.APPROVED) }
        ResultButton(
            short = stringResource(Res.string.visit_result_rej),
            long = stringResource(Res.string.visit_result_rej_long),
            selected = draft.result == VisitResult.REJECTED,
            enabled = editable,
            positive = false,
            modifier = Modifier.weight(1f),
        ) { viewModel.setResult(VisitResult.REJECTED) }
    }
    if (state.approveBlocked) HintText(stringResource(Res.string.visit_approve_blocked))
}

/** APV or REJ: a big choice, the code over its meaning. */
@Composable
private fun ResultButton(short: String, long: String, selected: Boolean, enabled: Boolean, positive: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        !selected -> colors.surface to colors.onSurface
        positive -> colors.primary to colors.onPrimary
        else -> colors.errorContainer to colors.onErrorContainer
    }
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .background(container, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected && !positive) colors.error else colors.outline, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val alpha = if (enabled || selected) 1f else 0.45f
        Text(short, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = content.copy(alpha = alpha))
        Text(long, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = alpha))
    }
}

@Composable
private fun Rejections(state: VisitRecordUiState.Content, viewModel: VisitRecordViewModel, editable: Boolean) {
    val draft = state.draft
    Text(stringResource(Res.string.visit_rejections_line, state.extinguisher.number), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (draft.rejections.isEmpty()) HintText(stringResource(Res.string.visit_rejection_none))
    draft.rejections.forEachIndexed { index, rejection ->
        val reason = state.visit.rejectionReasons.firstOrNull { it.code == rejection.reasonCode }
        RejectionCard(index, rejection, reason, editable, viewModel)
    }
    if (editable) {
        val used = draft.rejections.map { it.reasonCode }.toSet()
        FireBookSelectField(
            label = stringResource(Res.string.visit_rejection_add),
            selected = null,
            options = state.visit.rejectionReasons.filter { it.code !in used },
            optionLabel = { it.name },
            onSelect = { viewModel.addRejection(it.code) },
            placeholder = stringResource(Res.string.visit_rejection_add_long),
        )
    }
    SectionTitle(stringResource(Res.string.visit_operational_on_site))
    SegmentedControl(
        options = listOf(stringResource(Res.string.visit_answer_yes_long), stringResource(Res.string.visit_answer_no_long)),
        selected = when (draft.operationalOnSite) {
            true -> 0
            false -> 1
            null -> -1
        },
        onSelect = { if (editable) viewModel.setOperationalOnSite(it == 0) },
        modifier = Modifier.fillMaxWidth(),
    )
    // On wide screens the result, with the same warning, is just above
    if (state.approveBlocked && !LocalWideLayout.current) HintText(stringResource(Res.string.visit_approve_blocked))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RejectionCard(index: Int, rejection: Rejection, reason: RejectionReason?, editable: Boolean, viewModel: VisitRecordViewModel) {
    val name = reason?.name ?: rejection.reasonCode
    VisitCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (reason?.blocking == true) {
                    IconChip(stringResource(Res.string.visit_rejection_blocking), FireBookIcons.Lock, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            if (editable) {
                IconButton(onClick = { viewModel.removeRejection(index) }) {
                    Icon(FireBookIcons.Delete, contentDescription = stringResource(Res.string.visit_rejection_remove, name), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FireBookTextField(
                value = rejection.component.orEmpty(),
                onValueChange = { v -> viewModel.updateRejection(index) { it.copy(component = v) } },
                label = stringResource(Res.string.visit_rejection_component),
                enabled = editable,
            )
            FireBookTextField(
                value = rejection.description.orEmpty(),
                onValueChange = { v -> viewModel.updateRejection(index) { it.copy(description = v) } },
                label = stringResource(Res.string.visit_rejection_description),
                placeholder = stringResource(Res.string.visit_rejection_description_hint),
                enabled = editable,
                singleLine = false,
            )
            Text(stringResource(Res.string.visit_rejection_action), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RecommendedAction.entries.forEach { action ->
                    val selected = rejection.action == action
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateRejection(index) { it.copy(action = if (selected) null else action) } },
                        enabled = editable,
                        label = { Text(stringResource(action.label()), style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}
