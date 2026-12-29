package com.pp.jiocall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.data.Account
import com.pp.jiocall.data.IpVersion
import com.pp.jiocall.data.JioMode
import com.pp.jiocall.data.SrtpMode
import com.pp.jiocall.data.Transport
import com.pp.jiocall.sip.AccountStatus
import com.pp.jiocall.sip.RegState
import com.pp.jiocall.ui.glass.StatusPulseDot
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import com.pp.jiocall.ui.glass.VersSurfaceCard

/** Carriers with no automatic provisioning: the user fetches the SIP
 *  credentials from the ONT's web page once and enters them by hand. */
enum class Isp(val title: String, val short: String, val realmHint: String) {
    AIRTEL("Airtel Xstream Fiber", "Airtel", "<circle>.ims.airtel.in"),
    BSNL("BSNL Bharat Fibre", "BSNL", "<circle>.ftth.ims.bsnl.in"),
    OTHER("Any other fiber / PBX", "Other", "your provider's SIP domain");

    /** A fresh account for this carrier: plain manual entry over UDP, which
     *  is what Airtel / BSNL speak (PCMA audio — put PCMA first in Settings). */
    fun preset(): Account = Account(
        label = when (this) {
            AIRTEL -> "Airtel Fiber"
            BSNL -> "BSNL Fiber"
            OTHER -> "SIP"
        },
        transport = Transport.UDP,
    )
}

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    statuses: Map<Long, AccountStatus>,
    onAdd: () -> Unit,
    onConnect: () -> Unit,
    onAddIsp: (Isp) -> Unit,
    onEdit: (Account) -> Unit,
    onToggle: (Account, Boolean) -> Unit,
    onDelete: (Account) -> Unit,
    onRenew: ((Account) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    var help by remember { mutableStateOf<Isp?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Accounts", onBack = onBack) {
            FilledTonalButton(
                onClick = onAdd,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Manual", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }

        if (accounts.isEmpty()) {
            VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Router,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        "No calling lines yet",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Connect your JioFiber or AirFiber router automatically, or add Airtel, BSNL, or any SIP account.",
                        fontFamily = VersSansFamily,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        accounts.forEach { account ->
            val st = statuses[account.id]
            val dotColor = when {
                !account.enabled -> MaterialTheme.colorScheme.outline
                st?.state == RegState.REGISTERED -> Color(0xFF00C48C)
                st?.state == RegState.FAILED -> MaterialTheme.colorScheme.error
                else -> Color(0xFFFFB020)
            }
            val badgeText = when {
                account.provisioning?.mode == JioMode.PERMANENT -> "PERM"
                account.provisioning?.mode == JioMode.TEMPORARY -> "TEMP"
                account.isJio() -> "JIO"
                else -> account.transport.label
            }

            VersSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp,
                onClick = { onEdit(account) },
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (account.isJio()) Icons.Rounded.Router else Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = account.title(),
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = badgeText,
                                    fontFamily = VersMonoFamily,
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = listOf(account.number(), account.host())
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ·  ")
                                    .ifBlank { "Tap to configure" },
                                fontFamily = VersMonoFamily,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPulseDot(
                                    color = dotColor,
                                    pulsing = account.enabled && st?.state == RegState.REGISTERING,
                                    size = 7.dp,
                                )
                                Text(
                                    text = when {
                                        !account.enabled -> "Disabled"
                                        st?.state == RegState.REGISTERED -> "Registered & ready"
                                        st?.state == RegState.REGISTERING -> "Connecting…"
                                        st?.state == RegState.FAILED -> st.reason?.ifBlank { "Registration failed" } ?: "Registration failed"
                                        else -> "Waiting for engine"
                                    },
                                    fontFamily = VersSansFamily,
                                    fontSize = 11.5.sp,
                                    color = if (st?.state == RegState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Switch(
                            checked = account.enabled,
                            onCheckedChange = { onToggle(account, it) },
                        )
                    }

                    if (account.provisioning != null && st?.state == RegState.FAILED && onRenew != null) {
                        FilledTonalButton(
                            onClick = { onRenew(account) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh router credentials", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Primary actions card
        VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onConnect,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(Icons.Rounded.Router, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Connect JioFiber / AirFiber", fontFamily = VersSansFamily, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = onAdd,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add SIP account manually", fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                }
                Text(
                    "Router-provisioned accounts keep their server, username and password locked and renew cleanly.",
                    fontFamily = VersSansFamily,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Airtel / BSNL / Other Fiber guides
        VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Airtel · BSNL · Other Fiber",
                    fontFamily = VersSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "Tap your carrier for quick ONT Voice setup steps, then paste your SIP details.",
                    fontFamily = VersSansFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Isp.entries.forEach { isp ->
                        val icon = when (isp) {
                            Isp.AIRTEL -> Icons.Rounded.CellTower
                            Isp.BSNL -> Icons.Rounded.SettingsEthernet
                            Isp.OTHER -> Icons.Rounded.Dns
                        }
                        FilledTonalButton(
                            onClick = { help = isp },
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(icon, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(isp.short, maxLines = 1, softWrap = false, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    help?.let { isp ->
        IspHelpDialog(
            isp = isp,
            onAdd = {
                help = null
                onAddIsp(isp)
            },
            onDismiss = { help = null },
        )
    }
}

/** One-time guide for a carrier with no auto-provisioning, then hands the
 *  user a pre-filled account editor. */
@Composable
private fun IspHelpDialog(isp: Isp, onAdd: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(isp.title, fontFamily = VersSansFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "VersCall can't read these automatically — copy the SIP details from " +
                        "your ONT once, then paste them in:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                IspStep("1", "Connect your phone to this fiber's Wi-Fi (same network as the ONT).")
                IspStep(
                    "2",
                    "In a browser open your ONT's page — usually 192.168.1.1 or 192.168.100.1 " +
                        "(login is printed on the sticker).",
                )
                IspStep(
                    "3",
                    "Open the Voice / VoIP / SIP tab and copy: Server (proxy), Username, " +
                        "Password and Realm/Domain.",
                )
                IspStep(
                    "4",
                    "No password shown? Ask your ISP (Airtel 121, BSNL 1500 / your LCO).",
                )
                IspStep(
                    "5",
                    "Realm is usually ${isp.realmHint}. Put PCMA (G.711 A-law) first in Doctor & Settings → Codecs.",
                )
            }
        },
        confirmButton = {
            Button(onClick = onAdd, shape = RoundedCornerShape(50)) { Text("Add SIP account") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun IspStep(n: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                n,
                fontFamily = VersMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
fun AccountEditorScreen(
    original: Account,
    isNew: Boolean,
    status: AccountStatus?,
    routerNote: String?,
    onSave: (Account) -> Unit,
    onDelete: (Account) -> Unit,
    onRenew: (Account) -> Unit,
    onBack: () -> Unit,
    onClearRouterNote: () -> Unit,
) {
    val locked = original.provisioning != null
    var label by rememberSaveable(original.id) { mutableStateOf(original.label) }
    var displayName by rememberSaveable(original.id) { mutableStateOf(original.displayName) }
    var username by rememberSaveable(original.id) { mutableStateOf(original.username) }
    var authId by rememberSaveable(original.id) { mutableStateOf(original.authId) }
    var password by rememberSaveable(original.id) { mutableStateOf(original.password) }
    var server by rememberSaveable(original.id) { mutableStateOf(original.server) }
    var proxy by rememberSaveable(original.id) { mutableStateOf(original.proxy) }
    var domain by rememberSaveable(original.id) { mutableStateOf(original.domain) }
    var transportName by rememberSaveable(original.id) { mutableStateOf(original.transport.name) }
    val transport = runCatching { Transport.valueOf(transportName) }.getOrDefault(original.transport)
    var dialingPrefix by rememberSaveable(original.id) { mutableStateOf(original.dialingPrefix) }
    var dialPlan by rememberSaveable(original.id) { mutableStateOf(original.dialPlan) }
    var voicemail by rememberSaveable(original.id) { mutableStateOf(original.voicemailNumber) }
    var publicAddr by rememberSaveable(original.id) { mutableStateOf(original.publicAddr) }
    var hideCid by rememberSaveable(original.id) { mutableStateOf(original.hideCid) }
    var registerRefresh by rememberSaveable(original.id) {
        val shown = if (original.isJio() && original.registerRefresh > 300) 300 else original.registerRefresh
        mutableStateOf(shown.toString())
    }
    var keepAlive by rememberSaveable(original.id) { mutableStateOf(original.keepAlive.toString()) }
    var srtpName by rememberSaveable(original.id) { mutableStateOf(original.srtp.name) }
    var ice by rememberSaveable(original.id) { mutableStateOf(original.ice) }
    var ipVersionName by rememberSaveable(original.id) { mutableStateOf(original.ipVersion.name) }
    var initialAuth by rememberSaveable(original.id) { mutableStateOf(original.initialAuth) }
    var numberUri by rememberSaveable(original.id) { mutableStateOf(original.numberUri) }
    var headers by rememberSaveable(original.id) { mutableStateOf(original.headers) }
    var allowRewrite by rememberSaveable(original.id) { mutableStateOf(original.allowRewrite) }
    var enabled by rememberSaveable(original.id) { mutableStateOf(original.enabled) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showHideCidDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        locked,
        original.username,
        original.authId,
        original.password,
        original.server,
        original.proxy,
        original.domain,
        original.transport,
    ) {
        if (locked) {
            username = original.username
            authId = original.authId
            password = original.password
            server = original.server
            proxy = original.proxy
            domain = original.domain
            transportName = original.transport.name
        }
    }

    fun collect(): Account = original.copy(
        label = label.trim(),
        displayName = displayName,
        username = if (locked) original.username else username.trim(),
        authId = if (locked) original.authId else authId.trim(),
        password = if (locked) original.password else password,
        server = if (locked) original.server else server.trim(),
        proxy = if (locked) original.proxy else proxy.trim(),
        domain = if (locked) original.domain else domain.trim(),
        transport = if (locked) original.transport else transport,
        dialingPrefix = dialingPrefix,
        dialPlan = dialPlan,
        voicemailNumber = voicemail.trim(),
        publicAddr = publicAddr.trim(),
        hideCid = hideCid,
        registerRefresh = registerRefresh.toIntOrNull()?.coerceIn(60, if (original.isJio()) 300 else 3_600) ?: 300,
        keepAlive = keepAlive.toIntOrNull()?.coerceIn(0, 3_600) ?: 15,
        srtp = SrtpMode.entries.firstOrNull { it.name == srtpName } ?: original.srtp,
        ice = ice,
        ipVersion = IpVersion.entries.firstOrNull { it.name == ipVersionName } ?: original.ipVersion,
        initialAuth = initialAuth,
        numberUri = numberUri.trim(),
        headers = headers.trim(),
        allowRewrite = allowRewrite,
        enabled = enabled,
    )

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = { Text("Remove \"${original.title()}\" from this device? This stops incoming calls for this account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(original)
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showHideCidDialog) {
        AlertDialog(
            onDismissRequest = { showHideCidDialog = false },
            title = { Text("Turn on anonymous caller ID?") },
            text = {
                Text(
                    "Many calls may fail if the server does not support hiding the caller ID. " +
                        "Jio does not fully support it, so most calls may show a 404 error " +
                        "or may not connect while this is on.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        hideCid = true
                        showHideCidDialog = false
                    },
                ) { Text("Turn on anyway") }
            },
            dismissButton = {
                TextButton(onClick = { showHideCidDialog = false }) { Text("Cancel") }
            },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(if (isNew) "New account" else "Edit account", onBack = onBack) {
            if (!isNew) {
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete account", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                StatusLine(status)
            }
        }

        if (locked) {
            VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Provisioned from ${original.provisioning?.router}",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Hint(
                        "The router decides the server, user, password and transport. " +
                            if (original.provisioning?.mode == JioMode.TEMPORARY) {
                                "Temporary credentials expire; renew them anytime here."
                            } else {
                                "Permanent credentials stay until this device is removed from the router."
                            },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onRenew(original) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Get new credentials", maxLines = 1, softWrap = false)
                        }
                        if (routerNote != null) {
                            TextButton(onClick = onClearRouterNote) { Text("Dismiss") }
                        }
                    }
                    routerNote?.let {
                        Text(it, fontFamily = VersMonoFamily, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        EditorCard("Identity") {
            Field(label, { label = it }, "Label", "e.g. JioFiber Home")
            Field(displayName, { displayName = it }, "Display name", "Shown to people you call")
        }

        EditorCard("Sign-in") {
            Field(username, { username = it; errorMessage = null }, "Username", "+91… or 1001", enabled = !locked)
            Field(authId, { authId = it }, "Authentication ID", "If different from username", enabled = !locked)
            Field(password, { password = it }, "Password", password = true, enabled = !locked)
            Field(server, { server = it; errorMessage = null }, "Registrar", "host or host:port", enabled = !locked)
            Field(proxy, { proxy = it }, "Outbound proxy", "host:port, optional", enabled = !locked)
            Field(domain, { domain = it; errorMessage = null }, "Domain", "For numbers without a host", enabled = !locked)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Transport.entries.forEach { option ->
                    if (option == transport) {
                        Button(
                            onClick = { transportName = option.name },
                            enabled = !locked,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                        ) { Text(option.label, maxLines = 1, softWrap = false) }
                    } else {
                        OutlinedButton(
                            onClick = { transportName = option.name },
                            enabled = !locked,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                        ) { Text(option.label, maxLines = 1, softWrap = false) }
                    }
                }
            }
            if (locked) Hint("Locked: provisioned by your JioFiber/AirFiber router.")
        }

        EditorCard("Registration") {
            Field(registerRefresh, { registerRefresh = it.filter(Char::isDigit) }, "Refresh (seconds)", keyboardType = KeyboardType.Number)
            Field(keepAlive, { keepAlive = it.filter(Char::isDigit) }, "Keep-alive (seconds, 0 off)", keyboardType = KeyboardType.Number)
            EditorSwitchRow("Enabled", "Register and receive incoming calls", enabled) { enabled = it }
        }

        EditorCard("Media & Security") {
            ChoiceField(
                label = "SRTP encryption",
                current = SrtpMode.entries.firstOrNull { it.name == srtpName }?.label.orEmpty(),
                options = SrtpMode.entries.map { it.label to it.name },
            ) { srtpName = it }
            EditorSwitchRow("ICE", "Find a working media path (needs STUN servers)", ice) { ice = it }
            EditorSwitchRow("Rewrite NAT addresses", "Rewrite Via, Contact & SDP with server-seen IP", allowRewrite) { allowRewrite = it }
            Hint("Jio accounts work best with SRTP off and these switches unchanged.")
        }

        EditorCard("Advanced") {
            ChoiceField(
                label = "IP version",
                current = IpVersion.entries.firstOrNull { it.name == ipVersionName }?.label.orEmpty(),
                options = IpVersion.entries.map { it.label to it.name },
            ) { ipVersionName = it }
            EditorSwitchRow("Empty initial auth header", "Send Authorization header before first challenge (IMS)", initialAuth) { initialAuth = it }
            Field(numberUri, { numberUri = it }, "Number URI template", "sip:{number};user=phone@{domain}")
            OutlinedTextField(
                value = headers,
                onValueChange = { headers = it },
                label = { Text("Custom headers") },
                placeholder = { Text("Name: Value, one per line") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Hint("Template fills {number} and {domain}. Custom headers go on REGISTER and INVITE.")
        }

        EditorCard("Calling") {
            Field(dialingPrefix, { dialingPrefix = it }, "Dialling prefix", "Added to every number")
            Field(dialPlan, { dialPlan = it }, "Dial plan", "pattern=>replacement, | separated")
            Field(voicemail, { voicemail = it }, "Voicemail number", "Optional")
            Field(publicAddr, { publicAddr = it }, "Public address", "Address to advertise in SDP")
            EditorSwitchRow("Hide caller ID", "Sends anonymous From and Privacy: id", hideCid) { want ->
                if (want) showHideCidDialog = true else hideCid = false
            }
        }

        errorMessage?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                fontFamily = VersSansFamily,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Button(
            onClick = {
                val candidate = collect()
                if (!locked && (candidate.username.isBlank() || (candidate.server.isBlank() && candidate.domain.isBlank()))) {
                    errorMessage = "Username and Registrar (or Domain) are required."
                } else {
                    errorMessage = null
                    onSave(candidate)
                }
            },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(
                if (isNew) "Save account" else "Save changes",
                fontFamily = VersSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
        }

        if (!isNew) {
            TextButton(onClick = { showDeleteDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Delete this account", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EditorCard(
    title: String,
    content: @Composable () -> Unit,
) {
    VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title,
                fontFamily = VersSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun EditorSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontFamily = VersSansFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface)
            Hint(subtitle)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Button that opens a small rounded menu, used for the account's enum settings. */
@Composable
private fun ChoiceField(
    label: String,
    current: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        FilledTonalButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("$label: $current", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            options.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text, fontFamily = VersSansFamily) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}
