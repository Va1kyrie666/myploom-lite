package com.va1kyrie.myploomlite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val PloomBg = Color(0xFF111214)
val PloomSurface = Color(0xFF1A1C1F)
val PloomSurfaceHigh = Color(0xFF24262A)
val PloomOutline = Color(0xFF34363A)
val PloomGold = Color(0xFFDAB574)
val PloomGoldSoft = Color(0xFFF1D7A2)
val PloomText = Color(0xFFF4F1EB)
val PloomMuted = Color(0xFFA5A7AA)
val PloomGreen = Color(0xFF76CDA2)
val PloomRed = Color(0xFFF08C89)

private val Scheme = darkColorScheme(
    primary = PloomGold,
    onPrimary = Color(0xFF211A0E),
    secondary = PloomGoldSoft,
    background = PloomBg,
    onBackground = PloomText,
    surface = PloomSurface,
    onSurface = PloomText,
    surfaceVariant = PloomSurfaceHigh,
    onSurfaceVariant = PloomMuted,
    outlineVariant = PloomOutline,
    error = PloomRed
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun PloomTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}
