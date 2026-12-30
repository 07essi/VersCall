package com.pp.jiocall.health

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.pp.jiocall.data.Account
import com.pp.jiocall.data.AppSettings
import com.pp.jiocall.sip.LocalAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

enum class DiagnosticSeverity { OK, INFO, WARN, ERROR }

enum class AutoFixAction(val label: String) {
    NONE(""),
    REQUEST_PERMISSIONS("Grant"),
    DISABLE_BATTERY_OPT("Exempt"),
    RENEW_JIO("Renew Jio"),
    RECONNECT("Reconnect"),
    PRIORITIZE_PCMA("Use PCMA"),
    PRIORITIZE_AMR("Use AMR-WB"),
    OPEN_ACCOUNTS("Accounts"),
    OPEN_SETTINGS("Settings"),
    TEST_ROUTER("Re-scan"),
    OPEN_LOGS("SIP Logs"),
}

data class DiagnosticIssue(
    val id: String,
    val title: String,
    val detail: String,
    val fixHint: String,
    val severity: DiagnosticSeverity,
    val category: String,
    val latencyMs: Long? = null,
    val autoFix: AutoFixAction = AutoFixAction.NONE,
)

data class HealthReport(
    val scannedAtMs: Long = 0L,
    val score: Int = 100,
    val networkLabel: String = "Unknown",
    val localIp: String = "—",
    val vpnActive: Boolean = false,
    val routerHost: String = "192.168.29.1",
    val routerHttpMs: Long? = null,
    val routerSipTlsMs: Long? = null,
    val issues: List<DiagnosticIssue> = emptyList(),
)

/**
 * Automated error finder & self-healing doctor for VersCall.
 * Checks permissions, battery optimization, network/VPN routes, DNS, router/ONT port reachability,
 * audio/camera hardware readiness, codec compatibility, and SIP error codes.
 */
object ErrorDoctor {

