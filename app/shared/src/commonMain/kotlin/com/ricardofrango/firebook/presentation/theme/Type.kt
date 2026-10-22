package com.ricardofrango.firebook.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.inter_bold
import firebook.app.shared.generated.resources.inter_medium
import firebook.app.shared.generated.resources.inter_regular
import firebook.app.shared.generated.resources.inter_semibold
import org.jetbrains.compose.resources.Font

/** Inter, bundled with the app so Android, iOS, and the web render the same text. */
@Composable
fun interFontFamily() = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_bold, FontWeight.Bold),
)

/** Type scale of the design system. Sizes in sp, line heights from the design. */
@Composable
fun fireBookTypography(): Typography {
    val inter = interFontFamily()
    fun style(size: Int, lineHeight: Int, weight: FontWeight) =
        TextStyle(fontFamily = inter, fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

    return Typography(
        displaySmall = style(32, 40, FontWeight.SemiBold),
        headlineLarge = style(32, 40, FontWeight.SemiBold),
        headlineMedium = style(28, 36, FontWeight.SemiBold),
        headlineSmall = style(24, 32, FontWeight.SemiBold),
        titleLarge = style(22, 28, FontWeight.SemiBold),
        titleMedium = style(16, 24, FontWeight.SemiBold),
        titleSmall = style(14, 20, FontWeight.SemiBold),
        bodyLarge = style(16, 24, FontWeight.Normal),
        bodyMedium = style(14, 20, FontWeight.Normal),
        bodySmall = style(12, 16, FontWeight.Normal),
        labelLarge = style(14, 20, FontWeight.SemiBold),
        labelMedium = style(12, 16, FontWeight.Medium),
        labelSmall = style(11, 16, FontWeight.Medium),
    )
}
