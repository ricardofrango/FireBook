package com.ricardofrango.firebook.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.extinguisher_agent_co2
import firebook.app.shared.generated.resources.extinguisher_agent_foam
import firebook.app.shared.generated.resources.extinguisher_agent_other
import firebook.app.shared.generated.resources.extinguisher_agent_powder_abc
import firebook.app.shared.generated.resources.extinguisher_agent_powder_bc
import firebook.app.shared.generated.resources.extinguisher_agent_water
import firebook.app.shared.generated.resources.extinguisher_agent_water_additive
import firebook.app.shared.generated.resources.extinguisher_charge_due_soon
import firebook.app.shared.generated.resources.extinguisher_charge_overdue
import firebook.app.shared.generated.resources.extinguisher_due_ok
import firebook.app.shared.generated.resources.extinguisher_due_overdue
import firebook.app.shared.generated.resources.extinguisher_due_soon
import firebook.app.shared.generated.resources.extinguisher_hydraulic_test_due_soon
import firebook.app.shared.generated.resources.extinguisher_hydraulic_test_overdue
import firebook.app.shared.generated.resources.extinguisher_status_active
import firebook.app.shared.generated.resources.extinguisher_status_removed
import firebook.app.shared.generated.resources.extinguisher_status_replaced
import firebook.app.shared.generated.resources.extinguisher_status_scrapped
import firebook.app.shared.generated.resources.extinguisher_status_transferred
import firebook.app.shared.generated.resources.extinguisher_unit_kg
import firebook.app.shared.generated.resources.extinguisher_unit_litres
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

fun ExtinguisherAgent.label(): StringResource = when (this) {
    ExtinguisherAgent.POWDER_ABC -> Res.string.extinguisher_agent_powder_abc
    ExtinguisherAgent.POWDER_BC -> Res.string.extinguisher_agent_powder_bc
    ExtinguisherAgent.CO2 -> Res.string.extinguisher_agent_co2
    ExtinguisherAgent.WATER -> Res.string.extinguisher_agent_water
    ExtinguisherAgent.WATER_ADDITIVE -> Res.string.extinguisher_agent_water_additive
    ExtinguisherAgent.FOAM -> Res.string.extinguisher_agent_foam
    ExtinguisherAgent.OTHER -> Res.string.extinguisher_agent_other
}

fun CapacityUnit.label(): StringResource = when (this) {
    CapacityUnit.KG -> Res.string.extinguisher_unit_kg
    CapacityUnit.LITRES -> Res.string.extinguisher_unit_litres
}

fun ExtinguisherStatus.label(): StringResource = when (this) {
    ExtinguisherStatus.ACTIVE -> Res.string.extinguisher_status_active
    ExtinguisherStatus.REMOVED -> Res.string.extinguisher_status_removed
    ExtinguisherStatus.REPLACED -> Res.string.extinguisher_status_replaced
    ExtinguisherStatus.SCRAPPED -> Res.string.extinguisher_status_scrapped
    ExtinguisherStatus.TRANSFERRED -> Res.string.extinguisher_status_transferred
}

/** "9,8": a measure the Portuguese way, with a comma and without a needless ",0". */
fun formatDecimal(value: Double): String {
    val hundredths = kotlin.math.round(value * 100).toLong()
    val whole = hundredths / 100
    val fraction = hundredths % 100
    return when {
        fraction == 0L -> whole.toString()
        fraction % 10 == 0L -> "$whole,${fraction / 10}"
        else -> "$whole,${fraction.toString().padStart(2, '0')}"
    }
}

/** "Pó ABC" or, for "Outro", the description typed in. */
@Composable
fun agentText(agent: ExtinguisherAgent, description: String?): String =
    if (agent == ExtinguisherAgent.OTHER && !description.isNullOrBlank()) description else stringResource(agent.label())

/** "6 kg", or null without a capacity. */
@Composable
fun capacityText(capacity: Double?, unit: CapacityUnit?): String? =
    if (capacity != null && unit != null) "${formatDecimal(capacity)} ${stringResource(unit.label())}" else null

