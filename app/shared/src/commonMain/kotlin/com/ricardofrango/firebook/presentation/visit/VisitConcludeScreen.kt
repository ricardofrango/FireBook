package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.locationLine
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.domain.Visit
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.visit_awaiting_validation
import firebook.app.shared.generated.resources.visit_back_to_list
import firebook.app.shared.generated.resources.visit_back_to_planning
import firebook.app.shared.generated.resources.visit_blocked_and
import firebook.app.shared.generated.resources.visit_blocked_checks_one
import firebook.app.shared.generated.resources.visit_blocked_checks_other
import firebook.app.shared.generated.resources.visit_blocked_notes_one
import firebook.app.shared.generated.resources.visit_blocked_notes_other
import firebook.app.shared.generated.resources.visit_blocked_reasons_one
import firebook.app.shared.generated.resources.visit_blocked_reasons_other
import firebook.app.shared.generated.resources.visit_blocked_unverified_one
import firebook.app.shared.generated.resources.visit_blocked_unverified_other
import firebook.app.shared.generated.resources.visit_blocker_missing_checks
import firebook.app.shared.generated.resources.visit_blocker_missing_note
import firebook.app.shared.generated.resources.visit_blocker_missing_reason
import firebook.app.shared.generated.resources.visit_blocker_unverified
import firebook.app.shared.generated.resources.visit_conclude
import firebook.app.shared.generated.resources.visit_conclude_blocked
import firebook.app.shared.generated.resources.visit_error_load
import firebook.app.shared.generated.resources.visit_error_not_found
import firebook.app.shared.generated.resources.visit_installation_line
import firebook.app.shared.generated.resources.visit_signature_area
import firebook.app.shared.generated.resources.visit_signature_clear
import firebook.app.shared.generated.resources.visit_signature_coordinator
import firebook.app.shared.generated.resources.visit_signature_customer
import firebook.app.shared.generated.resources.visit_signature_empty
import firebook.app.shared.generated.resources.visit_signature_name
import firebook.app.shared.generated.resources.visit_signature_name_hint
import firebook.app.shared.generated.resources.visit_signature_signed
import firebook.app.shared.generated.resources.visit_signature_technician
import firebook.app.shared.generated.resources.visit_signatures
import firebook.app.shared.generated.resources.visit_state_title
import firebook.app.shared.generated.resources.visit_submit
import firebook.app.shared.generated.resources.visit_submit_missing
import firebook.app.shared.generated.resources.visit_submitted_title
import firebook.app.shared.generated.resources.visit_summary_approved
import firebook.app.shared.generated.resources.visit_summary_conditions
import firebook.app.shared.generated.resources.visit_summary_inaccessible
import firebook.app.shared.generated.resources.visit_summary_new
import firebook.app.shared.generated.resources.visit_summary_no_rejections
import firebook.app.shared.generated.resources.visit_summary_not_found
import firebook.app.shared.generated.resources.visit_summary_not_operational
import firebook.app.shared.generated.resources.visit_summary_operational
import firebook.app.shared.generated.resources.visit_summary_rejected
import firebook.app.shared.generated.resources.visit_summary_rejections
import firebook.app.shared.generated.resources.visit_summary_replaced
import firebook.app.shared.generated.resources.visit_summary_title
import firebook.app.shared.generated.resources.visit_summary_workshop
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * "Concluir manutenção": what still blocks it, or the summary; then the signatures and "Submeter para validação"
 * (REQUIREMENTS section 7.7). [onOpenExtinguisher] opens a blocked extinguisher to finish it.
 */
