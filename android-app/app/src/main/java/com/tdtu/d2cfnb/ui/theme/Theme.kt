package com.tdtu.d2cfnb.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TerracottaPrimary = Color(0xFFC84B31)
val TerracottaDark = Color(0xFF9A2F19)
val AmberSecondary = Color(0xFFE07A2F)
val WarmCreamBg = Color(0xFFFFFBF7)
val SurfaceWhite = Color(0xFFFFFFFF)
val SoftSandSurface = Color(0xFFF6EFE8)
val InkPrimary = Color(0xFF1F1B18)
val InkSecondary = Color(0xFF6B5E57)
val HerbGreen = Color(0xFF2E7D32)
val HerbGreenBg = Color(0xFFE8F5E9)
val AlertRed = Color(0xFFC62828)
val AlertRedBg = Color(0xFFFFEBEE)
val KitchenWarnBg = Color(0xFFFFF3CD)
val KitchenWarnBorder = Color(0xFFFF8F00)
val TdtuNavy = Color(0xFF004B8D)

private val BepVietColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD3),
    onPrimaryContainer = TerracottaDark,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5CC),
    onSecondaryContainer = Color(0xFF4A2500),
    background = WarmCreamBg,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftSandSurface,
    onSurfaceVariant = InkSecondary,
    error = AlertRed,
    onError = Color.White
)

private val BepVietTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun BepVietTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BepVietColorScheme,
        typography = BepVietTypography,
        content = content
    )
}
