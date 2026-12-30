package com.pp.jiocall.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.pp.jiocall.data.Account
import com.pp.jiocall.data.JioMode
import com.pp.jiocall.jio.JioClient
import com.pp.jiocall.jio.JioRouter
import com.pp.jiocall.ui.glass.GlassSeedPalette
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import com.pp.jiocall.ui.security.VersAppLock
import kotlinx.coroutines.launch

/**
 * All-in-one Liquid Glass Account & Setup POPUP styled after VersMusic's
 * obsidian #000000 stage, chrome silver highlights, and crisp hairline glass cards.
 * Handles Welcome -> Name -> Provider -> Inline JioFiber discovery + OTP / No-OTP right inside the popup!
 */
@Composable
fun VersOnboardingOverlay(
    initialName: String,
    initialAppLockEnabled: Boolean = false,
    initialAppLockPinSet: Boolean = false,
    initialGlassPalette: String = "emerald",
    initialDarkMode: Boolean = false,
    initialGlassEnabled: Boolean = true,
    jio: JioClient? = null,
    hostname: String = "",
    startOnAccounts: Boolean = false,
    onSaveName: (String) -> Unit,
    onGlassChange: (paletteId: String, darkMode: Boolean, glassEnabled: Boolean) -> Unit = { _, _, _ -> },
    onSaveAppLock: (enabled: Boolean, newPin: String?, useBiometric: Boolean) -> Unit = { _, _, _ -> },
    onAccountReady: (Account) -> Unit = {},
    onPickJio: () -> Unit,
    onPickIsp: (Isp) -> Unit,
    onPickCustom: () -> Unit,
    onSkip: () -> Unit,
) {
    // 0 = Name, Glass & App Lock, 1 = Providers, 2 = Inline JioFiber Popup, 3 = Connected!
    var step by remember { mutableIntStateOf(if (startOnAccounts) 1 else 0) }
    var nameDraft by remember { mutableStateOf(initialName) }
    var selectedPaletteId by remember { mutableStateOf(initialGlassPalette) }
    var selectedDarkMode by remember { mutableStateOf(initialDarkMode) }
    var selectedGlassEnabled by remember { mutableStateOf(initialGlassEnabled) }
    var appLockEnabled by remember { mutableStateOf(initialAppLockEnabled) }
    var appLockPin by remember { mutableStateOf("") }
    var appLockError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Inline Jio discovery state
    var jioLoading by remember { mutableStateOf(false) }
    var jioBusyText by remember { mutableStateOf("Scanning for JioFiber / AirFiber router…") }
    var jioHost by remember { mutableStateOf<String?>(null) }
    var jioLine by remember { mutableStateOf<JioRouter.RouterAccount?>(null) }
    var jioHostInput by remember { mutableStateOf("192.168.29.1") }
    var jioError by remember { mutableStateOf<String?>(null) }
    var otpSession by remember { mutableStateOf<JioClient.OtpSession?>(null) }
    var otpInput by remember { mutableStateOf("") }
    var connectedNumber by remember { mutableStateOf("") }

    BackHandler(enabled = true) {
        when {
            step == 2 && otpSession != null -> {
                otpSession = null
                jioError = null
            }
            step == 2 -> step = 1
            step == 1 && !startOnAccounts -> step = 0
            else -> onSkip()
        }
    }

    fun discoverRouter(preferredHost: String? = null) {
        if (jio == null) {
            onPickJio()
            return
        }
        scope.launch {
            jioLoading = true
            jioError = null
            jioBusyText = if (!preferredHost.isNullOrBlank()) {
                "Probing router $preferredHost…"
            } else {
                "Scanning for JioFiber / AirFiber router…"
            }
            otpSession = null
            val manual = preferredHost?.trim().orEmpty()
            val manualAccount = if (manual.isNotEmpty()) {
                runCatching { jio.requestAccount(manual) }.getOrNull()
            } else {
                null
            }
            val found = if (manualAccount != null) {
                manual to manualAccount
            } else {
                runCatching { jio.discover() }.getOrNull()
            }
            if (found != null) {
                jioHost = found.first
                jioLine = found.second
            } else {
                jioHost = null
                jioLine = null
                jioError = "Router not auto-detected. Confirm JioFiber Wi-Fi or enter IP below."
            }
            jioLoading = false
        }
    }

    fun requestJioCreds(mode: JioMode) {
        val host = jioHost ?: return
        val client = jio ?: return
        scope.launch {
            jioLoading = true
            jioError = null
            jioBusyText = if (mode == JioMode.TEMPORARY) {
                "Fetching instant credentials (no OTP)…"
            } else {
                "Requesting permanent credentials…"
            }
            runCatching { client.requestCredentials(host, hostname, mode) }
                .onSuccess { answer ->
                    when (answer) {
                        is JioClient.CredentialsAnswer.Credentials -> {
                            val acc = JioRouter.newAccount(host, mode, answer.credentials)
                            connectedNumber = acc.username.ifBlank { jioLine?.msisdn.orEmpty() }
                            onAccountReady(acc)
                            step = 3
                        }
                        is JioClient.CredentialsAnswer.Refused -> {
                            if (mode == JioMode.PERMANENT) {
                                jioBusyText = "Sending OTP to registered mobile…"
                                runCatching { client.registerDevice(host, hostname) }
                                    .onSuccess { session ->
                                        otpSession = session
                                        otpInput = ""
                                    }
                                    .onFailure { err ->
                                        jioError = err.message ?: "Router refused OTP request."
                                    }
                            } else {
                                jioError = "Router refused (${answer.status}): ${answer.detail}"
                            }
                        }
                    }
                }
                .onFailure { err ->
                    jioError = err.message ?: "Could not retrieve credentials."
                }
            jioLoading = false
        }
    }

    fun verifyOtp() {
        val host = jioHost ?: return
        val client = jio ?: return
        val session = otpSession ?: return
        if (otpInput.trim().length < 4) {
            jioError = "Enter the 4–8 digit OTP code sent to your mobile."
            return
        }
        scope.launch {
            jioLoading = true
            jioError = null
            jioBusyText = "Verifying OTP…"
            runCatching { client.verifyOtp(host, session, otpInput.trim()) }
                .onSuccess {
                    otpSession = null
                    requestJioCreds(JioMode.PERMANENT)
                }
                .onFailure { err ->
                    jioError = err.message ?: "Invalid OTP — try again."
                    jioLoading = false
                }
        }
    }

    LaunchedEffect(step) {
        if (step == 2 && jioLine == null && !jioLoading) {
            discoverRouter()
        }
    }

    val cardBg = MaterialTheme.colorScheme.surface
    val isLight = cardBg.luminance() > 0.5f
    val itemBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val onCard = MaterialTheme.colorScheme.onSurface
    val onMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(cardBg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step in 1..2 && !(step == 1 && startOnAccounts)) {
                        IconButton(
                            onClick = {
                                if (step == 2 && otpSession != null) {
                                    otpSession = null
                                    jioError = null
                                } else {
                                    step = if (step == 2) 1 else 0
                                }
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = onCard)
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1ED760)),
                            )
                            Text(
                                "VERSCALL",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp,
                                color = onMuted,
                            )
                        }
                    }

                    // Step dots
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2).forEach { i ->
                            val active = step == i || (step == 3 && i == 2)
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .width(if (active) 20.dp else 6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) primary else primary.copy(alpha = 0.25f)),
                            )
                        }
                    }

                    IconButton(onClick = onSkip) {
                        Icon(Icons.Rounded.Close, "Close", tint = onMuted)
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboard_step",
                ) { currentStep ->
                    when (currentStep) {
                        0 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = onPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                Text(
                                    text = "Welcome to VersCall",
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 25.sp,
                                    color = onCard,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Expressive liquid glass calling & HD video over JioFiber, Airtel, BSNL, or any SIP line.",
                                    fontFamily = VersSansFamily,
                                    fontSize = 13.5.sp,
                                    color = onMuted,
                                    textAlign = TextAlign.Center,
                                )
                                OutlinedTextField(
                                    value = nameDraft,
                                    onValueChange = { nameDraft = it },
                                    label = { Text("Your name (optional)") },
                                    placeholder = { Text("e.g. Your name") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, null, tint = primary) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = obsidianFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                // Live Liquid Glass & Theme Picker inside intro popup
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(itemBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(Icons.Rounded.Palette, null, tint = primary, modifier = Modifier.size(18.dp))
                                            Text(
                                                "Choose your Glass",
                                                fontFamily = VersSansFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = onCard,
                                            )
                                        }
                                        // Quick Light/Dark pill
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(cardBg.copy(alpha = 0.72f))
                                                .clickable {
                                                    selectedDarkMode = !selectedDarkMode
                                                    onGlassChange(selectedPaletteId, selectedDarkMode, selectedGlassEnabled)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                if (selectedDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                                contentDescription = "Toggle light or dark mode",
                                                tint = primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                if (selectedDarkMode) "Dark" else "Light",
                                                fontFamily = VersMonoFamily,
                                                fontSize = 11.sp,
                                                color = onCard,
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        GlassSeedPalette.entries.forEach { pal ->
                                            val chosen = pal.id == selectedPaletteId
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        selectedPaletteId = pal.id
                                                        onGlassChange(pal.id, selectedDarkMode, selectedGlassEnabled)
                                                    }
                                                    .padding(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(pal.seed)
                                                        .then(
                                                            if (chosen) Modifier.border(2.5.dp, onCard, CircleShape)
                                                            else Modifier,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (chosen) {
                                                        Icon(
                                                            Icons.Rounded.Check,
                                                            contentDescription = "${pal.label} selected",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    pal.label,
                                                    fontFamily = VersSansFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (chosen) onCard else onMuted,
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "Refraction Glass Shader",
                                            fontFamily = VersSansFamily,
                                            fontSize = 12.sp,
                                            color = onMuted,
                                        )
                                        Switch(
                                            checked = selectedGlassEnabled,
                                            onCheckedChange = {
                                                selectedGlassEnabled = it
                                                onGlassChange(selectedPaletteId, selectedDarkMode, it)
                                            },
                                        )
                                    }
                                }
                                // App Lock setup card inside intro
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(itemBg)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Lock, null, tint = primary, modifier = Modifier.size(20.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "App Lock",
                                                fontFamily = VersSansFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = onCard,
                                            )
                                            Text(
                                                "Protect calls & contacts with a 4-digit PIN",
                                                fontFamily = VersSansFamily,
                                                fontSize = 11.5.sp,
                                                color = onMuted,
                                            )
                                        }
                                        Switch(
                                            checked = appLockEnabled,
                                            onCheckedChange = {
                                                appLockEnabled = it
                                                appLockError = null
                                            },
                                        )
                                    }
                                    if (appLockEnabled) {
                                        OutlinedTextField(
                                            value = appLockPin,
                                            onValueChange = {
                                                appLockPin = it.filter(Char::isDigit).take(VersAppLock.PIN_LENGTH)
                                                appLockError = null
                                            },
                                            label = {
                                                Text(if (initialAppLockPinSet) "New 4-digit PIN (blank keeps current)" else "Set 4-digit PIN")
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = primary, modifier = Modifier.size(18.dp)) },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = obsidianFieldColors(),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        if (appLockError != null) {
                                            Text(
                                                appLockError!!,
                                                fontFamily = VersSansFamily,
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (appLockEnabled && appLockPin.length != VersAppLock.PIN_LENGTH && !initialAppLockPinSet) {
                                            appLockError = "Enter a 4-digit PIN to enable App Lock"
                                            return@Button
                                        }
                                        if (appLockEnabled && appLockPin.isNotEmpty() && appLockPin.length != VersAppLock.PIN_LENGTH) {
                                            appLockError = "PIN must be exactly 4 digits"
                                            return@Button
                                        }
                                        onSaveName(nameDraft.trim())
                                        onSaveAppLock(
                                            appLockEnabled,
                                            appLockPin.takeIf { it.length == VersAppLock.PIN_LENGTH },
                                            true,
                                        )
                                        step = 1
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primary,
                                        contentColor = onPrimary,
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                ) {
                                    Text("Continue to Accounts", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                                }
                                TextButton(onClick = onSkip) {
                                    Text("Skip for now", color = onMuted, fontFamily = VersSansFamily)
                                }
                                Text(
                                    text = "Built by github.com/07essi",
                                    fontFamily = VersMonoFamily,
                                    fontSize = 10.5.sp,
                                    color = onMuted.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, "https://github.com/07essi".toUri()),
                                                )
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = if (nameDraft.isNotBlank()) "Connect your line, ${nameDraft.trim()}" else "Connect your calling line",
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    color = onCard,
                                )
                                Text(
                                    text = "Everything sets up right inside this popup — no full-screen menus.",
                                    fontFamily = VersSansFamily,
                                    fontSize = 12.5.sp,
                                    color = onMuted,
                                )
                                Spacer(Modifier.height(2.dp))
                                AccountOptionCard(
                                    title = "JioFiber / JioAirFiber",
                                    subtitle = "Instant auto-discovery • Temporary or OTP",
                                    badge = "AUTO",
                                    badgeColor = if (isLight) Color(0xFF007A4B) else Color(0xFF1ED760),
                                    icon = Icons.Rounded.Router,
                                    onClick = {
                                        if (jio != null) step = 2 else onPickJio()
                                    },
                                )
                                AccountOptionCard(
                                    title = "Airtel Xstream Fiber",
                                    subtitle = "Use SIP details from your Airtel ONT Voice page",
                                    badge = "PCMA",
                                    badgeColor = if (isLight) Color(0xFF1D4ED8) else Color(0xFF60A5FA),
                                    icon = Icons.Rounded.CellTower,
                                    onClick = { onPickIsp(Isp.AIRTEL) },
                                )
                                AccountOptionCard(
                                    title = "BSNL Bharat Fibre",
                                    subtitle = "Enter BSNL FTTH SIP username & password",
                                    badge = "SIP",
                                    badgeColor = if (isLight) Color(0xFFB45309) else Color(0xFFFFB020),
                                    icon = Icons.Rounded.SettingsEthernet,
                                    onClick = { onPickIsp(Isp.BSNL) },
                                )
                                AccountOptionCard(
                                    title = "Other SIP / Office PBX",
                                    subtitle = "Asterisk, FreePBX, VoIP.ms, Grandstream & more",
                                    badge = "BYO",
                                    badgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    icon = Icons.Rounded.Dns,
                                    onClick = onPickCustom,
                                )
                                TextButton(
                                    onClick = onSkip,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Text("Set up later", color = onMuted, fontFamily = VersSansFamily)
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Connect JioFiber / AirFiber",
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    color = onCard,
                                )
                                if (jioLoading) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(itemBg)
                                            .padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = primary,
                                        )
                                        Text(jioBusyText, fontFamily = VersSansFamily, fontSize = 13.sp, color = onCard)
                                    }
                                } else if (otpSession != null) {
                                    Text(
                                        "Enter the OTP sent to your Jio registered mobile number.",
                                        fontFamily = VersSansFamily,
                                        fontSize = 13.sp,
                                        color = onMuted,
                                    )
                                    OutlinedTextField(
                                        value = otpInput,
                                        onValueChange = { otpInput = it.filter(Char::isDigit).take(8) },
                                        label = { Text("OTP code") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        colors = obsidianFieldColors(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(
                                        onClick = { verifyOtp() },
                                        enabled = !jioLoading,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = onPrimary,
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        Text("Verify & Connect", fontWeight = FontWeight.SemiBold)
                                    }
                                } else if (jioLine != null && jioHost != null) {
                                    val line = jioLine!!
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(itemBg)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        PopupInfoRow("Phone number", line.msisdn.ifBlank { "—" })
                                        PopupInfoRow("Router", jioHost!!)
                                        if (line.mode.isNotBlank()) PopupInfoRow("Router type", line.mode)
                                        if (line.serialNumber.isNotBlank()) PopupInfoRow("Serial", line.serialNumber)
                                        if (line.macAddress.isNotBlank()) PopupInfoRow("MAC", line.macAddress)
                                    }
                                    Button(
                                        onClick = { requestJioCreds(JioMode.TEMPORARY) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = onPrimary,
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        Text("Register temporarily (no OTP)", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { requestJioCreds(JioMode.PERMANENT) },
                                        shape = RoundedCornerShape(50),
                                        border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                                            brush = SolidColor(primary.copy(alpha = 0.45f)),
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        Text("Register permanently (OTP)", color = primary, fontWeight = FontWeight.SemiBold)
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = jioHostInput,
                                        onValueChange = { jioHostInput = it },
                                        label = { Text("Router IP / Host") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        colors = obsidianFieldColors(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(
                                        onClick = { discoverRouter(jioHostInput) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = onPrimary,
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        Text("Retry Router Scan", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (!jioError.isNullOrBlank()) {
                                    Text(
                                        jioError!!,
                                        fontFamily = VersSansFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                            }
                        }

                        else -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = primary, modifier = Modifier.size(34.dp))
                                }
                                Text(
                                    "You're connected!",
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = onCard,
                                )
                                Text(
                                    if (connectedNumber.isNotBlank()) "Line $connectedNumber is ready for HD voice & video."
                                    else "Your JioFiber line is ready for calling.",
                                    fontFamily = VersMonoFamily,
                                    fontSize = 12.sp,
                                    color = onMuted,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = onSkip,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primary,
                                        contentColor = onPrimary,
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                ) {
                                    Text("Start Calling", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontFamily = VersSansFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = VersMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun obsidianFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
)

@Composable
private fun AccountOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(badgeColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = badgeColor, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    badge,
                    fontFamily = VersMonoFamily,
                    fontSize = 9.5.sp,
                    color = badgeColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Text(subtitle, fontFamily = VersSansFamily, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}
