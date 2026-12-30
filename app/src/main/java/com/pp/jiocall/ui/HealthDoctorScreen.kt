package com.pp.jiocall.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pp.jiocall.data.AppSettings
import com.pp.jiocall.gateway.VersGatewayManager
import com.pp.jiocall.health.AutoFixAction
import com.pp.jiocall.health.DiagnosticIssue
import com.pp.jiocall.health.DiagnosticSeverity
import com.pp.jiocall.health.ErrorDoctor
import com.pp.jiocall.health.HealthReport
import com.pp.jiocall.health.ReconnectPhase
import com.pp.jiocall.health.ReconnectSnapshot
import com.pp.jiocall.health.RustCoreBridge
import com.pp.jiocall.jio.JioRouter
import com.pp.jiocall.sip.CallRecorder
import com.pp.jiocall.telecom.VersTelecomManager
import com.pp.jiocall.ui.glass.GlassSeedPalette
import com.pp.jiocall.ui.glass.StatusPulseDot
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import com.pp.jiocall.ui.glass.VersSurfaceCard
import com.pp.jiocall.ui.security.VersAppLock

private const val CODEC_PRESET_JIO = "AMR-WB/16000/1 AMR/8000/1 PCMA/8000/1 PCMU/8000/1"
private const val CODEC_PRESET_PCMA = "PCMA/8000/1 PCMU/8000/1 AMR-WB/16000/1 AMR/8000/1"

@Composable
private fun semanticOkColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF34D399) else Color(0xFF047857)

@Composable
private fun semanticWarnColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFBBF24) else Color(0xFFB45309)

@Composable
private fun semanticErrColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFB7185) else Color(0xFFBE123C)

@Composable
private fun semanticInfoColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF38BDF8) else Color(0xFF0369A1)