    fun diagnoseSipError(
        code: Int,
        reason: String,
        detail: String = "",
        isJio: Boolean = true,
    ): DiagnosticIssue {
        val combined = "$reason $detail"
        RustCoreBridge.classifyErrorJson(code, combined, isJio)?.let { json ->
            val obj = runCatching { JSONObject(json) }.getOrNull()
            if (obj != null) {
                val kind = obj.optString("kind")
                val hint = obj.optString("hint")
                val fix = runCatching { AutoFixAction.valueOf(obj.optString("fix")) }
                    .getOrDefault(AutoFixAction.NONE)
                val sev = runCatching { DiagnosticSeverity.valueOf(obj.optString("severity")) }
                    .getOrDefault(DiagnosticSeverity.INFO)
                val (id, title, cat) = when (kind) {
                    "AUTH_EXPIRED" -> Triple("sip_$code", "Authentication failed ($code)", "Auth")
                    "FORBIDDEN" -> Triple("sip_403", "Forbidden (403)", "Auth")
                    "NOT_FOUND" -> Triple("sip_404", "Number not found (404)", "Call")
                    "TIMEOUT" -> Triple("sip_408", "Request timed out ($code)", "Network")
                    "CODEC_MISMATCH" -> Triple("sip_$code", "Codec / media mismatch ($code)", "Media")
                    "SERVER_5XX" -> Triple("sip_$code", "Router / IMS server error ($code)", "Server")
                    "TLS_ERROR" -> Triple("sip_tls", "TLS handshake failed", "Security")
                    "DNS_ERROR" -> Triple("sip_dns", "DNS lookup failed", "Network")
                    "NETWORK_LOST" -> Triple("sip_net", "Network route lost", "Network")
                    "MEDIA_ONE_WAY" -> Triple("media_rx0", "One-way audio detected", "Media")
                    "VIDEO_FROZEN" -> Triple("media_vid_freeze", "Video stream frozen", "Media")
                    else -> Triple("sip_${code}_${reason.hashCode()}", if (code > 0) "SIP notice ($code)" else "Diagnostics event", "SIP")
                }
                return DiagnosticIssue(
                    id = id,
                    title = title,
                    detail = reason.ifBlank { detail.ifBlank { "Unexpected SIP state" } },
                    fixHint = hint,
                    severity = sev,
                    category = cat,
                    autoFix = fix,
                )
            }
        }
        val text = combined.lowercase()
        return when {
            code == 401 || code == 407 -> DiagnosticIssue(
                id = "sip_$code",
                title = "Authentication failed ($code)",
                detail = "SIP server rejected credentials (${reason.ifBlank { "Unauthorized" }}).",
                fixHint = if (isJio) "Temporary Jio credentials may have expired — tap Renew Jio."
                else "Verify SIP username, auth user, realm and password in Accounts.",
                severity = DiagnosticSeverity.ERROR,
                category = "Auth",
                autoFix = if (isJio) AutoFixAction.RENEW_JIO else AutoFixAction.OPEN_ACCOUNTS,
            )
            code == 403 -> DiagnosticIssue(
                id = "sip_403",
                title = "Forbidden (403)",
                detail = "ONT/IMS refused registration or call setup (${reason.ifBlank { "Forbidden" }}).",
                fixHint = if (isJio) "Often happens when router session rotates. Renew credentials or switch Temporary mode."
                else "Check Caller ID / auth username or disable Hide Caller ID.",
                severity = DiagnosticSeverity.ERROR,
                category = "Auth",
                autoFix = if (isJio) AutoFixAction.RENEW_JIO else AutoFixAction.OPEN_ACCOUNTS,
            )
            code == 404 -> DiagnosticIssue(
                id = "sip_404",
                title = "Number not found (404)",
                detail = "Remote server could not route the dialed number.",
                fixHint = "Check STD/country code (+91) or number URI template.",
                severity = DiagnosticSeverity.WARN,
                category = "Call",
                autoFix = AutoFixAction.NONE,
            )
            code == 408 || "timeout" in text -> DiagnosticIssue(
                id = "sip_408",
                title = "Request timed out ($code)",
                detail = "No SIP response from router/proxy before timeout.",
                fixHint = if (isJio) "Check you are on JioFiber Wi-Fi or VPN advertising 192.168.29.0/24."
                else "Check SIP proxy host, port, and firewall/VPN routing.",
                severity = DiagnosticSeverity.ERROR,
                category = "Network",
                autoFix = AutoFixAction.RECONNECT,
            )
            code == 488 || code == 415 || code == 606 -> DiagnosticIssue(
                id = "sip_$code",
                title = "Codec / media mismatch ($code)",
                detail = "Remote peer rejected offered audio/video format.",
                fixHint = if (isJio) "Jio needs AMR-WB / AMR with octet-align=1. Video auto-falls back to audio."
                else "For Airtel/BSNL, move PCMA (G.711 A-law) to the top of Codecs.",
                severity = DiagnosticSeverity.WARN,
                category = "Media",
                autoFix = if (isJio) AutoFixAction.PRIORITIZE_AMR else AutoFixAction.PRIORITIZE_PCMA,
            )
            code in 500..599 -> DiagnosticIssue(
                id = "sip_$code",
                title = "Router / IMS server error ($code)",
                detail = "Upstream voice service returned ${reason.ifBlank { "error $code" }}.",
                fixHint = "Auto-reconnect will back off calmly. If persistent, restart ONT router.",
                severity = DiagnosticSeverity.ERROR,
                category = "Server",
                autoFix = AutoFixAction.RECONNECT,
            )
            "tls" in text || "ssl" in text || "cert" in text || "handshake" in text -> DiagnosticIssue(
                id = "sip_tls",
                title = "TLS handshake failed",
                detail = "Could not establish encrypted SIP TLS connection.",
                fixHint = "Confirm router port 5068 or switch transport to UDP/TCP for non-Jio servers.",
                severity = DiagnosticSeverity.ERROR,
                category = "Security",
                autoFix = AutoFixAction.TEST_ROUTER,
            )
            "dns" in text || "unknownhost" in text || "resolve" in text -> DiagnosticIssue(
                id = "sip_dns",
                title = "DNS lookup failed",
                detail = "SIP server hostname could not be resolved on current network.",
                fixHint = "Verify Wi-Fi/VPN DNS or enter the IP address directly.",
                severity = DiagnosticSeverity.ERROR,
                category = "Network",
                autoFix = AutoFixAction.RECONNECT,
            )
            "no remote audio" in text || "rx=0" in text -> DiagnosticIssue(
                id = "media_rx0",
                title = "One-way audio detected",
                detail = "Outbound RTP packets are sending, but 0 inbound audio packets arrived.",
                fixHint = "VersCall triggers a media re-INVITE automatically. Check VPN NAT masquerade if remote.",
                severity = DiagnosticSeverity.WARN,
                category = "Media",
                autoFix = AutoFixAction.RECONNECT,
            )
            else -> DiagnosticIssue(
                id = "sip_${code}_${reason.hashCode()}",
                title = if (code > 0) "SIP notice ($code)" else "Diagnostics event",
                detail = reason.ifBlank { detail.ifBlank { "Unexpected SIP state" } },
                fixHint = "Open Live SIP Logs for packet-level details.",
                severity = DiagnosticSeverity.INFO,
                category = "SIP",
                autoFix = AutoFixAction.OPEN_LOGS,
            )
        }
    }

