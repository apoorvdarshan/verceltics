package com.apoorvdarshan.verceltics.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.apoorvdarshan.verceltics.ui.screens.about.AboutAppearance

private fun ColorScheme.withLines(colors: LinesColors): ColorScheme = copy(
    primary = colors.lineHosting,
    onPrimary = colors.onLineHosting,
    primaryContainer = colors.surfaceRaised,
    onPrimaryContainer = colors.textPrimary,
    inversePrimary = colors.lineHosting,
    secondary = colors.textPrimary,
    onSecondary = colors.canvas,
    secondaryContainer = colors.surfaceRaised,
    onSecondaryContainer = colors.textPrimary,
    tertiary = colors.success,
    onTertiary = colors.canvas,
    tertiaryContainer = colors.surfaceRaised,
    onTertiaryContainer = colors.textPrimary,
    background = colors.canvas,
    onBackground = colors.textPrimary,
    surface = colors.surface,
    onSurface = colors.textPrimary,
    surfaceVariant = colors.surfaceRaised,
    onSurfaceVariant = colors.textSecondary,
    surfaceTint = Color.Transparent,
    surfaceBright = colors.surface,
    surfaceDim = colors.surface,
    surfaceContainerLowest = colors.canvas,
    surfaceContainerLow = colors.surface,
    surfaceContainer = colors.surface,
    surfaceContainerHigh = colors.surface,
    surfaceContainerHighest = colors.surfaceRaised,
    inverseSurface = colors.textPrimary,
    inverseOnSurface = colors.canvas,
    outline = colors.divider,
    outlineVariant = colors.divider,
    error = colors.danger,
    onError = colors.canvas,
    errorContainer = colors.surface,
    onErrorContainer = colors.textPrimary,
)

private val LightColors = lightColorScheme().withLines(LightLinesColors)
private val DarkColors = darkColorScheme().withLines(DarkLinesColors)

/** Shapes of the design system: capsules for controls, 22 for groups, 14 for controls inside them. */
object LinesShapes {
    val group = RoundedCornerShape(22.dp)
    val control: Shape = RoundedCornerShape(14.dp)
    val stop: Shape = RoundedCornerShape(12.dp)
    val capsule: Shape = CircleShape
}

private val VercelticsShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val LocalLinesColors = staticCompositionLocalOf { LightLinesColors }

/** Access to the design tokens, e.g. `Lines.colors.track` or `Lines.type.rowTitle`. */
object Lines {
    val colors: LinesColors
        @Composable @ReadOnlyComposable
        get() = LocalLinesColors.current
    val type: LinesType get() = VercelticsType
    val shapes: LinesShapes get() = LinesShapes
}

/** The resolved app appearance, including an explicit in-app Light or Dark override. */
val LocalVercelticsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun VercelticsTheme(
    appearance: AboutAppearance,
    content: @Composable () -> Unit,
) {
    VercelticsTheme(
        darkTheme = appearance.resolveDarkTheme(isSystemInDarkTheme()),
        content = content,
    )
}

@Composable
fun VercelticsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current

    if (!view.isInEditMode) {
        DisposableEffect(darkTheme) {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose { }
        }
    }

    CompositionLocalProvider(
        LocalVercelticsDarkTheme provides darkTheme,
        LocalLinesColors provides if (darkTheme) DarkLinesColors else LightLinesColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = VercelticsTypography,
            shapes = VercelticsShapes,
            content = content,
        )
    }
}

internal fun AboutAppearance.resolveDarkTheme(systemDarkTheme: Boolean): Boolean = when (this) {
    AboutAppearance.SYSTEM -> systemDarkTheme
    AboutAppearance.LIGHT -> false
    AboutAppearance.DARK -> true
}
