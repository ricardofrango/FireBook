package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.domain.VisitError
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.visit_action_charge
import firebook.app.shared.generated.resources.visit_action_hydraulic_test
import firebook.app.shared.generated.resources.visit_action_repair
import firebook.app.shared.generated.resources.visit_action_replace
import firebook.app.shared.generated.resources.visit_action_scrap
import firebook.app.shared.generated.resources.visit_answer_na
import firebook.app.shared.generated.resources.visit_answer_na_long
import firebook.app.shared.generated.resources.visit_answer_no
import firebook.app.shared.generated.resources.visit_answer_no_long
import firebook.app.shared.generated.resources.visit_answer_yes
import firebook.app.shared.generated.resources.visit_answer_yes_long
import firebook.app.shared.generated.resources.visit_check_ba
import firebook.app.shared.generated.resources.visit_check_ce
import firebook.app.shared.generated.resources.visit_check_cv
import firebook.app.shared.generated.resources.visit_check_es
import firebook.app.shared.generated.resources.visit_check_if
import firebook.app.shared.generated.resources.visit_check_md
import firebook.app.shared.generated.resources.visit_check_me
import firebook.app.shared.generated.resources.visit_check_pq
import firebook.app.shared.generated.resources.visit_check_se
import firebook.app.shared.generated.resources.visit_check_su
import firebook.app.shared.generated.resources.visit_check_tc
import firebook.app.shared.generated.resources.visit_check_tp
import firebook.app.shared.generated.resources.visit_check_unanswered
import firebook.app.shared.generated.resources.visit_check_vm
import firebook.app.shared.generated.resources.visit_condition_in_registered_place
import firebook.app.shared.generated.resources.visit_condition_installation_height
import firebook.app.shared.generated.resources.visit_condition_location_changed
import firebook.app.shared.generated.resources.visit_condition_signage
import firebook.app.shared.generated.resources.visit_condition_suits_risk
import firebook.app.shared.generated.resources.visit_condition_support
import firebook.app.shared.generated.resources.visit_condition_undamaged
import firebook.app.shared.generated.resources.visit_condition_unobstructed
import firebook.app.shared.generated.resources.visit_condition_visible_and_accessible
import firebook.app.shared.generated.resources.visit_error_in_progress
import firebook.app.shared.generated.resources.visit_error_incomplete
import firebook.app.shared.generated.resources.visit_error_invalid_record
import firebook.app.shared.generated.resources.visit_error_invalid_replacement
import firebook.app.shared.generated.resources.visit_error_invalid_signer
import firebook.app.shared.generated.resources.visit_error_missing_number
import firebook.app.shared.generated.resources.visit_error_missing_reason
import firebook.app.shared.generated.resources.visit_error_missing_signature
import firebook.app.shared.generated.resources.visit_error_not_submitted
import firebook.app.shared.generated.resources.visit_error_not_found
import firebook.app.shared.generated.resources.visit_error_not_in_progress
import firebook.app.shared.generated.resources.visit_error_number_in_use
import firebook.app.shared.generated.resources.visit_error_other_technician
import firebook.app.shared.generated.resources.visit_error_user_unknown
import firebook.app.shared.generated.resources.visit_error_serial_in_use
import firebook.app.shared.generated.resources.visit_error_save
import firebook.app.shared.generated.resources.visit_operation_annual_maintenance
import firebook.app.shared.generated.resources.visit_operation_charge
import firebook.app.shared.generated.resources.visit_operation_hydraulic_test
import firebook.app.shared.generated.resources.visit_operation_other
import firebook.app.shared.generated.resources.visit_operation_parts_replaced
import firebook.app.shared.generated.resources.visit_operation_recharge
import firebook.app.shared.generated.resources.visit_status_approved
import firebook.app.shared.generated.resources.visit_status_inaccessible
import firebook.app.shared.generated.resources.visit_status_not_found
import firebook.app.shared.generated.resources.visit_status_planned
import firebook.app.shared.generated.resources.visit_status_rejected
import firebook.app.shared.generated.resources.visit_status_removed_to_workshop
import firebook.app.shared.generated.resources.visit_status_replaced
import firebook.app.shared.generated.resources.visit_status_verified
import firebook.app.shared.generated.resources.visit_workshop_fixed
import firebook.app.shared.generated.resources.visit_workshop_mobile
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

fun VisitExtinguisherStatus.label(): StringResource = when (this) {
    VisitExtinguisherStatus.PLANNED -> Res.string.visit_status_planned
    VisitExtinguisherStatus.VERIFIED -> Res.string.visit_status_verified
    VisitExtinguisherStatus.APPROVED -> Res.string.visit_status_approved
    VisitExtinguisherStatus.REJECTED -> Res.string.visit_status_rejected
    VisitExtinguisherStatus.NOT_FOUND -> Res.string.visit_status_not_found
    VisitExtinguisherStatus.INACCESSIBLE -> Res.string.visit_status_inaccessible
    VisitExtinguisherStatus.REMOVED_TO_WORKSHOP -> Res.string.visit_status_removed_to_workshop
    VisitExtinguisherStatus.REPLACED -> Res.string.visit_status_replaced
}

