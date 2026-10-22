package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** Grey placeholder block shown while content loads. */
@Composable
fun SkeletonBlock(height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.height(height).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small))
}