/** "Pó ABC · 6 kg". */
@Composable
fun typeLine(agent: ExtinguisherAgent, description: String?, capacity: Double?, unit: CapacityUnit?): String =
    listOfNotNull(agentText(agent, description), capacityText(capacity, unit)).joinToString(" · ")

/** "Piso 0 · Junto à saída de emergência": where the extinguisher is, in a line. */
fun locationLine(building: String?, block: String?, floor: String?, zone: String?, detail: String?): String =
    listOf(placeSummary(building, block, floor, zone), detail.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")

fun ExtinguisherSummary.locationLine(): String = locationLine(building, block, floor, zone, locationDetail)

/** Status chip. Each status has its own icon and text, not only a color (see the design's legend). */
@Composable
fun ExtinguisherStatusChip(status: ExtinguisherStatus) {
    val colors = MaterialTheme.colorScheme
    val text = stringResource(status.label())
    when (status) {
        ExtinguisherStatus.ACTIVE -> IconChip(text, FireBookIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
        ExtinguisherStatus.REMOVED -> IconChip(text, FireBookIcons.Pause, Color.Transparent, colors.onSurface, border = colors.outline)
        ExtinguisherStatus.REPLACED -> IconChip(text, FireBookIcons.Swap, colors.surfaceVariant, colors.onSurfaceVariant)
        ExtinguisherStatus.SCRAPPED -> IconChip(text, FireBookIcons.Close, colors.errorContainer, colors.onErrorContainer)
        ExtinguisherStatus.TRANSFERRED -> IconChip(text, FireBookIcons.ArrowRight, Color.Transparent, colors.primary, border = colors.primary)
    }
}

/**
 * Warnings shown with an extinguisher in service: "Prova hidráulica a vencer", "Carregamento vencido". Nothing
 * when both are up to date or unknown.
 */
@Composable
fun DueTags(nextHydraulicTest: Due, nextCharge: Due) {
    DueTag(nextHydraulicTest.status, Res.string.extinguisher_hydraulic_test_due_soon, Res.string.extinguisher_hydraulic_test_overdue)
    DueTag(nextCharge.status, Res.string.extinguisher_charge_due_soon, Res.string.extinguisher_charge_overdue)
}

@Composable
private fun DueTag(status: DueStatus, dueSoon: StringResource, overdue: StringResource) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        DueStatus.DUE_SOON -> IconChip(stringResource(dueSoon), FireBookIcons.Warning, colors.tertiaryContainer, colors.onTertiaryContainer)
        DueStatus.OVERDUE -> IconChip(stringResource(overdue), FireBookIcons.Overdue, colors.errorContainer, colors.onErrorContainer)
        DueStatus.OK, DueStatus.UNKNOWN -> Unit
    }
}

/** Next to a date in the details: "Em dia", "A vencer em janeiro de 2027", or "Vencido". */
@Composable
fun DueChip(due: Due) {
    val colors = MaterialTheme.colorScheme
    when (due.status) {
        DueStatus.OK -> IconChip(stringResource(Res.string.extinguisher_due_ok), FireBookIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
        DueStatus.DUE_SOON -> {
            val date = due.date ?: return
            IconChip(
                stringResource(Res.string.extinguisher_due_soon, stringResource(monthName(date.month)), date.year),
                FireBookIcons.Warning,
                colors.tertiaryContainer,
                colors.onTertiaryContainer,
            )
        }
        DueStatus.OVERDUE -> IconChip(stringResource(Res.string.extinguisher_due_overdue), FireBookIcons.Overdue, colors.errorContainer, colors.onErrorContainer)
        DueStatus.UNKNOWN -> Unit
    }
}

/** Small rounded label with an icon before the text. */
@Composable
fun IconChip(text: String, icon: ImageVector, container: Color, content: Color, border: Color? = null) {
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = Modifier
            .background(container, shape)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = content, maxLines = 1)
    }
}
