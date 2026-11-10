package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.presentation.theme.FireBookIcons

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * A date chosen only in a calendar, never typed: the field opens the calendar on click and shows the date as
 * "dd/mm/aaaa" (or [placeholder]). [clearDescription] labels the button that empties it. The calendar starts on the
 * chosen date and, with [pastOnly], does not offer days after today.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    clearDescription: String,
    confirmText: String,
    dismissText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorMessage: String? = null,
    pastOnly: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    var picking by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val (borderWidth, borderColor) = when {
        errorMessage != null -> 2.dp to colors.error
        picking -> 2.dp to colors.primary
        else -> 1.dp to colors.outline
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .alpha(if (enabled) 1f else 0.5f)
                .background(colors.surface, MaterialTheme.shapes.medium)
                .border(borderWidth, borderColor, MaterialTheme.shapes.medium)
                .focusRing(interactionSource, colors.primary)
                .clickable(enabled = enabled, role = Role.Button, interactionSource = interactionSource, indication = null) { picking = true }
                .semantics {
                    stateDescription = value.ifEmpty { placeholder }
                    if (errorMessage != null) error(errorMessage)
                }
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (errorMessage != null) colors.error else colors.onSurfaceVariant)
                Text(
                    value.ifEmpty { placeholder },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value.isNotEmpty()) colors.onSurface else colors.onSurfaceVariant,
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, enabled = enabled) {
                    Icon(FireBookIcons.Close, contentDescription = "$clearDescription — $label", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Icon(FireBookIcons.Calendar, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp).size(20.dp))
        }
        if (errorMessage != null) FieldMessage(errorMessage, modifier = Modifier.padding(top = 6.dp))
    }

    if (picking) {
        val today = remember { CalendarDate.today().epochDay }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = CalendarDate.parse(value)?.let { it.epochDay * MILLIS_PER_DAY },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = !pastOnly || utcTimeMillis / MILLIS_PER_DAY <= today
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onValueChange(CalendarDate.ofEpochDay(it.floorDiv(MILLIS_PER_DAY)).format()) }
                        picking = false
                    },
                ) { Text(confirmText, style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(dismissText, style = MaterialTheme.typography.labelLarge) } },
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}
