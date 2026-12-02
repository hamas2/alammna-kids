package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AlammnaDarkColorScheme = darkColorScheme(
    primary = SkyBlue,
    onPrimary = Color(0xFF041C2C),
    primaryContainer = SkyBlueDark,
    onPrimaryContainer = TextPrimary,
    secondary = WarmAmber,
    onSecondary = Color(0xFF221400),
    secondaryContainer = WarmAmberSoft,
    onSecondaryContainer = WarmAmber,
    tertiary = EmeraldGreen,
    onTertiary = Color(0xFF022015),
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceBorder,
    error = AlertRed,
    onError = Color.White,
)

private val AlammnaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AlammnaKidsTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AlammnaDarkColorScheme,
            typography = AppTypography,
            shapes = AlammnaShapes,
            content = content,
        )
    }
}