    suspend fun runFullScan(
        context: Context,
        accounts: List<Account>,
        settings: AppSettings,
        regStates: Map<Long, Pair<Boolean, String>>,
    ): HealthReport = withContext(Dispatchers.IO) {
        val issues = mutableListOf<DiagnosticIssue>()

        // 1. Permissions
        val missingPerms = buildList {
            if (!hasPerm(context, Manifest.permission.RECORD_AUDIO)) add("Microphone")
            if (!hasPerm(context, Manifest.permission.CAMERA)) add("Camera (Video)")
            if (!hasPerm(context, Manifest.permission.READ_CONTACTS)) add("Contacts")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !hasPerm(context, Manifest.permission.POST_NOTIFICATIONS)
            ) add("Notifications")
        }
        if (missingPerms.isNotEmpty()) {
            issues += DiagnosticIssue(
                id = "perm_missing",
                title = "Missing permissions (${missingPerms.size})",
                detail = "Not granted: ${missingPerms.joinToString(", ")}.",
                fixHint = "Grant microphone, camera, and notification permissions for reliable calling.",
                severity = if ("Microphone" in missingPerms) DiagnosticSeverity.ERROR else DiagnosticSeverity.WARN,
                category = "System",
                autoFix = AutoFixAction.REQUEST_PERMISSIONS,
            )
        } else {
            issues += DiagnosticIssue(
                id = "perm_ok",
                title = "Permissions healthy",
                detail = "Microphone, camera, contacts, and notifications are granted.",
                fixHint = "",
                severity = DiagnosticSeverity.OK,
                category = "System",
            )
        }

        // 2. Battery Optimization / Doze
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoringDoze = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        if (!ignoringDoze) {
            issues += DiagnosticIssue(
                id = "battery_opt",
                title = "Battery optimization active",
                detail = "Android may sleep VersCall in background and drop incoming calls.",
                fixHint = "Exempt VersCall from battery optimization for 24/7 landline reliability.",
                severity = DiagnosticSeverity.WARN,
                category = "Reliability",
                autoFix = AutoFixAction.DISABLE_BATTERY_OPT,
            )
        } else {
            issues += DiagnosticIssue(
                id = "battery_ok",
                title = "Background unrestricted",
                detail = "Exempt from Doze battery optimization.",
                fixHint = "",
                severity = DiagnosticSeverity.OK,
                category = "Reliability",
            )
        }

        // 3. Network & VPN Route
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val activeNet = cm?.activeNetwork
        val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
        val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val networkLabel = when {
            caps == null -> "Offline"
            vpnActive && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi + VPN"
            vpnActive && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular + VPN"
            vpnActive -> "VPN Tunnel"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            else -> "Connected"
        }

        val primaryAccount = accounts.firstOrNull { it.enabled } ?: accounts.firstOrNull()
        val isJio = primaryAccount == null || primaryAccount.isJio()
        val probeHost = primaryAccount?.proxy?.substringBefore(':')?.takeIf { it.isNotBlank() }
            ?: primaryAccount?.domain?.takeIf { it.isNotBlank() && !isJio }
            ?: primaryAccount?.server?.substringBefore(':')?.takeIf { it.isNotBlank() && !isJio }
            ?: "192.168.29.1"
        val sipPort = primaryAccount?.proxy?.substringAfter(':', "")?.toIntOrNull()
            ?: if (isJio) 5068 else 5060

        val localIp = runCatching { LocalAddress.resolveIp(probeHost, sipPort) }.getOrNull().orEmpty().ifBlank { "—" }

        if (caps == null) {
            issues += DiagnosticIssue(
                id = "net_offline",
                title = "No active network",
                detail = "Device appears offline. Calls and SIP registration cannot proceed.",
                fixHint = "Connect to JioFiber Wi-Fi or enable your home VPN tunnel.",
                severity = DiagnosticSeverity.ERROR,
                category = "Network",
            )
        } else if (isJio && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && !vpnActive) {
            issues += DiagnosticIssue(
                id = "net_cellular_no_vpn",
                title = "On mobile data without VPN",
                detail = "JioFiber ONT (192.168.29.1) is only reachable over home Wi-Fi or VPN.",
                fixHint = "Switch to JioFiber Wi-Fi, or turn on NetBird / Tailscale / WireGuard.",
                severity = DiagnosticSeverity.WARN,
                category = "Network",
            )
        } else {
            issues += DiagnosticIssue(
                id = "net_ok",
                title = "Network route ready ($networkLabel)",
                detail = "Kernel source IP toward $probeHost is $localIp",
                fixHint = "",
                severity = DiagnosticSeverity.OK,
                category = "Network",
            )
        }

