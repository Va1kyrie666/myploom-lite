package com.va1kyrie.myploomlite.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val PloomBg = Color(0xFF0E0F12)
val PloomSurface = Color(0xFF17191E)
val PloomSurfaceHigh = Color(0xFF202329)
val PloomGold = Color(0xFFC9A227)
val PloomGoldSoft = Color(0xFFE8CB6A)
val PloomText = Color(0xFFF2F3F5)
val PloomMuted = Color(0xFF9AA0AA)
val PloomGreen = Color(0xFF4CAF7D)
val PloomRed = Color(0xFFE05B5B)

private val Scheme = darkColorScheme(
    primary = PloomGold,
    onPrimary = Color(0xFF161200),
    secondary = PloomGoldSoft,
    background = PloomBg,
    onBackground = PloomText,
    surface = PloomSurface,
    onSurface = PloomText,
    surfaceVariant = PloomSurfaceHigh,
    onSurfaceVariant = PloomMuted,
    error = PloomRed
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelSmall = TextStyle(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
)

@Composable
fun PloomTheme(content: @Composable () -> Unit) {
    // 强制深色（原本也是深色设备类 App）
    isSystemInDarkTheme()
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}
