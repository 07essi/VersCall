package com.pp.jiocall.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import com.pp.jiocall.sip.CallQuality
import com.pp.jiocall.ui.glass.StatusPulseDot
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import kotlin.math.roundToInt

/**
 * Live audio/video telemetry HUD pill overlaid on active video calls.
 */
@Composable
fun VideoQualityHudPill(
    quality: CallQuality?,
    videoReceiving: Boolean,
    videoSending: Boolean,
    recoveryBanner: String?,
    onToggleAspect: () -> Unit,
    onEnterPip: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val mosColor = when {
        quality == null -> Color(0xFF94A3B8)
        quality.mos >= 3.6f -> Color(0xFF00E6A0)
        quality.mos >= 2.6f -> Color(0xFFFFB020)
        else -> Color(0xFFFF4D67)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.50f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusPulseDot(color = mosColor, pulsing = recoveryBanner != null, size = 7.dp)
        if (recoveryBanner != null) {
            Icon(Icons.Rounded.WarningAmber, null, tint = Color(0xFFFFB020), modifier = Modifier.size(14.dp))
            Text(
                recoveryBanner,
                fontFamily = VersSansFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
        } else {
            Icon(Icons.Rounded.SignalCellularAlt, null, tint = mosColor, modifier = Modifier.size(14.dp))
            Text(
                text = quality?.let {
                    "${it.codec} • MOS ${"%.1f".format(it.mos)} • ${"%.0f".format(it.lossPercent)}% loss"
                } ?: if (videoReceiving || videoSending) "Video active" else "Negotiating…",
                fontFamily = VersMonoFamily,
                fontSize = 10.5.sp,
                color = Color.White,
            )
        }
        Icon(
            Icons.Rounded.AspectRatio,
            contentDescription = "Toggle Fit/Fill",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .size(16.dp)
                .pointerInput(Unit) { detectTapGestures { onToggleAspect() } },
        )
        if (onEnterPip != null) {
            Icon(
                Icons.Rounded.PictureInPictureAlt,
                contentDescription = "Picture-in-Picture",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(16.dp)
                    .pointerInput(Unit) { detectTapGestures { onEnterPip() } },
            )
        }
    }
}

/**
 * Draggable wrapper for the local camera PiP box with double-tap camera flip & tap swap.
 */
@Composable
fun DraggablePipContainer(
    onTapSwap: () -> Unit,
    onDoubleTapFlip: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(-620f, 80f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-900f, 120f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTapSwap() },
                    onDoubleTap = { onDoubleTapFlip() },
                )
            },
    ) {
        content()
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Cameraswitch, null, tint = Color.White, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(2.dp))
                Text("2×", fontFamily = VersMonoFamily, fontSize = 9.sp, color = Color.White)
            }
        }
    }
}
