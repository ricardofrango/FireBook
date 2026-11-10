package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.presentation.theme.FireBookIcons

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * A date typed as "dd/mm/aaaa", or chosen in a calendar from the button on the right. The calendar starts on the
 * typed date and, with [pastOnly], does not offer days after today.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    chooseDescription: String,
    confirmText: String,
    dismissText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorMessage: String? = null,
    pastOnly: Boolean = true,
) {
    var picking by remember { mutableStateOf(false) }
    FireBookTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        enabled = enabled,
        isError = errorMessage != null,
        errorMessage = errorMessage,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        trailing = {
            IconButton(onClick = { picking = true }, enabled = enabled) {
                Icon(FireBookIcons.Calendar, contentDescription = chooseDescription, modifier = Modifier.size(20.dp))
            }
        },
        minHeight = 56.dp,
        modifier = modifier,
    )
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