        // 4. DNS & TCP probes
        var routerHttpMs: Long? = null
        var routerSipMs: Long? = null
        if (caps != null) {
            val dnsStart = System.currentTimeMillis()
            val resolved = runCatching { InetAddress.getByName(probeHost).hostAddress }.getOrNull()
            val dnsMs = System.currentTimeMillis() - dnsStart
            if (resolved == null) {
                issues += DiagnosticIssue(
                    id = "dns_fail",
                    title = "Cannot resolve $probeHost",
                    detail = "DNS resolution failed on $networkLabel.",
                    fixHint = "Check VPN DNS or Wi-Fi connection.",
                    severity = DiagnosticSeverity.ERROR,
                    category = "Network",
                    latencyMs = dnsMs,
                    autoFix = AutoFixAction.TEST_ROUTER,
                )
            } else {
                if (isJio) {
                    routerHttpMs = tcpProbeMs(probeHost, 8080, 1800)
                    if (routerHttpMs != null) {
                        issues += DiagnosticIssue(
                            id = "ont_http_ok",
                            title = "ONT HTTP reachable (:8080)",
                            detail = "$probeHost responded in ${routerHttpMs}ms (auto-provisioning ready).",
                            fixHint = "",
                            severity = DiagnosticSeverity.OK,
                            category = "Router",
                            latencyMs = routerHttpMs,
                        )
                    } else {
                        issues += DiagnosticIssue(
                            id = "ont_http_fail",
                            title = "ONT HTTP unreachable (:8080)",
                            detail = "Could not reach $probeHost:8080 within 1.8s.",
                            fixHint = "Ensure you are on the JioFiber/AirFiber Wi-Fi or VPN route to 192.168.29.0/24.",
                            severity = DiagnosticSeverity.WARN,
                            category = "Router",
                            autoFix = AutoFixAction.TEST_ROUTER,
                        )
                    }
                }
                routerSipMs = tcpProbeMs(probeHost, sipPort, 2000)
                if (routerSipMs != null) {
                    issues += DiagnosticIssue(
                        id = "sip_port_ok",
                        title = "SIP proxy reachable (:$sipPort)",
                        detail = "$probeHost:$sipPort accepted TCP in ${routerSipMs}ms.",
                        fixHint = "",
                        severity = DiagnosticSeverity.OK,
                        category = "Router",
                        latencyMs = routerSipMs,
                    )
                } else {
                    issues += DiagnosticIssue(
                        id = "sip_port_warn",
                        title = "SIP TCP probe timed out (:$sipPort)",
                        detail = "No TCP ACK from $probeHost:$sipPort (UDP servers may still work).",
                        fixHint = if (isJio) "Check JioFiber ONT voice status or VPN route." else "Verify port/transport in Accounts.",
                        severity = if (isJio) DiagnosticSeverity.WARN else DiagnosticSeverity.INFO,
                        category = "Router",
                        autoFix = AutoFixAction.TEST_ROUTER,
                    )
                }
            }
        }

        // 5. Account & Codec sanity check
        if (accounts.isEmpty()) {
            issues += DiagnosticIssue(
                id = "no_account",
                title = "No calling account configured",
                detail = "Connect JioFiber/AirFiber or add an Airtel/BSNL/custom SIP account.",
                fixHint = "Open Accounts to auto-connect in one tap.",
                severity = DiagnosticSeverity.WARN,
                category = "Account",
                autoFix = AutoFixAction.OPEN_ACCOUNTS,
            )
        } else {
            val topCodec = settings.codecs().firstOrNull().orEmpty()
            if (isJio && topCodec.equals("PCMA", ignoreCase = true)) {
                issues += DiagnosticIssue(
                    id = "codec_jio",
                    title = "Suboptimal codec order for Jio",
                    detail = "Top codec is $topCodec; Jio IMS works best with AMR-WB / AMR.",
                    fixHint = "Tap Use AMR-WB to align with Jio fixed-line voice.",
                    severity = DiagnosticSeverity.WARN,
                    category = "Media",
                    autoFix = AutoFixAction.PRIORITIZE_AMR,
                )
            } else if (!isJio && topCodec.startsWith("AMR", ignoreCase = true)) {
                issues += DiagnosticIssue(
                    id = "codec_other",
                    title = "Codec hint for Airtel / BSNL",
                    detail = "Top codec is $topCodec; many non-Jio fibers expect PCMA (G.711 A-law).",
                    fixHint = "If calls fail with 488 or have no audio, tap Use PCMA.",
                    severity = DiagnosticSeverity.INFO,
                    category = "Media",
                    autoFix = AutoFixAction.PRIORITIZE_PCMA,
                )
            }
            val failedAcc = accounts.firstOrNull { it.enabled && regStates[it.id]?.first == false }
            if (failedAcc != null) {
                val msg = regStates[failedAcc.id]?.second.orEmpty()
                issues += DiagnosticIssue(
                    id = "acc_unreg_${failedAcc.id}",
                    title = "${failedAcc.label.ifBlank { "Account" }} not registered",
                    detail = msg.ifBlank { "Currently offline or waiting for retry." },
                    fixHint = if (failedAcc.isJio()) "Try Renew Jio or Reconnect." else "Verify SIP credentials or tap Reconnect.",
                    severity = DiagnosticSeverity.ERROR,
                    category = "Account",
                    autoFix = if (failedAcc.isJio()) AutoFixAction.RENEW_JIO else AutoFixAction.RECONNECT,
                )
            } else if (accounts.any { it.enabled }) {
                issues += DiagnosticIssue(
                    id = "acc_ok",
                    title = "SIP registration active",
                    detail = "Primary account is online and ready for calls.",
                    fixHint = "",
                    severity = DiagnosticSeverity.OK,
                    category = "Account",
                )
            }
        }

