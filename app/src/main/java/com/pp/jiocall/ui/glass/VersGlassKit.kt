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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.wrapContentWidth
import dev.supergooey.materialglass.glass.GlassCorners
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.math.round
import kotlin.math.roundToInt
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
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val targetBg = if (dark) palette.darkBg else palette.lightBg
    val targetDot = (accentOverride ?: if (dark) palette.glowA else palette.seed).copy(alpha = if (dark) 0.42f else 0.30f)
    val targetGlowA = accentOverride ?: palette.glowA
    val targetGlowB = palette.glowB
    val bg = if (animate) animateColorAsState(targetBg, GlassMotion.defaultEffects(), label = "bg").value else targetBg
    val dot = if (animate) animateColorAsState(targetDot, GlassMotion.defaultEffects(), label = "dot").value else targetDot
    val glowA = if (animate) animateColorAsState(targetGlowA, GlassMotion.defaultEffects(), label = "glowA").value else targetGlowA
    val glowB = if (animate) animateColorAsState(targetGlowB, GlassMotion.defaultEffects(), label = "glowB").value else targetGlowB
    val dotCache = remember { DotGridCache() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val step = 24.dp.toPx()
                val radius = 2.25.dp.toPx()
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
        MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
    } else {
        Color.White.copy(alpha = 0.98f)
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

private fun GlassCorners.lerpCorners(target: GlassCorners, fraction: Float): GlassCorners = GlassCorners(
    topStart = lerp(topStart, target.topStart, fraction),
    topEnd = lerp(topEnd, target.topEnd, fraction),
    bottomEnd = lerp(bottomEnd, target.bottomEnd, fraction),
    bottomStart = lerp(bottomStart, target.bottomStart, fraction),
)

private object VersToolbarSpecs {
    val SelectionLeading = spring<Float>(dampingRatio = 0.7f, stiffness = 700f)
    val SelectionTrailing = spring<Float>(dampingRatio = 0.8f, stiffness = 300f)
    val Shove = spring<Float>(dampingRatio = 0.45f, stiffness = 60f)
    val ItemWeight = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val TravelMergeRadius = 60.dp
    const val ShrinkDelay = 0.35f
    const val ContentFadeEnd = 0.20f
    const val TintAlpha = 0.75f
}

@Stable
private class VersToolbarSelection {
    var rowCoords: LayoutCoordinates? = null
    var target by mutableStateOf<Rect?>(null)
    var color by mutableStateOf(Color.Transparent)
    var shown by mutableStateOf(false)
    var rightward = true
    val left = Animatable(0f)
    val right = Animatable(0f)
    val items = mutableListOf<VersToolbarEntry>()

    fun itemAt(x: Float, current: VersToolbarEntry?): VersToolbarEntry? =
        items.firstOrNull { it.bounds?.let { b -> x >= b.left && x < b.right } == true } ?: current

    fun boundsOf(item: LayoutCoordinates): Rect? {
        val row = rowCoords ?: return null
        if (!row.isAttached || !item.isAttached) return null
        return row.localBoundingBoxOf(item, clipBounds = false)
    }
}

private class VersToolbarEntry {
    var bounds: Rect? = null
    var onClick: () -> Unit = {}
}

private suspend fun PointerInputScope.versSweepSelect(
    selection: VersToolbarSelection,
    onTick: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var current = selection.itemAt(down.position.x, null) ?: return@awaitEachGesture
        var sweeping = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (sweeping) change.consume()
                break
            }
            val hit = selection.itemAt(change.position.x, current)
            if (hit != null && hit !== current) {
                sweeping = true
                current = hit
                hit.onClick()
                onTick()
            }
            if (sweeping) change.consume()
        }
    }
}

private val LocalVersToolbarSelection = staticCompositionLocalOf<VersToolbarSelection?> { null }

/**
 * Real Rahkeen/MaterialGlass HorizontalFloatingToolbar port for VersCall:
 * - Crisp at rest (mergeRadius = 0.dp), gooey 60.dp * 4t(1-t) travel merge bell mid-flight.
 * - Dual-spring sliding selection pill (leading 700/0.7, trailing 300/0.8) with sweep-select drag.
 * - Optional trailing glass FAB with 1.12x actor growth and k=60, ζ=0.45 neighbor shove reactor.
 */
