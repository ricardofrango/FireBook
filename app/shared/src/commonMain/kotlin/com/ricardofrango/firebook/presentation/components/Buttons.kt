package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

private val ButtonHeight = 56.dp
private val ButtonPadding = PaddingValues(horizontal = 24.dp)

/** Main action of a screen (one per screen). While [loading], shows a spinner next to the text and keeps its width. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingDescription: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = { if (!loading) onClick() },
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = ButtonPadding,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            // While loading, the button keeps its look; clicks are ignored above
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        ),
        modifier = modifier
            .height(ButtonHeight)
            .focusRing(interactionSource, MaterialTheme.colorScheme.primary)
            .semantics { if (loading && loadingDescription != null) stateDescription = loadingDescription },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f),
                )
            }
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Secondary action: 1dp outline, primary text. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = ButtonPadding,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        interactionSource = interactionSource,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        modifier = modifier
            .height(ButtonHeight)
            .focusRing(interactionSource, MaterialTheme.colorScheme.primary),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Underlined text action, for example "forgot password". At least 48dp tall, so it stays easy to tap. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 12.dp),
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .focusRing(interactionSource, MaterialTheme.colorScheme.primary),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            // Disabled links lose the underline, as in the design
            textDecoration = if (enabled) TextDecoration.Underline else null,
        )
    }
}

/** Keyboard focus ring of the design: 3dp, 2dp away from the control. */
@Composable
fun Modifier.focusRing(interactionSource: MutableInteractionSource, color: Color): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    if (!focused) return this
    return drawWithContent {
        drawContent()
        val stroke = 3.dp.toPx()
        val inset = 2.dp.toPx() + stroke / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(-inset, -inset),
            size = Size(size.width + inset * 2, size.height + inset * 2),
            cornerRadius = CornerRadius(12.dp.toPx() + inset),
            style = Stroke(stroke),
        )
    }
}
