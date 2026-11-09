package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.company_name
import org.jetbrains.compose.resources.stringResource

/**
 * Left panel of the wide sign-in layouts (login, forced password change). Always the brand navy, also in dark
 * theme, so the white text keeps its contrast.
 */
@Composable
fun BrandPanel(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(BrandNavy).clipToBounds()) {
        Icon(
            FireBookIcons.Flame,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.size(420.dp).align(Alignment.BottomEnd).offset(x = 80.dp, y = 60.dp),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(56.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            FireBookLogo(
                markSize = 56.dp,
                markCornerRadius = 16.dp,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                color = Color.White,
            )
            Text(
                stringResource(Res.string.company_name),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

private val BrandNavy = Color(0xFF1D3557)
