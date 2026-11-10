package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.ricardofrango.firebook.presentation.theme.FireBookIcons

/**
 * A select in the style of [FireBookTextField]: the label inside the box, the chosen option (or [placeholder])
 * below it, and a menu of [options] on click.
 */
@Composable
fun <T> FireBookSelectField(
    label: String,
    selected: T?,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String? = null,
    height: androidx.compose.ui.unit.Dp = 64.dp,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val (borderWidth, borderColor) = when {
        isError -> 2.dp to colors.error
        expanded -> 2.dp to colors.primary
        else -> 1.dp to colors.outline
    }
    val valueText = selected?.let { optionLabel(it) }

    Column(modifier = modifier) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = height)
                    .alpha(if (enabled) 1f else 0.5f)
                    .background(colors.surface, MaterialTheme.shapes.medium)
                    .border(borderWidth, borderColor, MaterialTheme.shapes.medium)
                    .focusRing(interactionSource, colors.primary)
                    .clickable(
                        enabled = enabled,
                        role = Role.DropdownList,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { expanded = true },
                    )
                    .semantics {
                        stateDescription = valueText ?: placeholder
                        if (isError && errorMessage != null) error(errorMessage)
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (isError) colors.error else colors.onSurfaceVariant)
                    Text(
                        valueText ?: placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (valueText != null) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(FireBookIcons.ChevronDown, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.surface,
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option), style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                        trailingIcon = if (option == selected) {
                            { Icon(FireBookIcons.Check, contentDescription = null, tint = colors.primary) }
                        } else {
                            null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        if (isError && errorMessage != null) {
            FieldMessage(errorMessage, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** A label with a switch on the right, 56dp tall; the whole row toggles. */
@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Long labels wrap instead of running into the switch
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.primary,
                checkedThumbColor = colors.onPrimary,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedThumbColor = colors.outline,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}