@Composable
fun VisitConcludeScreen(
    viewModel: VisitConcludeViewModel,
    onBack: () -> Unit,
    onOpenExtinguisher: (extinguisherId: String) -> Unit,
    onBackToPlanning: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(uiState)
    // Back from finishing a blocked extinguisher; never while signing, which a reload would wipe
    RefreshOnReturn {
        val step = (latest as? VisitConcludeUiState.Content)?.step
        if (step == null || step == ConcludeStep.SUMMARY) viewModel.load()
    }
    val wide = LocalWideLayout.current
    val content = uiState as? VisitConcludeUiState.Content
    val title = when {
        content == null -> stringResource(Res.string.visit_conclude)
        content.step == ConcludeStep.SIGNATURES -> stringResource(Res.string.visit_signatures)
        content.step == ConcludeStep.SUBMITTED -> stringResource(Res.string.visit_state_title)
        content.blocked -> stringResource(Res.string.visit_conclude)
        else -> stringResource(Res.string.visit_summary_title)
    }
    val back = { if (!viewModel.back()) onBack() }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), back)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (wide) {
                BackLink(content?.visit?.installation?.name.orEmpty(), back)
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            content?.visit?.installation?.let {
                Text(stringResource(Res.string.visit_installation_line, it.name, it.customerNumber), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val column = if (wide) Modifier.widthIn(max = 760.dp) else Modifier
            Column(modifier = column, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (val state = uiState) {
                    VisitConcludeUiState.Loading -> repeat(3) { SkeletonBlock(72.dp, Modifier.fillMaxWidth(), MaterialTheme.shapes.large) }
                    is VisitConcludeUiState.Error -> LoadErrorState(
                        icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                        title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.visit_error_not_found else Res.string.visit_error_load),
                        message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                        retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                        onRetry = viewModel::load,
                        modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                    )
                    is VisitConcludeUiState.Content -> when {
                        state.step == ConcludeStep.SUBMITTED -> Submitted(state.visit)
                        state.step == ConcludeStep.SIGNATURES -> Signatures(state, viewModel)
                        state.blocked -> Blocked(state.visit, onOpenExtinguisher)
                        else -> VisitOutcomeSummary(state.visit)
                    }
                }
            }
        }
        if (content != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, if (wide) Alignment.End else Alignment.Start),
            ) {
                val buttonModifier = if (wide) Modifier.widthIn(min = 200.dp) else Modifier.weight(1f)
                when {
                    content.step == ConcludeStep.SUBMITTED -> PrimaryButton(stringResource(Res.string.visit_back_to_planning), onClick = onBackToPlanning, modifier = buttonModifier)
                    content.step == ConcludeStep.SIGNATURES -> PrimaryButton(
                        stringResource(Res.string.visit_submit),
                        onClick = viewModel::submit,
                        enabled = content.canSubmit,
                        loading = content.submitting,
                        loadingDescription = stringResource(Res.string.loading),
                        modifier = buttonModifier,
                    )
                    content.blocked -> {
                        SecondaryButton(stringResource(Res.string.visit_back_to_list), onClick = onBack, modifier = buttonModifier)
                        PrimaryButton(stringResource(Res.string.visit_conclude), onClick = {}, enabled = false, modifier = buttonModifier)
                    }
                    else -> PrimaryButton(stringResource(Res.string.visit_signatures), onClick = viewModel::toSignatures, modifier = buttonModifier)
                }
            }
        }
    }
}

