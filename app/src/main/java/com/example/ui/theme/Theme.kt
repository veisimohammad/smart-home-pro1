package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class SmartHomeExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val critical: Color,
    val criticalContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val cardBorder: Color,
    val cardSurface: Color,
    val cardElevated: Color
)

private val DarkExtendedColors = SmartHomeExtendedColors(
    success = EmeraldGreen,
    successContainer = EmeraldContainerDark,
    warning = AmberWarning,
    warningContainer = AmberContainerDark,
    critical = CriticalRed,
    criticalContainer = CriticalContainerDark,
    info = ElectricBlueLight,
    infoContainer = InfoBlueContainerDark,
    cyan = CyanAccent,
    cyanContainer = CyanContainerDark,
    cardBorder = BorderDark,
    cardSurface = SurfaceCardDark,
    cardElevated = SurfaceElevatedDark
)

private val LightExtendedColors = SmartHomeExtendedColors(
    success = EmeraldDark,
    successContainer = EmeraldContainerLight,
    warning = AmberDark,
    warningContainer = AmberContainerLight,
    critical = CriticalRedDark,
    criticalContainer = CriticalContainerLight,
    info = ElectricBlue,
    infoContainer = InfoBlueContainerLight,
    cyan = CyanDark,
    cyanContainer = CyanContainerLight,
    cardBorder = BorderLight,
    cardSurface = CleanWhite,
    cardElevated = SurfaceElevatedLight
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlueLight,
    onPrimary = Color.White,
    primaryContainer = InfoBlueContainerDark,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = CyanAccent,
    onSecondary = MidnightNavy,
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = Color(0xFFA5F3FC),
    tertiary = EmeraldGreen,
    onTertiary = MidnightNavy,
    background = MidnightNavy,
    onBackground = TextPrimaryDark,
    surface = SurfaceCardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark,
    outlineVariant = Color(0xFF1E293B),
    error = CriticalRed,
    onError = Color.White,
    errorContainer = CriticalContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = InfoBlueContainerLight,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = CyanDark,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = EmeraldDark,
    onTertiary = Color.White,
    background = SoftGrayBg,
    onBackground = DeepNavyText,
    surface = CleanWhite,
    onSurface = DeepNavyText,
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = SlateTextLight,
    outline = BorderLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = CriticalRedDark,
    onError = Color.White,
    errorContainer = CriticalContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

val SmartHomeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object SmartHomeThemeTokens {
    val colors: SmartHomeExtendedColors
        @Composable get() = LocalExtendedColors.current
}

@Composable
fun SmartHomeProTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalExtendedColors provides extended,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SmartHomeTypography,
            shapes = SmartHomeShapes,
            content = content
        )
    }
}
