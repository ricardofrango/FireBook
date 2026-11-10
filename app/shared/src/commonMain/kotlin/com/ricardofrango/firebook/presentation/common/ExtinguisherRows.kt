package com.ricardofrango.firebook.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.extinguishers_column_capacity
import firebook.app.shared.generated.resources.extinguishers_column_location
import firebook.app.shared.generated.resources.extinguishers_column_next_test
import firebook.app.shared.generated.resources.extinguishers_column_number
import firebook.app.shared.generated.resources.extinguishers_column_status
import firebook.app.shared.generated.resources.extinguishers_column_type
import org.jetbrains.compose.resources.stringResource

/** Due warnings only matter while the extinguisher is in the installation's service. */
private val ExtinguisherSummary.showsDue get() = status == ExtinguisherStatus.ACTIVE

/**
 * An extinguisher on phones: bold number, type and capacity, location, and its warnings. The status shows on the
 * right unless it is active (see the design).
 */
@Composable
fun ExtinguisherListRow(extinguisher: ExtinguisherSummary, onClick: () -> Unit, divider: Boolean = true) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(Res.string.extinguisher_number, extinguisher.number),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                SecondaryLine(typeLine(extinguisher.agent, extinguisher.agentDescription, extinguisher.capacity, extinguisher.capacityUnit))
                val location = extinguisher.transferredTo?.name ?: extinguisher.locationLine()
                if (location.isNotBlank()) SecondaryLine(location)
                if (extinguisher.showsDue) {
                    FlowRow(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DueTags(extinguisher.nextHydraulicTest, extinguisher.nextCharge)
                    }
                }
            }
            if (extinguisher.status != ExtinguisherStatus.ACTIVE) ExtinguisherStatusChip(extinguisher.status)
            Chevron(Modifier.align(Alignment.CenterVertically))
        }
        if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SecondaryLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * Header of the extinguisher table on wide screens. [compact] is the short version in the installation details:
 * number, type and capacity, location, and status.
 */
@Composable
fun ExtinguisherTableHeader(compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderCell(stringResource(Res.string.extinguishers_column_number), NUMBER_WEIGHT)
        if (compact) {
            HeaderCell(stringResource(Res.string.extinguishers_column_type) + " · " + stringResource(Res.string.extinguishers_column_capacity), TYPE_WEIGHT + CAPACITY_WEIGHT)
        } else {
            HeaderCell(stringResource(Res.string.extinguishers_column_type), TYPE_WEIGHT)
            HeaderCell(stringResource(Res.string.extinguishers_column_capacity), CAPACITY_WEIGHT)
        }
        HeaderCell(stringResource(Res.string.extinguishers_column_location), LOCATION_WEIGHT)
        if (!compact) HeaderCell(stringResource(Res.string.extinguishers_column_next_test), NEXT_TEST_WEIGHT)
        HeaderCell(stringResource(Res.string.extinguishers_column_status), STATUS_WEIGHT)
        Spacer(Modifier.width(CHEVRON_SIZE))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** An extinguisher in the table on wide screens. The warnings sit under the next test date ([compact]: the status). */
@Composable
fun ExtinguisherTableRow(extinguisher: ExtinguisherSummary, compact: Boolean, onClick: () -> Unit) {
    val text = MaterialTheme.colorScheme.onSurface
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        TableRow {
            Text(extinguisher.number, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = text, modifier = Modifier.weight(NUMBER_WEIGHT))
            if (compact) {
                Cell(typeLine(extinguisher.agent, extinguisher.agentDescription, extinguisher.capacity, extinguisher.capacityUnit), TYPE_WEIGHT + CAPACITY_WEIGHT)
            } else {
                Cell(agentText(extinguisher.agent, extinguisher.agentDescription), TYPE_WEIGHT)
                Cell(capacityText(extinguisher.capacity, extinguisher.capacityUnit) ?: "—", CAPACITY_WEIGHT)
            }
            Cell(extinguisher.transferredTo?.name ?: extinguisher.locationLine().ifBlank { "—" }, LOCATION_WEIGHT)
            if (!compact) {
                Column(modifier = Modifier.weight(NEXT_TEST_WEIGHT), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        extinguisher.nextHydraulicTest.date?.takeIf { extinguisher.showsDue }?.format() ?: "—",
                        style = MaterialTheme.typography.bodyLarge,
                        color = text,
                    )
                    if (extinguisher.showsDue) DueTags(extinguisher.nextHydraulicTest, extinguisher.nextCharge)
                }
            }
            Column(modifier = Modifier.weight(STATUS_WEIGHT), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ExtinguisherStatusChip(extinguisher.status)
                if (compact && extinguisher.showsDue) DueTags(extinguisher.nextHydraulicTest, extinguisher.nextCharge)
            }
            Chevron()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun ExtinguisherSkeletonTableRow() {
    Column {
        TableRow {
            SkeletonBlock(16.dp, Modifier.weight(NUMBER_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(TYPE_WEIGHT + CAPACITY_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(LOCATION_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(NEXT_TEST_WEIGHT))
            Box(modifier = Modifier.weight(STATUS_WEIGHT)) { SkeletonBlock(24.dp, Modifier.fillMaxWidth(0.6f)) }
            Spacer(Modifier.width(CHEVRON_SIZE))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun ExtinguisherSkeletonListRow() {
    Column {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.3f))
            SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.7f))
            SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.5f))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** ">" at the end of a row that opens the extinguisher. */
@Composable
private fun Chevron(modifier: Modifier = Modifier) {
    Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.size(CHEVRON_SIZE))
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun RowScope.Cell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(weight))
}

@Composable
private fun TableRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

// Column widths from the design: .6fr 1fr .9fr 2.2fr 1.7fr 1.5fr
private const val NUMBER_WEIGHT = 0.6f
private const val TYPE_WEIGHT = 1f
private const val CAPACITY_WEIGHT = 0.9f
private const val LOCATION_WEIGHT = 2.2f
private const val NEXT_TEST_WEIGHT = 1.7f
private const val STATUS_WEIGHT = 1.5f
private val CHEVRON_SIZE = 20.dp