fun CheckCode.label(): StringResource = when (this) {
    CheckCode.CV -> Res.string.visit_check_cv
    CheckCode.MD -> Res.string.visit_check_md
    CheckCode.PQ -> Res.string.visit_check_pq
    CheckCode.VM -> Res.string.visit_check_vm
    CheckCode.TP -> Res.string.visit_check_tp
    CheckCode.SU -> Res.string.visit_check_su
    CheckCode.IF -> Res.string.visit_check_if
    CheckCode.BA -> Res.string.visit_check_ba
    CheckCode.ES -> Res.string.visit_check_es
    CheckCode.SE -> Res.string.visit_check_se
    CheckCode.TC -> Res.string.visit_check_tc
    CheckCode.CE -> Res.string.visit_check_ce
    CheckCode.ME -> Res.string.visit_check_me
}

fun ConditionCode.label(): StringResource = when (this) {
    ConditionCode.IN_REGISTERED_PLACE -> Res.string.visit_condition_in_registered_place
    ConditionCode.VISIBLE_AND_ACCESSIBLE -> Res.string.visit_condition_visible_and_accessible
    ConditionCode.UNOBSTRUCTED -> Res.string.visit_condition_unobstructed
    ConditionCode.SIGNAGE -> Res.string.visit_condition_signage
    ConditionCode.SUPPORT -> Res.string.visit_condition_support
    ConditionCode.INSTALLATION_HEIGHT -> Res.string.visit_condition_installation_height
    ConditionCode.SUITS_RISK -> Res.string.visit_condition_suits_risk
    ConditionCode.UNDAMAGED -> Res.string.visit_condition_undamaged
    ConditionCode.LOCATION_CHANGED -> Res.string.visit_condition_location_changed
}

fun VisitOperation.label(): StringResource = when (this) {
    VisitOperation.ANNUAL_MAINTENANCE -> Res.string.visit_operation_annual_maintenance
    VisitOperation.CHARGE -> Res.string.visit_operation_charge
    VisitOperation.HYDRAULIC_TEST -> Res.string.visit_operation_hydraulic_test
    VisitOperation.PARTS_REPLACED -> Res.string.visit_operation_parts_replaced
    VisitOperation.RECHARGE -> Res.string.visit_operation_recharge
    VisitOperation.OTHER -> Res.string.visit_operation_other
}

fun RecommendedAction.label(): StringResource = when (this) {
    RecommendedAction.REPAIR -> Res.string.visit_action_repair
    RecommendedAction.CHARGE -> Res.string.visit_action_charge
    RecommendedAction.HYDRAULIC_TEST -> Res.string.visit_action_hydraulic_test
    RecommendedAction.REPLACE -> Res.string.visit_action_replace
    RecommendedAction.SCRAP -> Res.string.visit_action_scrap
}

fun WorkshopKind.label(): StringResource = when (this) {
    WorkshopKind.FIXED -> Res.string.visit_workshop_fixed
    WorkshopKind.MOBILE -> Res.string.visit_workshop_mobile
}

fun VisitError.message(): StringResource = when (this) {
    VisitError.NO_CONNECTION -> Res.string.visit_error_save
    VisitError.VISIT_IN_PROGRESS -> Res.string.visit_error_in_progress
    VisitError.NOT_IN_PROGRESS -> Res.string.visit_error_not_in_progress
    VisitError.INVALID_RECORD -> Res.string.visit_error_invalid_record
    VisitError.INVALID_REPLACEMENT -> Res.string.visit_error_invalid_replacement
    VisitError.INCOMPLETE -> Res.string.visit_error_incomplete
    VisitError.MISSING_SIGNATURE -> Res.string.visit_error_missing_signature
    VisitError.INVALID_SIGNER -> Res.string.visit_error_invalid_signer
    VisitError.NOT_SUBMITTED -> Res.string.visit_error_not_submitted
    VisitError.MISSING_REASON -> Res.string.visit_error_missing_reason
    VisitError.NUMBER_IN_USE -> Res.string.visit_error_number_in_use
    VisitError.SERIAL_NUMBER_IN_USE -> Res.string.visit_error_serial_in_use
    VisitError.OTHER_TECHNICIAN -> Res.string.visit_error_other_technician
    VisitError.USER_UNKNOWN -> Res.string.visit_error_user_unknown
    VisitError.MISSING_NUMBER -> Res.string.visit_error_missing_number
    VisitError.NOT_FOUND -> Res.string.visit_error_not_found
    VisitError.UNEXPECTED -> Res.string.error_unexpected
}

