package com.ricardofrango.firebook.presentation.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/** From this width (tablets, desktop browsers) screens use their wide layout: navigation rail, side panels. */
val WideLayoutMinWidth = 840.dp

/**
 * True when the window is at least [WideLayoutMinWidth] wide. Set by the signed-in navigation shell, so screens
 * inside it pick their layout from the window, not from the space left next to the navigation rail.
 */
val LocalWideLayout = compositionLocalOf { false }
