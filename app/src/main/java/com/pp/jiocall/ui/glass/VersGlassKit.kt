package com.pp.jiocall.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.R
import dev.supergooey.materialglass.components.PressShape
import dev.supergooey.materialglass.components.PressSpring
import dev.supergooey.materialglass.glass.GlassAppearance
import dev.supergooey.materialglass.glass.GlassGroup
import dev.supergooey.materialglass.glass.GlassScope
import dev.supergooey.materialglass.glass.sizedFor

private fun pressCorner(height: Dp, rest: Dp, press: Float): Dp =
    lerp(rest, PressShape.corner(height), press.coerceIn(0f, 1f))

val VersSansFamily = FontFamily(
    Font(R.font.google_sans_flex, FontWeight.Normal),
    Font(R.font.google_sans_flex, FontWeight.Medium),
    Font(R.font.google_sans_flex, FontWeight.SemiBold),
    Font(R.font.google_sans_flex, FontWeight.Bold),
)

val VersMonoFamily = FontFamily(
    Font(R.font.plex_mono_light, FontWeight.Light),
    Font(R.font.plex_mono_regular, FontWeight.Normal),
    Font(R.font.plex_mono_regular, FontWeight.Medium),
)

@Immutable
data class VersGlassConfig(
    val palette: GlassSeedPalette = GlassSeedPalette.EMERALD,
    val blurDp: Float = 2f,
    val refraction: Float = 100f,
    val aberration: Float = 32f,
    val enabled: Boolean = true,
) {
    fun toAppearance(height: Dp? = null): GlassAppearance {
        val base = GlassAppearance(
            bevelWidth = 20.dp,
            extrusion = 6.dp,
            strength = if (enabled) refraction else 0f,
            aberration = if (enabled) aberration else 0f,
            blurRadius = blurDp.dp,
        )
        return if (height != null) base.sizedFor(height) else base
    }
}

private class DotGridCache {
    var width: Float = -1f
    var height: Float = -1f
    var stepPx: Float = -1f
    var points: List<Offset> = emptyList()

    fun pointsFor(w: Float, h: Float, step: Float): List<Offset> {
        if (w == width && h == height && step == stepPx) return points
        width = w
        height = h
        stepPx = step
        if (w <= 0f || h <= 0f || step <= 0f) {
            points = emptyList()
            return points
        }
        val cols = (w / step).toInt() + 1
        val rows = (h / step).toInt() + 1
        val out = ArrayList<Offset>(cols * rows)
        val startX = (w / 2f) % step
        val startY = (h / 2f) % step
        var y = startY
        while (y < h) {
            var x = startX
            while (x < w) {
                out.add(Offset(x, y))
                x += step
            }
            y += step
        }
        points = out
        return out
    }
}

/**
 * MaterialGlass signature DotGrid backdrop in vibrant theme colors:
 * symmetrical centered dots (24dp apart) + gentle corner tonal glows so
 * real AGSL liquid glass bends the dots visibly — cached into a single
 * batched GPU drawPoints call at 0.0% idle CPU!
 */