fun VisitError.icon() = if (this == VisitError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error

/**
 * An extinguisher's state in the visit. Each has its own icon and text, not only a color; still to verify is an
 * outline, done is filled.
 */
@Composable
fun VisitStatusChip(status: VisitExtinguisherStatus) {
    val colors = MaterialTheme.colorScheme
    val text = stringResource(status.label())
    when (status) {
        VisitExtinguisherStatus.PLANNED -> IconChip(text, FireBookIcons.Clock, Color.Transparent, colors.onSurfaceVariant, border = colors.outline)
        VisitExtinguisherStatus.VERIFIED -> IconChip(text, FireBookIcons.Edit, colors.secondaryContainer, colors.onSecondaryContainer)
        VisitExtinguisherStatus.APPROVED -> IconChip(text, FireBookIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
        VisitExtinguisherStatus.REJECTED -> IconChip(text, FireBookIcons.Close, colors.errorContainer, colors.onErrorContainer)
        VisitExtinguisherStatus.NOT_FOUND -> IconChip(text, FireBookIcons.Search, colors.tertiaryContainer, colors.onTertiaryContainer)
        VisitExtinguisherStatus.INACCESSIBLE -> IconChip(text, FireBookIcons.Lock, colors.tertiaryContainer, colors.onTertiaryContainer)
        VisitExtinguisherStatus.REMOVED_TO_WORKSHOP -> IconChip(text, FireBookIcons.ArrowRight, colors.surfaceVariant, colors.onSurfaceVariant)
        VisitExtinguisherStatus.REPLACED -> IconChip(text, FireBookIcons.Swap, colors.surfaceVariant, colors.onSurfaceVariant)
    }
}

/** "Por verificar" next to a verification still unanswered. */
@Composable
fun UnansweredTag() {
    val colors = MaterialTheme.colorScheme
    IconChip(stringResource(Res.string.visit_check_unanswered), FireBookIcons.Clock, Color.Transparent, colors.onSurfaceVariant, border = colors.outline)
}

/**
 * The three-way answer of a verification: S, N, N/A, 48dp tall for gloves. N is marked with the error container
 * and N/A with the surface variant, besides the text, so the answers differ in more than color.
 */
@Composable
fun AnswerSelector(value: CheckValue?, onSelect: (CheckValue) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, noIsFinding: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .clip(shape)
            .border(1.dp, colors.outline, shape)
            .selectableGroup(),
    ) {
        CheckValue.entries.forEachIndexed { index, option ->
            if (index > 0) VerticalDivider(color = colors.outline)
            val selected = option == value
            val finding = (option == CheckValue.NO) == noIsFinding && option != CheckValue.NOT_APPLICABLE
            val (container, content) = when {
                !selected -> colors.surface to colors.onSurfaceVariant
                option == CheckValue.NOT_APPLICABLE -> colors.surfaceVariant to colors.onSurface
                finding -> colors.errorContainer to colors.onErrorContainer
                else -> colors.primary to colors.onPrimary
            }
            val longLabel = stringResource(option.longLabel())
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .background(container)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(option) })
                    .semantics { contentDescription = "$label: $longLabel" },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(option.shortLabel()), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = content)
            }
        }
    }
}

private fun CheckValue.shortLabel() = when (this) {
    CheckValue.YES -> Res.string.visit_answer_yes
    CheckValue.NO -> Res.string.visit_answer_no
    CheckValue.NOT_APPLICABLE -> Res.string.visit_answer_na
}

private fun CheckValue.longLabel() = when (this) {
    CheckValue.YES -> Res.string.visit_answer_yes_long
    CheckValue.NO -> Res.string.visit_answer_no_long
    CheckValue.NOT_APPLICABLE -> Res.string.visit_answer_na_long
}

/** One verification or condition: an optional code ("CV"), its name, "Por verificar" when unanswered, and S/N/N/A. */
@Composable
fun AnswerRow(code: String?, name: String, value: CheckValue?, onSelect: (CheckValue) -> Unit, divider: Boolean, enabled: Boolean = true, noIsFinding: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (code != null) Text(code, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (value == null) UnansweredTag()
        }
        AnswerSelector(value, onSelect, label = listOfNotNull(code, name).joinToString(" "), enabled = enabled, noIsFinding = noIsFinding)
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** A white card with the outline of the design, for the groups of a visit screen. */
@Composable
fun VisitCard(modifier: Modifier = Modifier, padding: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(horizontal = padding, vertical = if (padding > 0.dp) 12.dp else 0.dp),
        content = content,
    )
}
