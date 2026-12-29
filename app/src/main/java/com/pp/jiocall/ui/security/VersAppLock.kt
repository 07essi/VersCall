package com.pp.jiocall.ui.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest
import kotlin.math.roundToInt

/** Pure PIN hashing & device-credential helpers for VersCall App Lock. */
object VersAppLock {
    private const val SALT = "verscall-app-lock-v1:"
    const val PIN_LENGTH = 4

    fun hashPin(pin: String): String {
        val clean = pin.trim()
        if (clean.isEmpty()) return ""
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest((SALT + clean).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || pin.isBlank()) return false
        val actual = hashPin(pin).toByteArray(Charsets.UTF_8)
        val expected = storedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun isDeviceSecure(context: Context): Boolean = runCatching {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        km?.isDeviceSecure == true
    }.getOrDefault(false)
}

/**
 * Full-screen Material 3 Expressive PIN / device-credential lock screen.
 * Static background ensures 0.0% idle CPU while locked.
 */
@Composable
fun VersAppLockOverlay(
    storedPinHash: String,
    profileName: String = "",
    allowDeviceCredential: Boolean = true,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var entered by remember { mutableStateOf("") }
    var wrongState by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }

    val deviceSecure = remember(context, allowDeviceCredential) {
        allowDeviceCredential && VersAppLock.isDeviceSecure(context)
    }

    val confirmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        }
    }

    fun triggerDeviceCredential() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return
        @Suppress("DEPRECATION")
        val intent = km.createConfirmDeviceCredentialIntent(
            "Unlock VersCall",
            "Use your screen lock or biometric to continue",
        ) ?: return
        runCatching { confirmLauncher.launch(intent) }
    }

    fun onDigit(d: String) {
        if (wrongState || entered.length >= VersAppLock.PIN_LENGTH) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorText = null
        val next = entered + d
        entered = next
        if (next.length == VersAppLock.PIN_LENGTH) {
            if (VersAppLock.verifyPin(next, storedPinHash)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onUnlocked()
            } else {
                wrongState = true
                errorText = "Wrong PIN — try again"
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    listOf(18f, -18f, 12f, -12f, 6f, -6f, 0f).forEach { target ->
                        shake.animateTo(target, tween(45))
                    }
                    delay(180)
                    entered = ""
                    wrongState = false
                }
            }
        }
    }

    fun onBackspace() {
        if (entered.isNotEmpty() && !wrongState) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            entered = entered.dropLast(1)
            errorText = null
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val container = MaterialTheme.colorScheme.primaryContainer
    val errorColor = MaterialTheme.colorScheme.error

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(enabled = false) {}
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(surface)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (wrongState) errorColor.copy(alpha = 0.16f) else container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (wrongState) errorColor else primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "VersCall Locked",
                fontFamily = VersSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                color = onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = errorText ?: if (profileName.isNotBlank()) "Enter PIN to unlock, $profileName" else "Enter your 4-digit PIN",
                fontFamily = VersSansFamily,
                fontSize = 13.sp,
                color = if (errorText != null) errorColor else onMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            Spacer(Modifier.height(22.dp))

            // 4-dot PIN indicator
            Row(
                modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(VersAppLock.PIN_LENGTH) { i ->
                    val filled = i < entered.length
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            wrongState -> errorColor
                            filled -> primary
                            else -> primary.copy(alpha = 0.22f)
                        },
                        animationSpec = tween(140),
                        label = "pin_dot",
                    )
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "pin_dot_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    ) {
                        row.forEach { digit ->
                            LockKeyButton(
                                label = digit,
                                container = container.copy(alpha = 0.55f),
                                contentColor = onSurface,
                                onClick = { onDigit(digit) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                ) {
                    if (deviceSecure) {
                        LockIconButton(
                            icon = Icons.Rounded.Fingerprint,
                            contentDescription = "Unlock with device lock",
                            container = primary,
                            contentColor = onPrimary,
                            onClick = { triggerDeviceCredential() },
                        )
                    } else {
                        Spacer(Modifier.size(72.dp))
                    }
                    LockKeyButton(
                        label = "0",
                        container = container.copy(alpha = 0.55f),
                        contentColor = onSurface,
                        onClick = { onDigit("0") },
                    )
                    LockIconButton(
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        container = container.copy(alpha = 0.35f),
                        contentColor = onMuted,
                        onClick = { onBackspace() },
                    )
                }
            }
        }
    }
}

@Composable
private fun LockKeyButton(
    label: String,
    container: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "lock_key_scale",
    )
    Box(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(if (pressed) 20.dp else 36.dp))
            .background(container)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = VersMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            color = contentColor,
        )
    }
}

@Composable
private fun LockIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    container: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "lock_icon_scale",
    )
    Box(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(if (pressed) 20.dp else 36.dp))
            .background(container)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = contentColor, modifier = Modifier.size(26.dp))
    }
}