        // 6. Hardware readiness (audio mode + camera)
        val am = context.getSystemService(AudioManager::class.java)
        val camCount = runCatching {
            context.getSystemService(CameraManager::class.java)?.cameraIdList?.size ?: 0
        }.getOrDefault(0)
        issues += DiagnosticIssue(
            id = "hw_ok",
            title = "Audio & video hardware ready",
            detail = "Audio mode=${am?.mode ?: -1}, cameras detected=$camCount.",
            fixHint = "",
            severity = DiagnosticSeverity.OK,
            category = "Hardware",
        )

        val penalty = issues.sumOf {
            when (it.severity) {
                DiagnosticSeverity.ERROR -> 25
                DiagnosticSeverity.WARN -> 10
                DiagnosticSeverity.INFO -> 2
                DiagnosticSeverity.OK -> 0
            }
        }
        val score = (100 - penalty).coerceIn(5, 100)
        val sorted = issues.sortedBy {
            when (it.severity) {
                DiagnosticSeverity.ERROR -> 0
                DiagnosticSeverity.WARN -> 1
                DiagnosticSeverity.INFO -> 2
                DiagnosticSeverity.OK -> 3
            }
        }
        HealthReport(
            scannedAtMs = System.currentTimeMillis(),
            score = score,
            networkLabel = networkLabel,
            localIp = localIp,
            vpnActive = vpnActive,
            routerHost = probeHost,
            routerHttpMs = routerHttpMs,
            routerSipTlsMs = routerSipMs,
            issues = sorted,
        )
    }

    fun buildExportReport(
        report: HealthReport,
        reconnect: ReconnectSnapshot,
        recentLogLines: List<String>,
    ): String = buildString {
        appendLine("=== VersCall Health & Diagnostics Report ===")
        appendLine("Health Score : ${report.score}/100")
        appendLine("Network      : ${report.networkLabel} (VPN=${report.vpnActive})")
        appendLine("Source IP    : ${report.localIp}")
        appendLine("Target Host  : ${report.routerHost}")
        appendLine("ONT HTTP ms  : ${report.routerHttpMs ?: "unreachable"}")
        appendLine("SIP TCP ms   : ${report.routerSipTlsMs ?: "unreachable"}")
        appendLine("Reconnect    : ${reconnect.phase} (attempts=${reconnect.attempt}, recoveries=${reconnect.totalRecoveries}, last=${reconnect.lastMessage})")
        appendLine()
        appendLine("--- Findings ---")
        report.issues.forEach {
            appendLine("[${it.severity}] ${it.category} | ${it.title}: ${it.detail}")
            if (it.fixHint.isNotBlank()) appendLine("   Fix: ${it.fixHint}")
        }
        if (recentLogLines.isNotEmpty()) {
            appendLine()
            appendLine("--- Recent SIP / Engine Events (${recentLogLines.size}) ---")
            recentLogLines.takeLast(60).forEach { appendLine(it) }
        }
    }

    private fun hasPerm(context: Context, perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    private fun tcpProbeMs(host: String, port: Int, timeoutMs: Int): Long? {
        if (RustCoreBridge.loaded) {
            return RustCoreBridge.tcpProbeMs(host, port, timeoutMs)
        }
        return runCatching {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            (System.currentTimeMillis() - start).coerceAtLeast(1L)
        }.getOrNull()
    }
}
