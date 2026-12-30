package com.pp.jiocall.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.pp.jiocall.ui.glass.GlassMotion
import com.pp.jiocall.ui.glass.GlassSeedPalette

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = maxOf(a.luminance(), b.luminance())
    val l2 = minOf(a.luminance(), b.luminance())
    return (l1 + 0.05f) / (l2 + 0.05f)
}

val DialerGreen = Color(0xFF2E7D32)
val DialerRed = Color(0xFFD93025)
val DialerAmber = Color(0xFFF59E0B)

/**
 * Animated Material 3 Expressive Tonal Spot theme matching Rahkeen/MaterialGlass:
 * changing seed color or light/dark mode smoothly tweens every color role.
 */
@Composable
fun JioCallTheme(
    darkTheme: Boolean = false,
    palette: GlassSeedPalette = GlassSeedPalette.EMERALD,
    content: @Composable () -> Unit,
) {
    val fx = GlassMotion.defaultEffects<Color>()
    val primary by animateColorAsState(if (darkTheme) palette.glowA else palette.seed, fx, label = "primary")
    val primaryContainer by animateColorAsState(if (darkTheme) palette.darkContainer else palette.lightContainer, fx, label = "pc")
    val onPrimaryContainer by animateColorAsState(if (darkTheme) palette.darkOnContainer else palette.lightOnContainer, fx, label = "onPc")
    val background by animateColorAsState(if (darkTheme) palette.darkBg else palette.lightBg, fx, label = "bg")
    val surface by animateColorAsState(if (darkTheme) palette.darkCard else palette.lightCard, fx, label = "surf")
    val onBg by animateColorAsState(if (darkTheme) Color(0xFFF4F6FA) else Color(0xFF14181F), fx, label = "onBg")
    val onMuted by animateColorAsState(if (darkTheme) Color(0xFFC0C8D4) else Color(0xFF4A5568), fx, label = "onMuted")
    val surfHigh by animateColorAsState(
        if (darkTheme) palette.darkContainer.copy(alpha = 0.72f) else palette.lightContainer.copy(alpha = 0.65f),
        fx,
        label = "surfHigh",
    )

    val primaryTarget = if (darkTheme) palette.glowA else palette.seed
    val darkOnPrimary = Color(0xFF061A17)
    val onPrimaryTarget = if (contrastRatio(primaryTarget, darkOnPrimary) >= contrastRatio(primaryTarget, Color.White)) {
        darkOnPrimary
    } else {
        Color.White
    }
    val onPrimary by animateColorAsState(onPrimaryTarget, fx, label = "onPrimary")

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = palette.secondary,
            secondaryContainer = primaryContainer.copy(alpha = 0.75f),
            onSecondaryContainer = onPrimaryContainer,
            background = background,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = primaryContainer.copy(alpha = 0.50f),
            onSurfaceVariant = onMuted,
            surfaceContainerHigh = surfHigh,
            error = Color(0xFFFF5C6C),
            outline = Color.White.copy(alpha = 0.16f),
            outlineVariant = Color.White.copy(alpha = 0.08f),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = palette.secondary,
            secondaryContainer = primaryContainer.copy(alpha = 0.65f),
            onSecondaryContainer = onPrimaryContainer,
            background = background,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = primaryContainer.copy(alpha = 0.52f),
            onSurfaceVariant = onMuted,
            surfaceContainerHigh = surfHigh,
            error = DialerRed,
            outline = palette.seed.copy(alpha = 0.24f),
            outlineVariant = palette.seed.copy(alpha = 0.10f),
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        content = content,
    )
}