@Composable
fun VersAmbientBackdrop(
    palette: GlassSeedPalette,
    dark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    accentOverride: Color? = null,
    showDotGrid: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (dark) palette.darkBg else palette.lightBg, GlassMotion.defaultEffects(), label = "bg")
    val dot by animateColorAsState(
        (accentOverride ?: if (dark) palette.glowA else palette.seed).copy(alpha = if (dark) 0.34f else 0.24f),
        GlassMotion.defaultEffects(),
        label = "dot",
    )
    val glowA by animateColorAsState(accentOverride ?: palette.glowA, GlassMotion.defaultEffects(), label = "glowA")
    val glowB by animateColorAsState(palette.glowB, GlassMotion.defaultEffects(), label = "glowB")
    val dotCache = remember { DotGridCache() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val step = 24.dp.toPx()
                val radius = 2.0.dp.toPx()
                val cachedPoints = if (showDotGrid) dotCache.pointsFor(w, h, step) else emptyList()
                val centerA = Offset(w * 0.14f, h * 0.12f)
                val centerB = Offset(w * 0.88f, h * 0.86f)
                val radiusA = w * 0.72f
                val radiusB = w * 0.78f
                val glowAlpha = if (dark) 0.26f else 0.16f
                val brushA = Brush.radialGradient(
                    listOf(glowA.copy(alpha = glowAlpha), Color.Transparent),
                    center = centerA,
                    radius = radiusA,
                )
                val brushB = Brush.radialGradient(
                    listOf(glowB.copy(alpha = glowAlpha * 0.85f), Color.Transparent),
                    center = centerB,
                    radius = radiusB,
                )
                onDrawBehind {
                    drawRect(bg)
                    drawCircle(brush = brushA, radius = radiusA, center = centerA)
                    drawCircle(brush = brushB, radius = radiusB, center = centerB)
                    if (cachedPoints.isNotEmpty()) {
                        drawPoints(
                            points = cachedPoints,
                            pointMode = PointMode.Points,
                            color = dot,
                            strokeWidth = radius * 2f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
    )
}

/** Calibration dot-grid backdrop for MaterialGlass Studio live sandbox. */
@Composable
fun VersDotGridBackdrop(
    dotColor: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    val dotCache = remember { DotGridCache() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val step = 24.dp.toPx()
                val r = 2.6.dp.toPx()
                val pts = dotCache.pointsFor(size.width, size.height, step)
                onDrawBehind {
                    drawRect(surfaceColor)
                    if (pts.isNotEmpty()) {
                        drawPoints(
                            points = pts,
                            pointMode = PointMode.Points,
                            color = dotColor,
                            strokeWidth = r * 2f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
    )
}

/**
 * Chunky, borderless Material 3 Expressive tonal card (no boring wireframe lines!).
 */
@Composable
fun VersSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(cornerRadius)
    val bg = tint ?: if (dark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        Color.White.copy(alpha = 0.86f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(content = content)
        }
    }
}

/**
 * Bouncy, spring-squished liquid glass icon button inside a [GlassScope].
 */
@Composable
fun GlassScope.VersGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tint: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    active: Boolean = false,
    activeTint: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    group: GlassGroup? = null,
    appearance: GlassAppearance? = null,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val press = remember { Animatable(0f) }
    PressSpring(interactionSource, press, GlassMotion.slowSpatial())

    val corner by animateDpAsState(
        targetValue = pressCorner(height = size, rest = if (active) size * 0.34f else size / 2f, press = press.value),
        animationSpec = GlassMotion.fastSpatial(),
        label = "glass_icon_corner",
    )
    val resolvedTint by animateColorAsState(if (active) activeTint else tint, GlassMotion.fastEffects(), label = "t")
    val resolvedFg by animateColorAsState(if (active) activeContentColor else contentColor, GlassMotion.fastEffects(), label = "f")
    val s = PressShape.scale(press.value)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = s; scaleY = s }
            .glass(
                cornerRadius = corner,
                tint = resolvedTint,
                group = group,
                appearance = (appearance ?: GlassAppearance()).sizedFor(size),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = resolvedFg, modifier = Modifier.size(size * 0.44f))
    }
}

/**
 * Floating real-AGSL liquid glass pill inside a [GlassScope].
 */
@Composable
fun GlassScope.VersGlassPill(
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    tint: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
    group: GlassGroup? = null,
    appearance: GlassAppearance? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val press = remember { Animatable(0f) }
    PressSpring(interactionSource, press, GlassMotion.slowSpatial())
    val corner by animateDpAsState(
        targetValue = pressCorner(height = height, rest = height / 2f, press = press.value),
        animationSpec = GlassMotion.fastSpatial(),
        label = "glass_pill_corner",
    )
    Row(
        modifier = modifier
            .height(height)
            .glass(
                cornerRadius = corner,
                tint = tint,
                group = group,
                appearance = (appearance ?: GlassAppearance()).sizedFor(height),
            )
            .then(
                if (onClick != null) Modifier.clickable(interactionSource, null, onClick = onClick) else Modifier,
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

data class VersNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val alertDot: Boolean = false,
)

/**
 * Chunky Material 3 Expressive Floating Glass Navigation Toolbar
 * tinted with primaryContainer (75%) + bold saturated primary active pill + PressSpring squish!
 */
@Composable
fun GlassScope.VersGlassFloatingNavBar(
    items: List<VersNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accentColor: Color,
    config: VersGlassConfig,
    modifier: Modifier = Modifier,
) {
    val group = remember { GlassGroup(mergeRadius = 18.dp) }
    val haptics = LocalHapticFeedback.current
    val barTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val barHeight = 72.dp

    Row(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .widthIn(max = 460.dp)
            .height(barHeight)
            .glass(
                cornerRadius = barHeight / 2f,
                tint = barTint,
                group = group,
                appearance = config.toAppearance(barHeight),
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val press = remember { Animatable(0f) }
            PressSpring(interactionSource, press, GlassMotion.slowSpatial())
            val bgAlpha by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                animationSpec = GlassMotion.fastEffects(),
                label = "nav_bg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else onContainer,
                animationSpec = GlassMotion.fastEffects(),
                label = "nav_fg",
            )
            val pillCorner by animateDpAsState(
                targetValue = pressCorner(
                    height = 56.dp,
                    rest = if (selected) 20.dp else 28.dp,
                    press = press.value,
                ),
                animationSpec = GlassMotion.fastSpatial(),
                label = "nav_corner",
            )
            val s = PressShape.scale(press.value)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .graphicsLayer { scaleX = s; scaleY = s }
                    .clip(RoundedCornerShape(pillCorner))
                    .background(accentColor.copy(alpha = bgAlpha))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box {
                        Icon(item.icon, item.label, tint = fgColor, modifier = Modifier.size(22.dp))
                        if (item.badgeCount > 0 || item.alertDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFF3B5C)),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        color = fgColor,
                        style = TextStyle(
                            fontFamily = VersSansFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPulseDot(color: Color, pulsing: Boolean = false, size: Dp = 8.dp) {
    val context = LocalContext.current
    val animationsAllowed = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }
    val alpha = if (pulsing && animationsAllowed) {
        val inf = rememberInfiniteTransition(label = "pulse")
        val a by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "a")
        a
    } else 1f
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = alpha)),
    )
}