/** "Não é possível concluir: …", and each extinguisher still blocking, which opens to finish it. */
@Composable
private fun ColumnScope.Blocked(visit: Visit, onOpenExtinguisher: (String) -> Unit) {
    val total = { kind: VisitBlockerKind -> visit.blockers.filter { it.kind == kind }.sumOf { it.count } }
    val parts = listOfNotNull(
        total(VisitBlockerKind.UNVERIFIED).takeIf { it > 0 }?.let { plural(it, Res.string.visit_blocked_unverified_one, Res.string.visit_blocked_unverified_other) },
        total(VisitBlockerKind.MISSING_CHECKS).takeIf { it > 0 }?.let { plural(it, Res.string.visit_blocked_checks_one, Res.string.visit_blocked_checks_other) },
        total(VisitBlockerKind.MISSING_REJECTION_REASON).takeIf { it > 0 }?.let { plural(it, Res.string.visit_blocked_reasons_one, Res.string.visit_blocked_reasons_other) },
        total(VisitBlockerKind.MISSING_CONDITIONS_NOTE).takeIf { it > 0 }?.let { plural(it, Res.string.visit_blocked_notes_one, Res.string.visit_blocked_notes_other) },
    )
    val joined = if (parts.size <= 1) parts.joinToString() else stringResource(Res.string.visit_blocked_and, parts.dropLast(1).joinToString(", "), parts.last())
    ErrorAlert(stringResource(Res.string.visit_conclude_blocked, joined))
    VisitCard(padding = 0.dp) {
        val blocked = visit.blockers.groupBy { it.extinguisherId }
        val rows = visit.extinguishers.filter { it.id in blocked }
        rows.forEachIndexed { index, e ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable { onOpenExtinguisher(e.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(Res.string.extinguisher_number, e.number), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        blocked[e.id].orEmpty().forEach { blocker ->
                            IconChip(stringResource(blocker.kind.label()), FireBookIcons.Warning, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                    Text(
                        listOf(typeLine(e.agent, e.agentDescription, e.capacity, e.capacityUnit), locationLine(e.building, e.block, e.floor, e.zone, e.locationDetail)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private fun VisitBlockerKind.label() = when (this) {
    VisitBlockerKind.UNVERIFIED -> Res.string.visit_blocker_unverified
    VisitBlockerKind.MISSING_CHECKS -> Res.string.visit_blocker_missing_checks
    VisitBlockerKind.MISSING_REJECTION_REASON -> Res.string.visit_blocker_missing_reason
    VisitBlockerKind.MISSING_CONDITIONS_NOTE -> Res.string.visit_blocker_missing_note
}

@Composable
private fun plural(count: Int, one: StringResource, other: StringResource): String = if (count == 1) stringResource(one) else stringResource(other, count)

/** The totals by outcome, then each rejection and anomaly. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.VisitOutcomeSummary(visit: Visit) {
    val count = { status: VisitExtinguisherStatus -> visit.extinguishers.count { it.status == status } }
    val totals = listOf(
        count(VisitExtinguisherStatus.APPROVED) to Res.string.visit_summary_approved,
        count(VisitExtinguisherStatus.REJECTED) to Res.string.visit_summary_rejected,
        count(VisitExtinguisherStatus.REPLACED) to Res.string.visit_summary_replaced,
        count(VisitExtinguisherStatus.NOT_FOUND) to Res.string.visit_summary_not_found,
        count(VisitExtinguisherStatus.INACCESSIBLE) to Res.string.visit_summary_inaccessible,
        count(VisitExtinguisherStatus.REMOVED_TO_WORKSHOP) to Res.string.visit_summary_workshop,
        visit.extinguishers.count { it.addedOnSite } to Res.string.visit_summary_new,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = if (LocalWideLayout.current) 4 else 2) {
        totals.forEach { (value, label) ->
            VisitCard(modifier = Modifier.weight(1f)) {
                Text(value.toString(), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    SectionTitle(stringResource(Res.string.visit_summary_rejections))
    val lines = buildList {
        visit.extinguishers.forEach { e ->
            val number = stringResource(Res.string.extinguisher_number, e.number)
            e.record.rejections.forEach { r ->
                val reason = visit.rejectionReasons.firstOrNull { it.code == r.reasonCode }?.name ?: r.reasonCode
                val detail = listOfNotNull(
                    r.action?.let { stringResource(it.label()) },
                    when (e.record.operationalOnSite) {
                        true -> stringResource(Res.string.visit_summary_operational)
                        false -> stringResource(Res.string.visit_summary_not_operational)
                        null -> null
                    },
                ).joinToString(" · ")
                add("$number · $reason" to detail)
            }
            val failing = ConditionCode.entries.filter { code -> e.record.conditions[code]?.let(code::isNonConforming) == true }
            if (failing.isNotEmpty()) {
                add("$number · " + failing.map { stringResource(it.label()) }.joinToString(", ") to stringResource(Res.string.visit_summary_conditions, e.record.conditionsNote.orEmpty()))
            }
        }
    }
    VisitCard {
        if (lines.isEmpty()) {
            Text(stringResource(Res.string.visit_summary_no_rejections), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        }
        lines.forEachIndexed { index, (title, detail) ->
            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (index < lines.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ColumnScope.Signatures(state: VisitConcludeUiState.Content, viewModel: VisitConcludeViewModel) {
    val enabled = !state.submitting
    SignatureBlock(
        title = stringResource(Res.string.visit_signature_technician),
        name = state.visit.technician.name,
        onNameChange = null,
        path = state.technicianSignature,
        onPathChange = viewModel::setTechnicianSignature,
        enabled = enabled,
    )
    SignatureBlock(
        title = stringResource(Res.string.visit_signature_coordinator),
        name = state.coordinatorName,
        onNameChange = viewModel::setCoordinatorName,
        path = state.coordinatorSignature,
        onPathChange = viewModel::setCoordinatorSignature,
        enabled = enabled,
    )
    SignatureBlock(
        title = stringResource(Res.string.visit_signature_customer),
        name = state.customerName,
        onNameChange = viewModel::setCustomerName,
        path = state.customerSignature,
        onPathChange = viewModel::setCustomerSignature,
        enabled = enabled,
    )
    if (!state.canSubmit) HintText(stringResource(Res.string.visit_submit_missing))
    state.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
}

/** Who signs (fixed, or typed when [onNameChange] is set), the pad, and "Limpar". */
@Composable
private fun SignatureBlock(title: String, name: String, onNameChange: ((String) -> Unit)?, path: String, onPathChange: (String) -> Unit, enabled: Boolean) {
    VisitCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
            if (onNameChange == null) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            } else {
                FireBookTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = stringResource(Res.string.visit_signature_name),
                    placeholder = stringResource(Res.string.visit_signature_name_hint),
                    enabled = enabled,
                )
            }
            SignaturePad(
                path = path,
                onChange = onPathChange,
                description = stringResource(Res.string.visit_signature_area, title),
                state = stringResource(if (path.isBlank()) Res.string.visit_signature_empty else Res.string.visit_signature_signed),
                enabled = enabled,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (path.isBlank()) Res.string.visit_signature_empty else Res.string.visit_signature_signed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onPathChange("") }, enabled = enabled && path.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.visit_signature_clear), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Submitted(visit: Visit) {
    VisitCard {
        Column(modifier = Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(FireBookIcons.Check, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            Text(stringResource(Res.string.visit_submitted_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            IconChip(stringResource(Res.string.visit_awaiting_validation), FireBookIcons.Clock, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
                listOf(stringResource(Res.string.visit_installation_line, visit.installation.customerName, visit.installation.customerNumber), visit.visitDate.format()).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
