package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ricardofrango.firebook.presentation.theme.FireBookIcons

/** The flame mark: an orange-red rounded square with the flame. Decorative; the wordmark next to it names the app. */
@Composable
fun FireBookMark(size: Dp, cornerRadius: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            FireBookIcons.Flame,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiary,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}

/** Flame mark plus the "FireBook" wordmark. */
@Composable
fun FireBookLogo(
    markSize: Dp,
    markCornerRadius: Dp,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(markSize / 4),
    ) {
        FireBookMark(markSize, markCornerRadius)
        Text(
            "FireBook",
            style = MaterialTheme.typography.titleLarge.merge(
                TextStyle(fontSize = fontSize, lineHeight = lineHeight, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            ),
            color = color,
        )
    }
}
