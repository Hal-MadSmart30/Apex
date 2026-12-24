package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CockpitColors(
    val isDark: Boolean,
    val gaugeTrack: Color,
    val gaugeTickDim: Color,
    val gaugeTickBright: Color,
    val speedNormal: Color,
    val speedCruise: Color,
    val speedDanger: Color,
    val statusGood: Color,
    val statusGoodContainer: Color,
    val statusWarn: Color,
    val statusWarnContainer: Color,
    val statusError: Color,
    val statusErrorContainer: Color,
    val bezelBorder: Color,
    val podSurface: Color,
    val podSurfaceElevated: Color,
)

private val DefaultNightCockpitColors = CockpitColors(
    isDark = true,
    gaugeTrack = Color(0xFF1A222C),
    gaugeTickDim = DimTick,
    gaugeTickBright = IvoryText,
    speedNormal = ElectricCyan,
    speedCruise = SignalAmber,
    speedDanger = CrimsonRedline,
    statusGood = EmeraldLock,
    statusGoodContainer = EmeraldContainer,
    statusWarn = SignalAmber,
    statusWarnContainer = AmberContainer,
    statusError = CrimsonRedline,
    statusErrorContainer = CrimsonContainer,
    bezelBorder = HairlineBorder,
    podSurface = CarbonSurface,
    podSurfaceElevated = SlateContainer,
)

val LocalCockpitColors = staticCompositionLocalOf { DefaultNightCockpitColors }

val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun SpeedometerTheme.toColorScheme(): ColorScheme {
    val onAccent = if (isDark) Color(0xFF06090D) else Color.White
    val primaryContainerColor = primaryAccent.copy(alpha = if (isDark) 0.18f else 0.14f)
    val secondaryContainerColor = secondaryAccent.copy(alpha = if (isDark) 0.18f else 0.14f)
    val errorContainerColor = dangerAccent.copy(alpha = if (isDark) 0.20f else 0.14f)

    return if (isDark) {
        darkColorScheme(
            primary = primaryAccent,
            onPrimary = onAccent,
            primaryContainer = primaryContainerColor,
            onPrimaryContainer = primaryAccent,
            secondary = secondaryAccent,
            onSecondary = onAccent,
            secondaryContainer = secondaryContainerColor,
            onSecondaryContainer = secondaryAccent,
            tertiary = EmeraldLock,
            onTertiary = ObsidianBg,
            tertiaryContainer = EmeraldContainer,
            onTertiaryContainer = EmeraldLock,
            error = dangerAccent,
            onError = IvoryText,
            errorContainer = errorContainerColor,
            onErrorContainer = dangerAccent,
            background = backgroundColor,
            onBackground = textPrimary,
            surface = surfaceColor,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevatedColor,
            onSurfaceVariant = textMuted,
            surfaceContainerLowest = backgroundColor,
            surfaceContainerLow = surfaceColor,
            surfaceContainer = surfaceElevatedColor,
            surfaceContainerHigh = surfaceElevatedColor,
            surfaceContainerHighest = borderColor,
            outline = borderColor,
            outlineVariant = borderColor.copy(alpha = 0.6f),
        )
    } else {
        lightColorScheme(
            primary = primaryAccent,
            onPrimary = Color.White,
            primaryContainer = CyanDayContainer,
            onPrimaryContainer = Color(0xFF075985),
            secondary = secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = AmberDayContainer,
            onSecondaryContainer = Color(0xFF92400E),
            tertiary = EmeraldDay,
            onTertiary = Color.White,
            tertiaryContainer = EmeraldDayContainer,
            onTertiaryContainer = Color(0xFF065F46),
            error = dangerAccent,
            onError = Color.White,
            errorContainer = CrimsonDayContainer,
            onErrorContainer = Color(0xFF991B1B),
            background = backgroundColor,
            onBackground = textPrimary,
            surface = surfaceColor,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevatedColor,
            onSurfaceVariant = textMuted,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = backgroundColor,
            surfaceContainer = surfaceElevatedColor,
            surfaceContainerHigh = DaylightHigh,
            surfaceContainerHighest = borderColor,
            outline = borderColor,
            outlineVariant = Color(0xFFE2E8F0),
        )
    }
}

private fun SpeedometerTheme.toCockpitColors(): CockpitColors {
    return CockpitColors(
        isDark = isDark,
        gaugeTrack = dialTrackColor,
        gaugeTickDim = dialTickMinorColor,
        gaugeTickBright = dialTickMajorColor,
        speedNormal = primaryAccent,
        speedCruise = secondaryAccent,
        speedDanger = dangerAccent,
        statusGood = if (isDark) EmeraldLock else EmeraldDay,
        statusGoodContainer = if (isDark) EmeraldContainer else EmeraldDayContainer,
        statusWarn = secondaryAccent,
        statusWarnContainer = secondaryAccent.copy(alpha = if (isDark) 0.18f else 0.14f),
        statusError = dangerAccent,
        statusErrorContainer = dangerAccent.copy(alpha = if (isDark) 0.20f else 0.14f),
        bezelBorder = borderColor,
        podSurface = surfaceColor,
        podSurfaceElevated = surfaceElevatedColor,
    )
}

@Composable
fun ApexTheme(
    speedometerTheme: SpeedometerTheme = SpeedometerThemes.NightMinimal,
    content: @Composable () -> Unit,
) {
    val colorScheme = speedometerTheme.toColorScheme()
    val cockpitColors = speedometerTheme.toCockpitColors()

    CompositionLocalProvider(
        LocalSpeedometerTheme provides speedometerTheme,
        LocalCockpitColors provides cockpitColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApexTypography,
            shapes = ApexShapes,
            content = content,
        )
    }
}
