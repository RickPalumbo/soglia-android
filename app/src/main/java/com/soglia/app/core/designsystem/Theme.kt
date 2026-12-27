package com.soglia.app.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SogliaDarkColorScheme = darkColorScheme(
    primary = EmeraldFocus,
    onPrimary = ObsidianBackground,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldFocusSoft,
    secondary = AmberPause,
    onSecondary = ObsidianBackground,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberPauseSoft,
    tertiary = IndigoDeep,
    onTertiary = TextPrimary,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = IndigoDeepSoft,
    error = CoralHard,
    onError = TextPrimary,
    errorContainer = CoralContainer,
    onErrorContainer = CoralHardSoft,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle
)

private val SogliaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/**
 * Expressive physics-based spring specs used for spatial & effect transitions.
 * (Material 3 1.4.0 for compileSdk 36 keeps MaterialExpressiveTheme internal;
 *  Material 3 1.5.0 stable requires compileSdk 37.)
 */
object SogliaMotion {
    fun <T> spatialSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> effectsSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

@Composable
fun SogliaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SogliaDarkColorScheme,
        typography = SogliaTypography,
        shapes = SogliaShapes,
        content = content
    )
}