@Composable
fun GlassScope.VersGlassFloatingNavBar(
    items: List<VersNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accentColor: Color,
    config: VersGlassConfig,
    modifier: Modifier = Modifier,
    showFab: Boolean = false,
    fabIcon: ImageVector = Icons.Rounded.Call,
    fabContentDescription: String = "Open dialpad",
    onFabClick: () -> Unit = {},
) {
    val group = remember { GlassGroup(mergeRadius = 0.dp) }
    val haptics = LocalHapticFeedback.current
    val pillTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = VersToolbarSpecs.TintAlpha)
    val fabTint = accentColor.copy(alpha = 0.88f)
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val barHeight = 68.dp
    val fabSize = 56.dp
    val fabGap = 8.dp
    val appearance = config.toAppearance(minOf(barHeight, fabSize))

    val expansion = remember { Animatable(if (showFab) 1f else 0f) }
    val fabPress = remember { Animatable(0f) }
    val fabShove = remember { Animatable(0f) }

    LaunchedEffect(showFab) {
        expansion.animateTo(
            targetValue = if (showFab) 1f else 0f,
            animationSpec = spring(
                dampingRatio = if (showFab) 0.72f else Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = 0.002f,
            ),
        )
    }

    val fabInteraction = remember { MutableInteractionSource() }
    val fabSquish = remember { Animatable(0f) }
    PressSpring(
        interactionSource = fabInteraction,
        press = fabPress,
        spatialSpec = GlassMotion.slowSpatial(),
        shove = fabShove,
        shoveSpec = VersToolbarSpecs.Shove,
    )
    val fabPressed by fabInteraction.collectIsPressedAsState()
    LaunchedEffect(fabPressed) {
        fabSquish.animateTo(if (fabPressed) 1f else 0f, GlassMotion.fastSpatial())
    }

    val selection = remember { VersToolbarSelection() }
    LaunchedEffect(selection) {
        snapshotFlow { selection.target }.filterNotNull().collect { target ->
            if (!selection.shown) {
                selection.left.snapTo(target.left)
                selection.right.snapTo(target.right)
                selection.shown = true
                return@collect
            }
            val rightward = selection.rightward
            launch {
                selection.left.animateTo(
                    target.left,
                    if (rightward) VersToolbarSpecs.SelectionTrailing else VersToolbarSpecs.SelectionLeading,
                )
            }
            launch {
                selection.right.animateTo(
                    target.right,
                    if (rightward) VersToolbarSpecs.SelectionLeading else VersToolbarSpecs.SelectionTrailing,
                )
            }
        }
    }

    Layout(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .widthIn(max = 460.dp),
        content = {
            // Child 0: trailing FAB (placed behind pill so it emerges cleanly out of the trailing edge)
            val e = expansion.value
            val collapse = 1f - e
            val shrink = ((collapse - VersToolbarSpecs.ShrinkDelay) / (1f - VersToolbarSpecs.ShrinkDelay)).coerceIn(0f, 1f)
            val rawTravel = (4f * e * collapse).coerceIn(0f, 1f)
            val travel = if (rawTravel < 0.06f) 0f else rawTravel
            val fabCorner = lerp(16.dp, PressShape.corner(fabSize), fabSquish.value.coerceIn(0f, 1f))
            Box(
                modifier = Modifier
                    .glass(
                        corners = GlassCorners(fabCorner),
                        tint = fabTint,
                        group = group,
                        scale = 1f - shrink,
                        appearance = appearance,
                        mergeRadius = VersToolbarSpecs.TravelMergeRadius * travel,
                    )
                    .graphicsLayer {
                        alpha = (1f - (1f - expansion.value) / VersToolbarSpecs.ContentFadeEnd).coerceIn(0f, 1f)
                    }
                    .then(if (showFab) Modifier else Modifier.clearAndSetSemantics {})
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = null,
                        enabled = showFab,
                        role = Role.Button,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFabClick()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(fabIcon, fabContentDescription, tint = onPrimary, modifier = Modifier.size(24.dp))
            }

            // Child 1: main toolbar pill
            Box(
                modifier = Modifier
                    .glass(
                        cornerRadius = barHeight / 2f,
                        tint = pillTint,
                        group = group,
                        appearance = appearance,
                    )
                    .graphicsLayer {
                        shape = RoundedCornerShape(barHeight / 2f)
                        clip = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides onContainer,
                    LocalVersToolbarSelection provides selection,
                ) {
                    Row(
                        modifier = Modifier
                            .wrapContentWidth(Alignment.CenterHorizontally, unbounded = false)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .onPlaced { selection.rowCoords = it }
                            .pointerInput(selection) {
                                versSweepSelect(selection) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            .drawWithCache {
                                onDrawBehind {
                                    val target = selection.target
                                    if (!selection.shown || target == null) return@onDrawBehind
                                    val l = selection.left.value
                                    val w = selection.right.value - l
                                    if (w <= 0f) return@onDrawBehind
                                    drawRoundRect(
                                        color = selection.color,
                                        topLeft = Offset(l, target.top),
                                        size = Size(w, target.height),
                                        cornerRadius = CornerRadius(target.height / 2f),
                                    )
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEachIndexed { index, item ->
                            val selected = index == selectedIndex
                            val itemWeight by animateFloatAsState(
                                targetValue = if (selected) 1.28f else 1f,
                                animationSpec = VersToolbarSpecs.ItemWeight,
                                label = "tb_weight_$index",
                            )
                            VersToolbarItemSlot(
                                item = item,
                                selected = selected,
                                selectedContainerColor = accentColor,
                                selectedContentColor = onPrimary,
                                contentColor = onContainer,
                                modifier = Modifier.weight(itemWeight),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val (fabMeasurable, pillMeasurable) = measurables
        val e = expansion.value
        val p = fabPress.value.coerceAtLeast(0f)
        val s = fabShove.value // unclamped reactor for authentic release bounce!
        val barH = barHeight.roundToPx()
        val fabPx = fabSize.toPx()
        val gapPx = fabGap.toPx()
        val halfGrow = PressShape.growth(fabPx) / 2f

        val maxRowW = constraints.maxWidth
        val reservedFabW = (e.coerceAtLeast(0f) * (gapPx + fabPx)).roundToInt()
        val basePillW = (maxRowW - reservedFabW).coerceIn(180, maxRowW)
        val pillW = round(basePillW - s * halfGrow).toInt().coerceIn(140, maxRowW)

        val pillPlaceable = pillMeasurable.measure(Constraints.fixed(pillW, barH))
        val restRight = basePillW + e * (gapPx + fabPx)
        val fabRight = restRight + p * halfGrow
        val fabLeft = restRight - fabPx - p * halfGrow
        val fabH = fabPx + p * 2f * halfGrow
        val fabTop = (barH - fabH) / 2f
        val l = round(fabLeft).toInt()
        val t = round(fabTop).toInt()
        val fabPlaceable = fabMeasurable.measure(
            Constraints.fixed(
                (round(fabRight).toInt() - l).coerceAtLeast(0),
                (round(fabTop + fabH).toInt() - t).coerceAtLeast(0),
            ),
        )
        val totalW = round(restRight).toInt().coerceIn(basePillW, maxRowW)
        layout(totalW, barH) {
            fabPlaceable.placeRelative(l, t)
            pillPlaceable.placeRelative(0, 0)
        }
    }
}

@Composable
private fun VersToolbarItemSlot(
    item: VersNavItem,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val selection = LocalVersToolbarSelection.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val entry = remember { VersToolbarEntry() }
    val currentClick by rememberUpdatedState(onClick)
    val wasSelected = remember { booleanArrayOf(false) }

    DisposableEffect(selection) {
        entry.onClick = { currentClick() }
        selection?.items?.add(entry)
        onDispose { selection?.items?.remove(entry) }
    }

    SideEffect {
        if (selected && selection != null) {
            selection.color = selectedContainerColor
            val cur = coords[0]?.let { selection.boundsOf(it) }
            if (!wasSelected[0] && cur != null) {
                selection.rightward = cur.center.x > (selection.left.value + selection.right.value) / 2f
            }
            cur?.let { selection.target = it }
        }
        wasSelected[0] = selected
    }

    // Animate tint strictly on selection change instead of reading sliding Animatables in composition.
    val fgColor by animateColorAsState(
        targetValue = if (selected) selectedContentColor else contentColor,
        animationSpec = tween(durationMillis = 160),
        label = "tb_fg",
    )

    Box(
        modifier = modifier
            .height(56.dp)
            .onGloballyPositioned { c ->
                coords[0] = c
                val b = selection?.boundsOf(c) ?: return@onGloballyPositioned
                entry.bounds = b
                if (selected) selection.target = b
            }
            .clip(RoundedCornerShape(28.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = null,
                indication = null,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box {
                Icon(item.icon, item.label, tint = fgColor, modifier = Modifier.size(21.dp))
                if (item.badgeCount > 0 || item.alertDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFE11D48)),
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

/**
 * Connected MaterialGlass ButtonGroup ported from Rahkeen/MaterialGlass:
 * - Outer corners full pill, inner corners 8.dp (unchecked) -> 16.dp (pressed) -> height/2 (checked).
 * - Pressing one button grows it 1.12x and borrows width from neighbors so total width stays fixed.
 */
@Composable
fun GlassScope.VersGlassButtonGroup(
    labels: List<String>,
    checked: List<Boolean>,
    onCheckedChange: (index: Int, checked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    gap: Dp = 4.dp,
    appearance: GlassAppearance = GlassAppearance(),
) {
    val count = labels.size
    val group = remember { GlassGroup(mergeRadius = 0.dp) }
    val presses = remember(count) { List(count) { Animatable(0f) } }
    val sizedApp = appearance.sizedFor(height)
    val restTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = VersToolbarSpecs.TintAlpha)
    val checkedTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
    val restFg = MaterialTheme.colorScheme.onPrimaryContainer
    val checkedFg = MaterialTheme.colorScheme.onPrimary

    Layout(
        modifier = modifier,
        content = {
            for (i in 0 until count) {
                val isChecked = checked.getOrElse(i) { false }
                val src = remember { MutableInteractionSource() }
                PressSpring(src, presses[i], GlassMotion.slowSpatial())
                val pressed by src.collectIsPressedAsState()
                val squish by animateFloatAsState(if (pressed) 1f else 0f, GlassMotion.fastSpatial(), label = "bg_sq_$i")
                val cAnim = remember { Animatable(if (isChecked) 1f else 0f) }
                LaunchedEffect(isChecked) {
                    cAnim.animateTo(
                        if (isChecked) 1f else 0f,
                        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    )
                }
                val c = cAnim.value
                val cc = c.coerceIn(0f, 1f)
                val full = height / 2f
                val inner = lerp(8.dp, full, c)
                val leading = i == 0
                val trailing = i == count - 1
                val restCorners = GlassCorners(
                    topStart = if (leading) full else inner,
                    topEnd = if (trailing) full else inner,
                    bottomEnd = if (trailing) full else inner,
                    bottomStart = if (leading) full else inner,
                )
                val corners = restCorners.lerpCorners(GlassCorners(PressShape.corner(height)), squish)
                Box(
                    modifier = Modifier
                        .glass(
                            corners = corners,
                            tint = lerpColor(restTint, checkedTint, cc),
                            group = group,
                            appearance = sizedApp,
                        )
                        .toggleable(
                            value = isChecked,
                            interactionSource = src,
                            indication = null,
                            role = Role.Checkbox,
                            onValueChange = { onCheckedChange(i, it) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labels[i],
                        color = lerpColor(restFg, checkedFg, cc),
                        fontFamily = VersSansFamily,
                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.wrapContentWidth(unbounded = true).padding(horizontal = 16.dp),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val totalGap = gapPx * (count - 1).coerceAtLeast(0)
        val hPx = height.roundToPx()
        val intrinsic = IntArray(count) { measurables[it].maxIntrinsicWidth(hPx) }
        val fillW = (constraints.minWidth - totalGap).coerceAtLeast(0)
        val base = if (count > 0 && fillW > intrinsic.sum()) {
            IntArray(count) { maxOf(fillW / count, intrinsic[it]) }
        } else intrinsic
        val widths = base.copyOf()
        if (count > 1) {
            for (i in 0 until count) {
                val t = presses[i].value.coerceAtLeast(0f)
                if (t == 0f) continue
                when (i) {
                    0, count - 1 -> {
                        val n = if (i == 0) i + 1 else i - 1
                        val g = (t * PressShape.growth(base[i].toFloat())).roundToInt()
                        widths[n] -= g
                        widths[i] += g
                    }
                    else -> {
                        val g = (t * PressShape.growth(base[i].toFloat()) / 2f).roundToInt()
                        widths[i - 1] -= g
                        widths[i + 1] -= g
                        widths[i] += g * 2
                    }
                }
            }
        }
        val tops = IntArray(count)
        val placeables = measurables.mapIndexed { i, m ->
            val w = widths[i].coerceAtLeast(0)
            val h = hPx * PressShape.scale(presses[i].value)
            tops[i] = ((hPx - h) / 2f).roundToInt()
            val bottom = ((hPx + h) / 2f).roundToInt()
            m.measure(Constraints.fixed(w, bottom - tops[i]))
        }
        val totalW = (placeables.sumOf { it.width } + totalGap).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(totalW, hPx) {
            var x = 0
            placeables.forEachIndexed { i, p ->
                p.placeRelative(x, tops[i])
                x += p.width + gapPx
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
