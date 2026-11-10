package com.ricardofrango.firebook.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.presentation.main.SCREEN_TRANSITION_MILLIS
import com.ricardofrango.firebook.presentation.theme.FireBookIcons

/**
 * Closes a [FormSheet]. On wide screens the side panel slides out first, then `onClosed` runs; on phones at once
 * (the screen change slides instead).
 */
class FormSheetController {
    internal val visibility = MutableTransitionState(false).apply { targetState = true }
    internal var wide = false
    internal var onClosed: () -> Unit = {}

    fun close() {
        if (wide) visibility.targetState = false else onClosed()
    }
}

@Composable
fun rememberFormSheetController() = remember { FormSheetController() }

/**
 * A long form: full screen on phones, with a close button, the fields scrolling, and [footer] fixed at the bottom;
 * on wide screens a 480dp side panel over [background] that slides in from the right.
 */
@Composable
fun FormSheet(
    controller: FormSheetController,
    title: String,
    closeDescription: String,
    closeEnabled: Boolean,
    onClosed: () -> Unit,
    background: @Composable () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val wide = LocalWideLayout.current
    controller.wide = wide
    controller.onClosed = onClosed
    val visibility = controller.visibility
    LaunchedEffect(visibility.isIdle, visibility.currentState) {
        if (wide && visibility.isIdle && !visibility.currentState && !visibility.targetState) onClosed()
    }

    val header: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = controller::close, enabled = closeEnabled) {
                Icon(FireBookIcons.Close, contentDescription = closeDescription)
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
    }
    val body: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 24.dp else 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = if (wide) 24.dp else 20.dp, end = if (wide) 24.dp else 20.dp, top = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, if (wide) Alignment.End else Alignment.Start),
            content = footer,
        )
    }

    if (wide) {
        Box(modifier = Modifier.fillMaxSize()) {
            background()
            AnimatedVisibility(
                visibleState = visibility,
                enter = fadeIn(tween(SCREEN_TRANSITION_MILLIS)),
                exit = fadeOut(tween(SCREEN_TRANSITION_MILLIS)),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (closeEnabled) controller.close()
                            },
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(480.dp)
                            .fillMaxHeight()
                            .animateEnterExit(
                                enter = slideInHorizontally(tween(SCREEN_TRANSITION_MILLIS)) { it },
                                exit = slideOutHorizontally(tween(SCREEN_TRANSITION_MILLIS)) { it },
                            ),
                    ) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                        ) {
                            header()
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            body()
                        }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            header()
            body()
        }
    }
}

/** A group title inside a form: "Identificação", "Morada de faturação"… */
@Composable
fun FormGroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

/** Two fields side by side, the first [firstWeight] times as wide as the second's 1. */
@Composable
fun FieldPair(firstWeight: Float = 1f, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        first(Modifier.weight(firstWeight))
        second(Modifier.weight(1f))
    }
}
