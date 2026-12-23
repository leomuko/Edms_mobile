package com.edmsplus.mobile.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale: 4, 8, 12, 16, 24, 32. Screen side padding is [lg]. */
@Immutable
class EdmsSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

/** Radius scale: small 8, medium 12 (cards, buttons, fields), tile 16, sheet 24. */
@Immutable
class EdmsShapes(
    val small: RoundedCornerShape = RoundedCornerShape(8.dp),
    val medium: RoundedCornerShape = RoundedCornerShape(12.dp),
    val tile: RoundedCornerShape = RoundedCornerShape(16.dp),
    val sheet: RoundedCornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
)

private val LocalColors = staticCompositionLocalOf { EdmsColors.Light }
private val LocalTypography = staticCompositionLocalOf<EdmsTypography> { error("EdmsTheme is missing") }
private val LocalSpacing = staticCompositionLocalOf { EdmsSpacing() }
private val LocalShapes = staticCompositionLocalOf { EdmsShapes() }

/** Access to the design tokens: `EdmsTheme.colors.primary`, `EdmsTheme.typography.body`, `EdmsTheme.spacing.lg`. */
object EdmsTheme {
    val colors: EdmsColors
        @Composable @ReadOnlyComposable get() = LocalColors.current
    val typography: EdmsTypography
        @Composable @ReadOnlyComposable get() = LocalTypography.current
    val spacing: EdmsSpacing
        @Composable @ReadOnlyComposable get() = LocalSpacing.current
    val shapes: EdmsShapes
        @Composable @ReadOnlyComposable get() = LocalShapes.current
}

/**
 * Applies the EDMS+ tokens and maps them onto Material 3, so stock Material parts (pickers, sheets, switches)
 * match. Pass `darkTheme` from the user's appearance preference; it defaults to the system setting.
 */
@Composable
fun EdmsTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) EdmsColors.Dark else EdmsColors.Light
    val typography = rememberEdmsTypography()
    val shapes = EdmsShapes()

    CompositionLocalProvider(
        LocalColors provides colors,
        LocalTypography provides typography,
        LocalSpacing provides EdmsSpacing(),
        LocalShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterial(),
            typography = typography.toMaterial(),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(4.dp),
                small = shapes.small,
                medium = shapes.medium,
                large = shapes.tile,
                extraLarge = shapes.sheet,
            ),
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colors.text,
                LocalTextStyle provides typography.body,
                content = content,
            )
        }
    }
}

private fun EdmsColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = primaryContainer,
        onSecondaryContainer = onPrimaryContainer,
        tertiary = primary,
        onTertiary = onPrimary,
        tertiaryContainer = primaryContainer,
        onTertiaryContainer = onPrimaryContainer,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = raised,
        onSurfaceVariant = textMuted,
        surfaceTint = primary,
        inverseSurface = text,
        inverseOnSurface = background,
        inversePrimary = primary,
        outline = textMuted,
        outlineVariant = border,
        error = dangerSolid,
        onError = onDangerSolid,
        errorContainer = danger.container,
        onErrorContainer = danger.content,
        scrim = scrim,
        surfaceBright = surface,
        surfaceDim = background,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
    )
}

private fun EdmsTypography.toMaterial() = Typography(
    displayLarge = display, displayMedium = display, displaySmall = display,
    headlineLarge = title, headlineMedium = title, headlineSmall = heading,
    titleLarge = title, titleMedium = subheading, titleSmall = bodyStrong,
    bodyLarge = body, bodyMedium = body, bodySmall = bodySmall,
    labelLarge = button, labelMedium = label, labelSmall = overline,
)