/**
 * Unified VersCall Command Center organized into 4 focused tabs:
 * - Doctor: Health Score, Latency Probes, Auto-Reconnect, Live SIP Errors & Auto-Fix
 * - Calls: DND, Call Waiting, Forwarding (validated), Audio, Recording + live Storage perm, Dial Plan
 * - Network: Accounts, JioFiber Device Identity (Rust MAC), Codec Presets, STUN/UA, Remote Gateway
 * - App: Profile, Appearance & Glass Studio, App Lock, Background & Telecom, Live Perms, Logs & About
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
    deviceName: String = "",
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
    var fwdError by remember { mutableStateOf<String?>(null) }
    var nameDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var networkSavedBanner by remember { mutableStateOf<String?>(null) }
    var nameSavedBanner by remember { mutableStateOf<String?>(null) }
    var fwdSavedBanner by remember { mutableStateOf<String?>(null) }
    var dialPlanSavedBanner by remember { mutableStateOf<String?>(null) }

    // 0 = Doctor, 1 = Calls, 2 = Network, 3 = App
    var activeSection by rememberSaveable { mutableIntStateOf(0) }
    val showDoctor = activeSection == 0
    val showCalls = activeSection == 1
    val showNetwork = activeSection == 2
    val showApp = activeSection == 3

    // Live permission checks refreshed on ON_RESUME
    var hasStoragePerm by remember { mutableStateOf(CallRecorder.hasPublicStoragePermission(context)) }
    val pm = remember(context) { context.getSystemService(PowerManager::class.java) }
    var ignoringBattery by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true) }
    val nm = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java)
        } else null
    }
    var canFullScreen by remember { mutableStateOf(nm?.canUseFullScreenIntent() != false) }
    var isDefaultDialer by remember(context) { mutableStateOf(VersTelecomManager.isDefaultDialer(context)) }
    var isAccountReg by remember(context) { mutableStateOf(VersTelecomManager.isAccountRegistered(context)) }
    var gatewayRunning by remember { mutableStateOf(VersGatewayManager.running) }
    var gatewayPaired by remember { mutableIntStateOf(VersGatewayManager.pairedCount()) }
    LaunchedEffect(settings.gatewayEnabled) {
        if (settings.gatewayEnabled) {
            repeat(12) {
                gatewayRunning = VersGatewayManager.running
                gatewayPaired = VersGatewayManager.pairedCount()
                if (gatewayRunning) return@LaunchedEffect
                kotlinx.coroutines.delay(500)
            }
        } else {
            gatewayRunning = false
            gatewayPaired = VersGatewayManager.pairedCount()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pm, nm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStoragePerm = CallRecorder.hasPublicStoragePermission(context)
                ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                isDefaultDialer = VersTelecomManager.isDefaultDialer(context)
                isAccountReg = VersTelecomManager.isAccountRegistered(context)
                gatewayRunning = VersGatewayManager.running
                gatewayPaired = VersGatewayManager.pairedCount()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    canFullScreen = nm?.canUseFullScreenIntent() != false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasStoragePerm = granted || CallRecorder.hasPublicStoragePermission(context)
    }

    val openStoragePermission: () -> Unit = {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            legacyStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Doctor & Settings",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "Health • ${RustCoreBridge.engineVersion()}",
                            fontFamily = VersMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val iconTint = MaterialTheme.colorScheme.onBackground
                        IconButton(onClick = onOpenSetupWizard) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Setup Wizard", tint = iconTint)
                        }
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

            // ── Clean 4-Tab Section Bar (Doctor | Calls | Network | App) ──
            item {
                val tabs = listOf("Doctor", "Calls", "Network", "App")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val isTabSelected = activeSection == idx
                        FilledTonalButton(
                            onClick = { activeSection = idx },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isTabSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                contentColor = if (isTabSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics {
                                    role = Role.Tab
                                    selected = isTabSelected
                                },
                        ) {
                            Text(
                                label,
                                fontFamily = VersSansFamily,
                                fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // ═════════════════════════ TAB 0: DOCTOR ═════════════════════════
            if (showDoctor) item {
                val score = report?.score ?: 0
                val scoreColor = when {
                    score >= 85 -> semanticOkColor()
                    score >= 60 -> semanticWarnColor()
                    else -> semanticErrColor()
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

            if (showDoctor) item {
                val okCol = semanticOkColor()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "ONT HTTP",
                        value = report?.routerHttpMs?.let { "${it} ms" } ?: "—",
                        sub = ":8080",
                        icon = Icons.Rounded.Router,
                        accent = if (report?.routerHttpMs != null) okCol else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        title = "SIP PORT",
                        value = report?.routerSipTlsMs?.let { "${it} ms" } ?: "—",
                        sub = report?.routerHost ?: "—",
                        icon = Icons.Rounded.Lan,
                        accent = if (report?.routerSipTlsMs != null) okCol else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (showDoctor) item {
                val phaseColor = when (reconnect.phase) {
                    ReconnectPhase.CONNECTED -> semanticOkColor()
                    ReconnectPhase.RECONNECTING, ReconnectPhase.RENEWING_CREDS -> semanticInfoColor()
                    ReconnectPhase.WAITING_RETRY, ReconnectPhase.PAUSED_IN_CALL -> semanticWarnColor()
                    ReconnectPhase.NEEDS_ATTENTION -> semanticErrColor()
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
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reconnect", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            if (showDoctor && liveIssues.isNotEmpty()) {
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

            val findings = report?.issues.orEmpty()
            if (showDoctor && findings.isNotEmpty()) {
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

            // ═════════════════════════ TAB 1: CALLS ═════════════════════════
            if (showCalls) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoctorSectionTitle("Call Behavior & Rules")
                        ToggleRow("Do Not Disturb (DND)", "Silently reject incoming calls with SIP 486", settings.dnd) {
                            onUpdateSettings(settings.copy(dnd = it))
                        }
                        DividerLine()
                        ToggleRow("Call Waiting", "Alert with beeps when a second call arrives", settings.callWaiting) {
                            onUpdateSettings(settings.copy(callWaiting = it))
                        }
                        DividerLine()
                        ToggleRow("Call Forwarding (SIP 302)", "Redirect incoming calls to another number", settings.forwarding) { enabled ->
                            val clean = fwdNumberDraft.trim()
                            if (enabled && clean.isEmpty()) {
                                fwdError = "Enter a forwarding number first"
                            } else {
                                fwdError = null
                                onUpdateSettings(settings.copy(forwarding = enabled, forwardingNumber = clean))
                            }
                        }
                        if (settings.forwarding || fwdError != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = fwdNumberDraft,
                                    onValueChange = {
                                        fwdNumberDraft = it
                                        fwdError = null
                                        fwdSavedBanner = null
                                    },
                                    label = { Text("Forward to number") },
                                    singleLine = true,
                                    isError = fwdError != null,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = fwdNumberDraft.trim()
                                        if (clean.isEmpty()) {
                                            fwdError = "Number required"
                                        } else {
                                            fwdError = null
                                            onUpdateSettings(settings.copy(forwarding = true, forwardingNumber = clean))
                                            fwdSavedBanner = "Forwarding saved"
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                ) { Text("Save") }
                            }
                            (fwdError ?: fwdSavedBanner)?.let { msg ->
                                Text(
                                    msg,
                                    fontFamily = VersSansFamily,
                                    fontSize = 11.5.sp,
                                    color = if (fwdError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }
                    }
                }
            }

            if (showCalls) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoctorSectionTitle("Audio & Ringtone")
                        ToggleRow("Default Speakerphone", "Start voice calls on loudspeaker", settings.speakerphone) {
                            onUpdateSettings(settings.copy(speakerphone = it))
                        }
                        DividerLine()
                        ToggleRow("Echo Cancellation", "Acoustic echo suppression during calls", settings.echoCancellation) {
                            onUpdateSettings(settings.copy(echoCancellation = it))
                        }
                        DividerLine()
                        ToggleRow("Incoming Ringtone", "Play ringtone for incoming calls", settings.ringtone) {
                            onUpdateSettings(settings.copy(ringtone = it))
                        }
                    }
                }
            }

            if (showCalls) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Call Recording")
                        ToggleRow(
                            "Auto-Record Calls",
                            "Save answered calls silently as 16-bit WAV (zero beep on wire)",
                            settings.autoRecord,
                        ) {
                            onUpdateSettings(settings.copy(autoRecord = it))
                        }
                        DividerLine()
                        PermissionStatusRow(
                            title = "Recording Folder (Music/JioCall)",
                            ok = hasStoragePerm,
                            okText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                "Saved via MediaStore (no All files access needed)"
                            } else {
                                "Storage permission allowed"
                            },
                            missingText = "Permission required — tap to allow",
                            icon = Icons.Rounded.FolderOpen,
                            onClick = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) openStoragePermission else null,
                        )
                    }
                }
            }

            if (showCalls) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Dial Plan (Rust Engine)")
                        OutlinedTextField(
                            value = dialPlanDraft,
                            onValueChange = {
                                dialPlanDraft = it
                                dialPlanSavedBanner = null
                            },
                            label = { Text("Custom Dial Plan (Linksys/Cisco format)") },
                            placeholder = { Text("<0:91>x. or x.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                dialPlanSavedBanner ?: "Leave empty for standard Indian normalization",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                color = if (dialPlanSavedBanner != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(settings.copy(customDialPlan = dialPlanDraft.trim()))
                                    dialPlanSavedBanner = "Dial plan saved"
                                },
                                shape = RoundedCornerShape(50),
                            ) { Text("Save", fontSize = 12.sp) }
                        }
                    }
                }
            }

            // ═════════════════════════ TAB 2: NETWORK ═════════════════════════
            if (showNetwork) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenAccounts) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage SIP & Fiber Accounts", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                            Text("JioFiber, AirFiber, Airtel, BSNL & custom SIP lines", fontFamily = VersSansFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (showNetwork) item {
                val resolvedDevice = deviceName.ifBlank { Build.MODEL }
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("JioFiber / AirFiber Router")
                        ToggleRow(
                            "Auto-Refresh Router Creds",
                            "Renew temporary credentials automatically when they expire",
                            settings.autoRefreshRouter,
                        ) {
                            onUpdateSettings(settings.copy(autoRefreshRouter = it))
                        }
                        DividerLine()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Device Name", fontFamily = VersSansFamily, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(resolvedDevice, fontFamily = VersMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Router Identity (MAC)", fontFamily = VersSansFamily, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(JioRouter.deviceMac(resolvedDevice), fontFamily = VersMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (showNetwork) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Codecs, STUN & User-Agent")
                        Text("One-Tap Codec Presets", fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { codecsDraft = CODEC_PRESET_JIO },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Jio · AMR-WB", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                            FilledTonalButton(
                                onClick = { codecsDraft = CODEC_PRESET_PCMA },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Airtel/BSNL · PCMA", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
                        }
                        OutlinedTextField(
                            value = codecsDraft,
                            onValueChange = { codecsDraft = it; networkSavedBanner = null },
                            label = { Text("Codec order (NAME/clock/rate)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = stunDraft,
                            onValueChange = { stunDraft = it; networkSavedBanner = null },
                            label = { Text("STUN servers") },
                            placeholder = { Text("stun.l.google.com:19302") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = userAgentDraft,
                            onValueChange = { userAgentDraft = it; networkSavedBanner = null },
                            label = { Text("SIP User-Agent") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                networkSavedBanner ?: "STUN & User-Agent apply on restart",
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                color = if (networkSavedBanner != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(
                                        settings.copy(
                                            audioCodecs = codecsDraft.trim().ifBlank { CODEC_PRESET_JIO },
                                            stunServers = stunDraft.trim(),
                                            userAgent = userAgentDraft.trim().ifBlank { "JUICEJFV-1.3.32" },
                                        ),
                                    )
                                    networkSavedBanner = "Saved!"
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) { Text("Save Network", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }

            if (showNetwork) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Remote Landline Gateway")
                        ToggleRow(
                            "Enable LAN/VPN REST Gateway",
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
                                        "Paired: $gatewayPaired • ${if (gatewayRunning) "Online" else "Starting…"}",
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
                    }
                }
            }

            // ═════════════════════════ TAB 3: APP ═════════════════════════
            if (showApp) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Profile & Onboarding")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it; nameSavedBanner = null },
                                label = { Text("Your name") },
                                placeholder = { Text("e.g. Your name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(settings.copy(profileName = nameDraft.trim()))
                                    nameSavedBanner = "Name saved"
                                },
                                shape = RoundedCornerShape(50),
                            ) { Text("Save") }
                        }
                        nameSavedBanner?.let { msg ->
                            Text(
                                msg,
                                fontFamily = VersMonoFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenSetupWizard,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Re-run Setup Wizard")
                        }
                    }
                }
            }

            if (showApp) item {
                val activePal = GlassSeedPalette.of(settings.glassPalette)
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Appearance & Liquid Glass")
                        ToggleRow(
                            "Dark Mode",
                            "Deep tonal dark surfaces across all screens",
                            settings.darkMode,
                        ) { onUpdateSettings(settings.copy(darkMode = it)) }
                        DividerLine()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Glass Studio", fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text(
                                    "${activePal.label} • Blur ${"%.1f".format(settings.glassBlurDp)}dp • Refraction ${settings.glassRefraction.toInt()}",
                                    fontFamily = VersMonoFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = onOpenGlassStudio, shape = RoundedCornerShape(50)) {
                                Icon(Icons.Rounded.Palette, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Customize", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (showApp) item {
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
                                    lockFeedback ?: "Uses salted SHA-256 hash • never stored plain",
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

            if (showApp) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorSectionTitle("Background & Native VoIP")
                        ToggleRow("Background Service", "Keep VersCall online for incoming calls", settings.backgroundService) {
                            onUpdateSettings(settings.copy(backgroundService = it))
                        }
                        DividerLine()
                        ToggleRow("Start on Boot", "Launch landline service after reboot", settings.bootStart) {
                            onUpdateSettings(settings.copy(bootStart = it))
                        }
                        DividerLine()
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
                        PermissionStatusRow(
                            title = "Background Battery Alerts",
                            ok = ignoringBattery,
                            okText = "Unrestricted — stays alive in background",
                            missingText = "Optimized — tap to exempt for reliable calls",
                            icon = Icons.Rounded.BatterySaver,
                            onClick = { openBatteryOptimizationSettings(context) },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            DividerLine()
                            PermissionStatusRow(
                                title = "Lock-screen Call Display",
                                ok = canFullScreen,
                                okText = "Full-screen incoming alerts allowed",
                                missingText = "Blocked — tap to allow lock-screen alerts",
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
                            )
                        }
                        DividerLine()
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
                                label = "Notifications",
                                icon = Icons.Rounded.NotificationsActive,
                                onClick = { VersTelecomManager.openNotificationSettings(context) },
                                modifier = Modifier.weight(1f),
                            )
                            SystemActionTile(
                                label = "App Info & Perms",
                                icon = Icons.Rounded.Settings,
                                onClick = { VersTelecomManager.openAppDetails(context) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (showApp) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenSipLogs) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Terminal, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SIP Packet Trace & Diagnostics", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                            Text("Inspect live SIP messages, headers, and SDP payloads", fontFamily = VersSansFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (showApp) item {
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DoctorSectionTitle("About & Credits")
                        Text(
                            "VersCall v${com.pp.jiocall.BuildConfig.VERSION_NAME} • ${RustCoreBridge.engineVersion()}",
                            fontFamily = VersMonoFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Created & maintained by 07essi. Native Rust core (T9 index, phone formatter, dial plan, diagnostics, MOS & backoff), Material 3 Expressive liquid-glass UI, Android Telecom, REST gateway, and PJSIP calling.",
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
private fun PermissionStatusRow(
    title: String,
    ok: Boolean,
    okText: String,
    missingText: String,
    icon: ImageVector,
    onClick: (() -> Unit)?,
) {
    val accent = if (ok) semanticOkColor() else semanticErrColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(if (ok) okText else missingText, fontFamily = VersSansFamily, fontSize = 11.sp, color = accent)
        }
        if (onClick != null) {
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (ok) "Manage" else "Allow", fontSize = 12.sp)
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
        DiagnosticSeverity.OK -> semanticOkColor() to Icons.Rounded.CheckCircle
        DiagnosticSeverity.INFO -> semanticInfoColor() to Icons.Rounded.Info
        DiagnosticSeverity.WARN -> semanticWarnColor() to Icons.Rounded.WarningAmber
        DiagnosticSeverity.ERROR -> semanticErrColor() to Icons.Rounded.ErrorOutline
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
                    val fixFg = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                        Color(0xFF0A0F14)
                    } else {
                        Color.White
                    }
                    Button(
                        onClick = { onAutoFix(issue.autoFix) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = fixFg),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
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
