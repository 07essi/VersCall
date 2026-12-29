package com.pp.jiocall.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.pp.jiocall.data.AppSettings
import com.pp.jiocall.gateway.VersGatewayManager
import com.pp.jiocall.health.AutoFixAction
import com.pp.jiocall.health.DiagnosticIssue
import com.pp.jiocall.health.DiagnosticSeverity
import com.pp.jiocall.health.ErrorDoctor
import com.pp.jiocall.health.HealthReport
import com.pp.jiocall.health.ReconnectPhase
import com.pp.jiocall.health.ReconnectSnapshot
import com.pp.jiocall.telecom.VersTelecomManager
import com.pp.jiocall.ui.glass.StatusPulseDot
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.pp.jiocall.ui.security.VersAppLock
import com.pp.jiocall.ui.glass.VersSurfaceCard

/**
 * Unified VersCall Command Center: Error Doctor + Auto-Reconnect + ALL Settings + Gateway + System Integration.
 */
@Composable
fun HealthDoctorScreen(
    report: HealthReport?,
    scanning: Boolean,
    reconnect: ReconnectSnapshot,
    liveIssues: List<DiagnosticIssue>,
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onRunScan: () -> Unit,
    onReconnectNow: () -> Unit,
    onAutoFix: (AutoFixAction) -> Unit,
    onRegeneratePin: () -> Unit,
    onOpenAccounts: () -> Unit = {},
    onOpenSetupWizard: () -> Unit = {},
    onOpenSipLogs: () -> Unit,
    onOpenGlassStudio: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 24.dp),
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (report == null && !scanning) onRunScan()
    }

    var codecsDraft by remember(settings.audioCodecs) { mutableStateOf(settings.audioCodecs) }
    var stunDraft by remember(settings.stunServers) { mutableStateOf(settings.stunServers) }
    var userAgentDraft by remember(settings.userAgent) { mutableStateOf(settings.userAgent) }
    var dialPlanDraft by remember(settings.customDialPlan) { mutableStateOf(settings.customDialPlan) }
    var fwdNumberDraft by remember(settings.forwardingNumber) { mutableStateOf(settings.forwardingNumber) }
    var nameDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var savedBanner by remember { mutableStateOf<String?>(null) }
    // 0 = All, 1 = Health, 2 = Calling, 3 = System & Native VoIP
    var activeSection by remember { mutableStateOf(0) }
    val showHealth = activeSection == 0 || activeSection == 1
    val showCalling = activeSection == 0 || activeSection == 2
    val showSystem = activeSection == 0 || activeSection == 3

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Header ──
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            "Doctor & Settings",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "Auto error finder • ${com.pp.jiocall.health.RustCoreBridge.engineVersion()}",
                            fontFamily = VersMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val iconTint = MaterialTheme.colorScheme.onBackground
                        IconButton(onClick = onOpenAccounts) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = "Accounts", tint = iconTint)
                        }
                        IconButton(onClick = onOpenGlassStudio) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Glass Studio", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onOpenSipLogs) {
                            Icon(Icons.Rounded.Terminal, contentDescription = "SIP Logs", tint = iconTint)
                        }
                        IconButton(
                            onClick = {
                                if (report != null) {
                                    val text = ErrorDoctor.buildExportReport(report, reconnect, emptyList())
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "VersCall Health Report")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share Health Report"))
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share report", tint = iconTint)
                        }
                    }
                }
            }

            // ── Quick Hub Shortcuts ──
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickHubChip("Setup", Icons.Rounded.AutoFixHigh, onOpenSetupWizard, Modifier.weight(1f))
                    QuickHubChip("Accounts", Icons.Rounded.AccountCircle, onOpenAccounts, Modifier.weight(1f))
                    QuickHubChip("Glass", Icons.Rounded.Palette, onOpenGlassStudio, Modifier.weight(1f))
                    QuickHubChip("Logs", Icons.Rounded.Terminal, onOpenSipLogs, Modifier.weight(1f))
                }
            }

            // ── Section Filter Pills ──
            item {
                val tabs = listOf("All", "Health", "Calling", "System")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeSection == idx
                        FilledTonalButton(
                            onClick = { activeSection = idx },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        ) {
                            Text(
                                label,
                                fontFamily = VersSansFamily,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // ── Profile Name Card ──
            if (showHealth) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = { Text("Your name") },
                            placeholder = { Text("e.g. Sanchit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onUpdateSettings(settings.copy(profileName = nameDraft.trim()))
                                savedBanner = "Name saved"
                            },
                            shape = RoundedCornerShape(50),
                        ) { Text("Save") }
                    }
                }
            }

            // ── Hero Health Score Card ──
            if (showHealth) item {
                val score = report?.score ?: 0
                val scoreColor = when {
                    score >= 85 -> Color(0xFF00C48C)
                    score >= 60 -> Color(0xFFFFB020)
                    else -> Color(0xFFFF4D67)
                }
                val animatedSweep by animateFloatAsState(
                    targetValue = (score / 100f) * 360f,
                    label = "health_sweep",
                )
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(scoreColor.copy(alpha = 0.16f), 0f, 360f, false, style = stroke)
                                drawArc(scoreColor, -90f, animatedSweep, false, style = stroke)
                            }
                            if (scanning) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = scoreColor)
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$score", fontFamily = VersMonoFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = scoreColor)
                                    Text("HEALTH", fontFamily = VersMonoFamily, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                when {
                                    scanning -> "Scanning system & router…"
                                    score >= 85 -> "All systems healthy"
                                    score >= 60 -> "Needs quick attention"
                                    else -> "Issues detected"
                                },
                                fontFamily = VersSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                report?.let { "${it.networkLabel} • ${it.localIp}" + if (it.vpnActive) " (VPN)" else "" }
                                    ?: "Tap scan to probe router, routes & SIP",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onRunScan,
                                enabled = !scanning,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Rounded.HealthAndSafety, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (scanning) "Scanning…" else "Full Scan", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // ── Router Latency Strip ──
            if (showHealth) item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "ONT HTTP",
                        value = report?.routerHttpMs?.let { "${it} ms" } ?: "—",
                        sub = ":8080",
                        icon = Icons.Rounded.Router,
                        accent = if (report?.routerHttpMs != null) Color(0xFF00C48C) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        title = "SIP PORT",
                        value = report?.routerSipTlsMs?.let { "${it} ms" } ?: "—",
                        sub = report?.routerHost ?: "—",
                        icon = Icons.Rounded.Lan,
                        accent = if (report?.routerSipTlsMs != null) Color(0xFF00C48C) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ── Auto-Reconnect Engine ──
            if (showHealth) item {
                val phaseColor = when (reconnect.phase) {
                    ReconnectPhase.CONNECTED -> Color(0xFF00C48C)
                    ReconnectPhase.RECONNECTING, ReconnectPhase.RENEWING_CREDS -> Color(0xFF38BDF8)
                    ReconnectPhase.WAITING_RETRY, ReconnectPhase.PAUSED_IN_CALL -> Color(0xFFFFB020)
                    ReconnectPhase.NEEDS_ATTENTION -> Color(0xFFFF4D67)
                    ReconnectPhase.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPulseDot(
                                    color = phaseColor,
                                    pulsing = reconnect.phase == ReconnectPhase.RECONNECTING ||
                                        reconnect.phase == ReconnectPhase.RENEWING_CREDS,
                                )
                                Text("Auto-Reconnect Engine", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Switch(
                                checked = settings.autoReconnect,
                                onCheckedChange = { onUpdateSettings(settings.copy(autoReconnect = it)) },
                            )
                        }
                        Text(reconnect.lastMessage, fontFamily = VersMonoFamily, fontSize = 12.sp, color = phaseColor)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Retries: ${reconnect.attempt} • Auto-healed: ${reconnect.totalRecoveries}",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(
                                onClick = onReconnectNow,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reconnect", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // ── ALL Calling & Audio Settings ──
            if (showCalling) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoctorSectionTitle("Calling & Audio Controls")
                        ToggleRow("Do Not Disturb (DND)", "Silently reject incoming calls with 486", settings.dnd) {
                            onUpdateSettings(settings.copy(dnd = it))
                        }
                        DividerLine()
                        ToggleRow("Call Waiting", "Alert with beeps when a second call arrives", settings.callWaiting) {
                            onUpdateSettings(settings.copy(callWaiting = it))
                        }
                        DividerLine()
                        ToggleRow("Auto-Record Calls", "Save WAV call recordings automatically", settings.autoRecord) {
                            onUpdateSettings(settings.copy(autoRecord = it))
                        }
                        DividerLine()
                        ToggleRow("Default Speakerphone", "Start calls on speaker automatically", settings.speakerphone) {
                            onUpdateSettings(settings.copy(speakerphone = it))
                        }
                        DividerLine()
                        ToggleRow("Echo Cancellation", "Acoustic echo suppression during calls", settings.echoCancellation) {
                            onUpdateSettings(settings.copy(echoCancellation = it))
                        }
                        DividerLine()
                        ToggleRow("Ringtone", "Play ringtone for incoming calls", settings.ringtone) {
                            onUpdateSettings(settings.copy(ringtone = it))
                        }
                        DividerLine()
                        ToggleRow("Call Forwarding (SIP 302)", "Forward incoming calls to another number", settings.forwarding) {
                            onUpdateSettings(settings.copy(forwarding = it, forwardingNumber = fwdNumberDraft.trim()))
                        }
                        if (settings.forwarding) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = fwdNumberDraft,
                                    onValueChange = { fwdNumberDraft = it },
                                    label = { Text("Forward to number") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = fwdNumberDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            onUpdateSettings(settings.copy(forwarding = true, forwardingNumber = clean))
                                            savedBanner = "Forwarding saved"
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                ) { Text("Save") }
                            }
                        }
                    }
                }
            }

            // ── Codecs, Network, Background & Reliability ──
            if (showCalling) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Network, Codecs & Background")
                        ToggleRow("Auto-Refresh Router Creds", "Renew JioFiber/AirFiber temporary credentials", settings.autoRefreshRouter) {
                            onUpdateSettings(settings.copy(autoRefreshRouter = it))
                        }
                        DividerLine()
                        ToggleRow("Background Service", "Keep VersCall online for incoming calls", settings.backgroundService) {
                            onUpdateSettings(settings.copy(backgroundService = it))
                        }
                        DividerLine()
                        ToggleRow("Start on Boot", "Launch landline service after reboot", settings.bootStart) {
                            onUpdateSettings(settings.copy(bootStart = it))
                        }
                        DividerLine()
                        ToggleRow("Dark Mode", "Expressive tonal dark theme", settings.darkMode) {
                            onUpdateSettings(settings.copy(darkMode = it))
                        }
                        DividerLine()
                        Text("Audio Codec Presets", fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { codecsDraft = "AMR-WB, AMR, PCMA, PCMU" },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Jio · AMR-WB", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                            FilledTonalButton(
                                onClick = { codecsDraft = "PCMA, PCMU, AMR-WB, AMR" },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Airtel/BSNL · PCMA", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                        }
                        OutlinedTextField(
                            value = codecsDraft,
                            onValueChange = { codecsDraft = it },
                            label = { Text("Codec order") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = stunDraft,
                            onValueChange = { stunDraft = it },
                            label = { Text("STUN servers") },
                            placeholder = { Text("stun.l.google.com:19302") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = userAgentDraft,
                            onValueChange = { userAgentDraft = it },
                            label = { Text("SIP User-Agent") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = dialPlanDraft,
                            onValueChange = { dialPlanDraft = it },
                            label = { Text("Custom Dial Plan") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                savedBanner ?: "Applies immediately to SIP engine",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                color = if (savedBanner != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(
                                        settings.copy(
                                            audioCodecs = codecsDraft.trim(),
                                            stunServers = stunDraft.trim(),
                                            userAgent = userAgentDraft.trim().ifBlank { "JUICEJFV-1.3.32" },
                                            customDialPlan = dialPlanDraft.trim(),
                                        ),
                                    )
                                    savedBanner = "Saved!"
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) { Text("Save SIP Settings", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }

            // ── Privacy & App Lock ──
            if (showSystem) item {
                var lockPinDraft by remember { mutableStateOf("") }
                var lockFeedback by remember { mutableStateOf<String?>(null) }
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Privacy & App Lock")
                        ToggleRow(
                            "App Lock (4-digit PIN)",
                            if (settings.appLockEnabled && settings.appLockPinHash.isNotBlank()) "Locked on launch & background"
                            else "Require a PIN when opening VersCall",
                            settings.appLockEnabled,
                        ) { enabled ->
                            if (!enabled) {
                                onUpdateSettings(settings.copy(appLockEnabled = false))
                                lockFeedback = "App Lock turned off"
                            } else if (settings.appLockPinHash.isNotBlank()) {
                                onUpdateSettings(settings.copy(appLockEnabled = true))
                                lockFeedback = "App Lock enabled"
                            } else {
                                lockFeedback = "Enter a 4-digit PIN below and tap Save PIN"
                            }
                        }
                        if (settings.appLockEnabled || lockFeedback != null) {
                            OutlinedTextField(
                                value = lockPinDraft,
                                onValueChange = { lockPinDraft = it.filter(Char::isDigit).take(VersAppLock.PIN_LENGTH) },
                                label = { Text(if (settings.appLockPinHash.isNotBlank()) "Change 4-digit PIN" else "Set 4-digit PIN") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    lockFeedback ?: "Uses SHA-256 hash • never stored plain",
                                    fontFamily = VersSansFamily,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                )
                                Button(
                                    onClick = {
                                        if (lockPinDraft.length == VersAppLock.PIN_LENGTH) {
                                            onUpdateSettings(
                                                settings.copy(
                                                    appLockEnabled = true,
                                                    appLockPinHash = VersAppLock.hashPin(lockPinDraft),
                                                ),
                                            )
                                            lockPinDraft = ""
                                            lockFeedback = "PIN saved & App Lock active"
                                        } else {
                                            lockFeedback = "Enter exactly 4 digits"
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                ) { Text("Save PIN", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                            }
                            ToggleRow(
                                "Allow device lock / biometric",
                                "Show screen lock shortcut on keypad when set on phone",
                                settings.appLockUseBiometric,
                            ) { onUpdateSettings(settings.copy(appLockUseBiometric = it)) }
                        }
                    }
                }
            }

            // ── Native Dialer, VoIP & Gateway ──
            if (showSystem) item {
                val isDefaultDialer = remember(context, settings.telecomEnabled) {
                    VersTelecomManager.isDefaultDialer(context)
                }
                val isAccountReg = remember(context, settings.telecomEnabled) {
                    VersTelecomManager.isAccountRegistered(context)
                }
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Native Dialer, VoIP & Gateway")
                        ToggleRow(
                            "Android Telecom PhoneAccount",
                            if (isAccountReg) "Registered with Android Calling Accounts"
                            else "Register VersCall as a native VoIP calling account",
                            settings.telecomEnabled,
                        ) { onUpdateSettings(settings.copy(telecomEnabled = it)) }
                        DividerLine()
                        ToggleRow(
                            "Sync to System Call Log",
                            "Mirror incoming, outgoing & missed calls into Phone app",
                            settings.syncSystemCallLog,
                        ) { onUpdateSettings(settings.copy(syncSystemCallLog = it)) }
                        DividerLine()
                        ToggleRow(
                            "Remote Landline Gateway",
                            "HTTP REST API :${settings.gatewayPort} • mDNS _verscall._tcp",
                            settings.gatewayEnabled,
                        ) { onUpdateSettings(settings.copy(gatewayEnabled = it)) }
                        if (settings.gatewayEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        "Pairing PIN: ${VersGatewayManager.pairingPin}",
                                        fontFamily = VersMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        "Paired: ${VersGatewayManager.pairedCount()} • ${if (VersGatewayManager.running) "Online" else "Starting…"}",
                                        fontFamily = VersMonoFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onRegeneratePin,
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New PIN", fontSize = 12.sp)
                                }
                            }
                        }
                        DividerLine()
                        Text(
                            "Android System Shortcuts",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemActionTile(
                                label = "Calling Accounts",
                                icon = Icons.Rounded.PhoneInTalk,
                                onClick = { VersTelecomManager.openCallingAccounts(context) },
                                modifier = Modifier.weight(1f),
                            )
                            SystemActionTile(
                                label = if (isDefaultDialer) "Default Dialer ✓" else "Default Dialer",
                                icon = Icons.Rounded.Dialpad,
                                highlighted = isDefaultDialer,
                                onClick = { VersTelecomManager.openDefaultDialerPicker(context) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemActionTile(
                                label = "Battery",
                                icon = Icons.Rounded.BatterySaver,
                                onClick = { openBatteryOptimizationSettings(context) },
                                modifier = Modifier.weight(1f),
                            )
                            SystemActionTile(
                                label = "Notifications",
                                icon = Icons.Rounded.NotificationsActive,
                                onClick = { VersTelecomManager.openNotificationSettings(context) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemActionTile(
                                label = "App Info & Perms",
                                icon = Icons.Rounded.Settings,
                                onClick = { VersTelecomManager.openAppDetails(context) },
                                modifier = Modifier.weight(1f),
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                SystemActionTile(
                                    label = "Lock-screen Alerts",
                                    icon = Icons.Rounded.NotificationsActive,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                    "package:${context.packageName}".toUri(),
                                                ),
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                SystemActionTile(
                                    label = "Glass Studio",
                                    icon = Icons.Rounded.Palette,
                                    onClick = onOpenGlassStudio,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // ── Live SIP Errors Caught ──
            if (showHealth && liveIssues.isNotEmpty()) {
                item {
                    Text(
                        "Live SIP Errors Caught",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                }
                items(liveIssues, key = { "live_${it.id}" }) { issue ->
                    IssueCard(issue = issue, onAutoFix = onAutoFix)
                }
            }

            // ── System & Network Health Checks ──
            val findings = report?.issues.orEmpty()
            if (showHealth && findings.isNotEmpty()) {
                item {
                    Text(
                        "System & Network Checks (${findings.size})",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                }
                items(findings, key = { it.id }) { issue ->
                    IssueCard(issue = issue, onAutoFix = onAutoFix)
                }
            }

            // ── About & Credits ──
            if (showSystem) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DoctorSectionTitle("About & Credits")
                        Text(
                            "VersCall v${com.pp.jiocall.BuildConfig.VERSION_NAME} • ${com.pp.jiocall.health.RustCoreBridge.engineVersion()}",
                            fontFamily = VersMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Created & maintained by 07essi. Native Rust diagnostics, Material 3 Expressive liquid-glass UI, Android Telecom, REST gateway, and PJSIP calling.",
                            fontFamily = VersSansFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, "https://github.com/07essi".toUri()),
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        ) {
                            Text(
                                "github.com/07essi",
                                fontFamily = VersMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            },
            contentColor = if (highlighted) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = VersSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DoctorSectionTitle(text: String) {
    Text(
        text = text,
        fontFamily = VersSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DividerLine() {
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontFamily = VersSansFamily, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun QuickHubChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VersSurfaceCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                fontFamily = VersSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    sub: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    VersSurfaceCard(modifier = modifier, cornerRadius = 20.dp) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                Text(title, fontFamily = VersMonoFamily, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, fontFamily = VersMonoFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = accent)
            Text(sub, fontFamily = VersMonoFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun IssueCard(
    issue: DiagnosticIssue,
    onAutoFix: (AutoFixAction) -> Unit,
) {
    val (color, icon) = when (issue.severity) {
        DiagnosticSeverity.OK -> Color(0xFF00C48C) to Icons.Rounded.CheckCircle
        DiagnosticSeverity.INFO -> Color(0xFF38BDF8) to Icons.Rounded.Info
        DiagnosticSeverity.WARN -> Color(0xFFFFB020) to Icons.Rounded.WarningAmber
        DiagnosticSeverity.ERROR -> Color(0xFFFF4D67) to Icons.Rounded.ErrorOutline
    }
    VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        issue.title,
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(issue.category.uppercase(), fontFamily = VersMonoFamily, fontSize = 9.5.sp, color = color)
                }
                Text(
                    issue.detail,
                    fontFamily = VersSansFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (issue.fixHint.isNotBlank()) {
                    Text(
                        "Fix: ${issue.fixHint}",
                        fontFamily = VersSansFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    )
                }
                if (issue.autoFix != AutoFixAction.NONE) {
                    Spacer(Modifier.height(4.dp))
                    val fixFg = when (issue.severity) {
                        DiagnosticSeverity.ERROR -> Color.White
                        else -> Color(0xFF0A0A0C)
                    }
                    Button(
                        onClick = { onAutoFix(issue.autoFix) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = fixFg),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(15.dp), tint = fixFg)
                        Spacer(Modifier.width(5.dp))
                        Text(issue.autoFix.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fixFg)
                    }
                }
            }
        }
    }
}
