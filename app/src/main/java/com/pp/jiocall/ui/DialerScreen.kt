package com.pp.jiocall.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.data.Account
import com.pp.jiocall.data.ContactItem
import com.pp.jiocall.data.GooglePhoneColors
import com.pp.jiocall.data.PhoneUtils
import com.pp.jiocall.data.SmartDial
import com.pp.jiocall.sip.AccountStatus
import com.pp.jiocall.ui.components.ContactAvatar
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import com.pp.jiocall.ui.glass.VersSurfaceCard

private data class DialKeySpec(val digit: String, val letters: String)

private val DialPadRows = listOf(
    listOf(DialKeySpec("1", "VM"), DialKeySpec("2", "ABC"), DialKeySpec("3", "DEF")),
    listOf(DialKeySpec("4", "GHI"), DialKeySpec("5", "JKL"), DialKeySpec("6", "MNO")),
    listOf(DialKeySpec("7", "PQRS"), DialKeySpec("8", "TUV"), DialKeySpec("9", "WXYZ")),
    listOf(DialKeySpec("*", ""), DialKeySpec("0", "+"), DialKeySpec("#", "")),
)

/**
 * Extracts a clean dialable phone number or SIP URI from clipboard text, stripping
 * surrounding whitespace, formatting punctuation, and optional `tel:` scheme.
 */
internal fun extractDialableFromClipboard(raw: String?): String {
    val src = raw?.trim().orEmpty()
    if (src.isEmpty()) return ""
    val normalized = if (src.startsWith("tel:", ignoreCase = true)) src.substring(4) else src
    val cleaned = PhoneUtils.cleanDialInput(normalized)
    if (cleaned.isEmpty()) return ""
    if (PhoneUtils.isSipUri(cleaned)) return cleaned
    return if (cleaned.any { it.isDigit() }) cleaned else ""
}

@Composable
fun DialerScreen(
    accounts: List<Account>,
    statuses: Map<Long, AccountStatus>,
    contacts: List<ContactItem> = emptyList(),
    initialNumber: String = "",
    lastNumber: String = "",
    expandSignal: Int = 0,
    onDial: (String, Long?) -> String?,
    onDialVideo: ((String, Long?) -> String?)? = null,
    onDialVoicemail: ((Long?) -> Unit)? = null,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
    isDark: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    contactLookup: ContactLookupIndex? = null,
    onInitialNumberConsumed: () -> Unit = {},
    onOpenGlassStudio: () -> Unit = {},
    profileName: String = "",
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var number by rememberSaveable { mutableStateOf(initialNumber) }
    var dialpadExpanded by rememberSaveable { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialNumber) {
        if (initialNumber.isNotEmpty()) {
            number = initialNumber
            dialpadExpanded = true
            onInitialNumberConsumed()
        }
    }
    LaunchedEffect(expandSignal) {
        if (expandSignal > 0) dialpadExpanded = true
    }

    val enabledAccounts = remember(accounts) { accounts.filter { it.enabled } }
    val activeAccount = remember(enabledAccounts, selectedAccountId) {
        enabledAccounts.firstOrNull { it.id == selectedAccountId } ?: enabledAccounts.firstOrNull()
    }
    val regUi = remember(accounts, statuses, isDark) {
        GooglePhoneColors.getRegistrationUiStatus(accounts, statuses, isDark)
    }

    val matchedContacts = remember(number, contacts) {
        if (number.isBlank()) {
            contacts.take(40)
        } else {
            SmartDial.search(contacts, number, isDark).map { it.contact }.take(30)
        }
    }
    val exactMatch = remember(number, contactLookup) {
        if (number.length >= 3) contactLookup?.resolveName(number) else null
    }

    fun placeAudio(target: String = number) {
        val clean = target.ifBlank { lastNumber }
        if (clean.isBlank()) {
            errorMsg = "Enter a number"
            return
        }
        errorMsg = onDial(clean, activeAccount?.id)
    }

    fun placeVideo(target: String = number) {
        val clean = target.ifBlank { lastNumber }
        if (clean.isBlank()) {
            errorMsg = "Enter a number"
            return
        }
        errorMsg = onDialVideo?.invoke(clean, activeAccount?.id) ?: onDial(clean, activeAccount?.id)
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        val clean = raw.filter { it.isDigit() || it in "+*#" }
        if (clean.isNotEmpty()) {
            number = clean
            errorMsg = null
        }
    }

    fun copyNumber() {
        if (number.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("number", number))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        val isWide = maxWidth >= 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 24.dp else 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── Top Glass Header ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (profileName.isNotBlank()) "Hey, $profileName" else "VersCall",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isWide) 22.sp else 19.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // Account / live status pill
                    Box {
                        VersSurfaceCard(
                            cornerRadius = 50.dp,
                            tint = regUi.dotColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            onClick = {
                                if (enabledAccounts.size > 1) showAccountPicker = true else onOpenAccounts()
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(regUi.dotColor),
                                )
                                Text(
                                    text = activeAccount?.label?.ifBlank { regUi.label } ?: regUi.label,
                                    fontFamily = VersMonoFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (enabledAccounts.size > 1) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Switch account",
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = showAccountPicker,
                            onDismissRequest = { showAccountPicker = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            enabledAccounts.forEach { acc ->
                                val selected = acc.id == activeAccount?.id
                                val accStatus = statuses[acc.id]
                                val dot = when {
                                    accStatus?.state == com.pp.jiocall.sip.RegState.REGISTERED -> Color(0xFF00C48C)
                                    accStatus?.state == com.pp.jiocall.sip.RegState.FAILED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(dot),
                                        )
                                    },
                                    text = {
                                        Column {
                                            Text(
                                                text = acc.label.ifBlank { acc.username },
                                                fontFamily = VersSansFamily,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val sub = acc.number().ifBlank { acc.server }
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    fontFamily = VersMonoFamily,
                                                    fontSize = 10.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        selectedAccountId = acc.id
                                        showAccountPicker = false
                                    },
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        "Manage accounts…",
                                        fontFamily = VersSansFamily,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = {
                                    showAccountPicker = false
                                    onOpenAccounts()
                                },
                            )
                        }
                    }
                }

                // Header quick controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(onClick = onOpenGlassStudio) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = "Glass Studio",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onToggleDarkMode) {
                        Icon(
                            if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Accounts & Fiber Setup") },
                                leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
                                onClick = { showMenu = false; onOpenAccounts() },
                            )
                            DropdownMenuItem(
                                text = { Text("Glass Studio") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                                onClick = { showMenu = false; onOpenGlassStudio() },
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                onClick = { showMenu = false; onOpenSettings() },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (isWide) {
                // ── Adaptive Wide Layout: Smart Contacts (Left) + Glass Keypad (Right) ──
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 1040.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    QuickContactsPane(
                        contacts = matchedContacts,
                        totalContacts = contacts.size,
                        query = number,
                        isDark = isDark,
                        onPickAudio = { placeAudio(it) },
                        onPickVideo = { placeVideo(it) },
                        modifier = Modifier.weight(1.08f).fillMaxHeight(),
                    )
                    GlassKeypadDeck(
                        number = number,
                        exactMatch = exactMatch,
                        errorMsg = errorMsg,
                        isDark = isDark,
                        keySize = 66.dp,
                        onDigit = { d ->
                            errorMsg = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            number += d
                        },
                        onLongDigit = { d ->
                            when (d) {
                                "0" -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    number += "+"
                                }
                                "1" -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDialVoicemail?.invoke(activeAccount?.id)
                                }
                            }
                        },
                        onBackspace = {
                            if (number.isNotEmpty()) {
                                errorMsg = null
                                number = number.dropLast(1)
                            }
                        },
                        onClear = {
                            errorMsg = null
                            number = ""
                        },
                        onPaste = { pasteFromClipboard() },
                        onCopy = { copyNumber() },
                        onAudioCall = { placeAudio() },
                        onVideoCall = { placeVideo() },
                        modifier = Modifier.weight(1f).widthIn(max = 420.dp).fillMaxHeight(),
                    )
                }
            } else {
                // ── Compact Phone Layout: Smart Matches (Top) + Sculpted Glass Keypad (Bottom) ──
                QuickContactsPane(
                    contacts = matchedContacts,
                    totalContacts = contacts.size,
                    query = number,
                    isDark = isDark,
                    onPickAudio = { placeAudio(it) },
                    onPickVideo = { placeVideo(it) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                if (dialpadExpanded) {
                    GlassKeypadDeck(
                        number = number,
                        exactMatch = exactMatch,
                        errorMsg = errorMsg,
                        isDark = isDark,
                        keySize = 58.dp,
                        fillHeight = false,
                        onDigit = { d ->
                            errorMsg = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            number += d
                        },
                        onLongDigit = { d ->
                            when (d) {
                                "0" -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    number += "+"
                                }
                                "1" -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDialVoicemail?.invoke(activeAccount?.id)
                                }
                            }
                        },
                        onBackspace = {
                            if (number.isNotEmpty()) {
                                errorMsg = null
                                number = number.dropLast(1)
                            }
                        },
                        onClear = {
                            errorMsg = null
                            number = ""
                        },
                        onPaste = { pasteFromClipboard() },
                        onCopy = { copyNumber() },
                        onAudioCall = { placeAudio() },
                        onVideoCall = { placeVideo() },
                        modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickContactsPane(
    contacts: List<ContactItem>,
    totalContacts: Int,
    query: String,
    isDark: Boolean,
    onPickAudio: (String) -> Unit,
    onPickVideo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (query.isBlank()) "Quick contacts ($totalContacts)"
                    else "Matches for \"$query\" (${contacts.size})",
                    fontFamily = VersSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (contacts.isEmpty()) {
            VersSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Text(
                    text = if (query.isBlank()) "No contacts synced yet.\nGrant Contacts permission to see quick dial matches."
                    else "No matching contacts for \"$query\"",
                    fontFamily = VersSansFamily,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(contacts, key = { "${it.name}_${it.number}" }) { contact ->
                    VersSurfaceCard(
                        cornerRadius = 22.dp,
                        onClick = { onPickAudio(contact.number) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ContactAvatar(
                                name = contact.name,
                                photoUri = contact.photoUri,
                                size = 44.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name.ifBlank { contact.number },
                                    fontFamily = VersSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = PhoneUtils.formatForDisplay(contact.number),
                                    fontFamily = VersMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniActionCircle(
                                    icon = Icons.Rounded.Videocam,
                                    tint = MaterialTheme.colorScheme.primary,
                                    bg = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f),
                                    contentDescription = "Video call",
                                    onClick = { onPickVideo(contact.number) },
                                )
                                MiniActionCircle(
                                    icon = Icons.Rounded.Call,
                                    tint = Color(0xFF00B87C),
                                    bg = Color(0xFF00B87C).copy(alpha = if (isDark) 0.22f else 0.13f),
                                    contentDescription = "Call",
                                    onClick = { onPickAudio(contact.number) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniActionCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassKeypadDeck(
    number: String,
    exactMatch: String?,
    errorMsg: String?,
    isDark: Boolean,
    keySize: Dp,
    fillHeight: Boolean = true,
    onDigit: (String) -> Unit,
    onLongDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit,
    onCopy: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    VersSurfaceCard(
        modifier = modifier,
        cornerRadius = 36.dp,
        tint = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.90f else 0.88f),
    ) {
        Column(
            modifier = (if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(horizontal = 20.dp, vertical = if (fillHeight) 18.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (fillHeight) 12.dp else 9.dp, Alignment.CenterVertically),
        ) {
            // Number display & micro clipboard actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (number.isBlank()) "Enter number" else PhoneUtils.formatForDisplay(number),
                    fontFamily = if (number.isBlank()) VersSansFamily else VersMonoFamily,
                    fontWeight = if (number.isBlank()) FontWeight.Medium else FontWeight.SemiBold,
                    fontSize = if (number.length > 12) 22.sp else 28.sp,
                    color = if (number.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { if (number.isBlank()) onPaste() },
                            onLongClick = { if (number.isNotBlank()) onCopy() else onPaste() },
                        )
                        .padding(vertical = 4.dp),
                )
                AnimatedVisibility(visible = exactMatch != null || errorMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = errorMsg ?: exactMatch.orEmpty(),
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (errorMsg != null) Color(0xFFFF4D67) else accent,
                        maxLines = 1,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    MicroChip(icon = Icons.Rounded.ContentPaste, label = "Paste", onClick = onPaste)
                    if (number.isNotBlank()) {
                        MicroChip(icon = Icons.Rounded.ContentCopy, label = "Copy", onClick = onCopy)
                    }
                }
            }

            // Sculpted tactile key grid
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DialPadRows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { spec ->
                            SculptedDialKey(
                                spec = spec,
                                size = keySize,
                                isDark = isDark,
                                onClick = { onDigit(spec.digit) },
                                onLongClick = { onLongDigit(spec.digit) },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Hero action row: Video circle • Audio Call pill • Backspace
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Video button — chunky Expressive rounded blob
                val vidInteraction = remember { MutableInteractionSource() }
                val vidPressed by vidInteraction.collectIsPressedAsState()
                val vidScale by animateFloatAsState(if (vidPressed) 1.12f else 1f, spring(dampingRatio = 0.55f, stiffness = 550f), label = "vs")
                val vidCorner = if (vidPressed) 18.dp else 28.dp
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { scaleX = vidScale; scaleY = vidScale }
                        .clip(RoundedCornerShape(vidCorner))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(vidInteraction, null, onClick = onVideoCall),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Videocam,
                        contentDescription = "Video call",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Primary Audio Call pill — bold saturated Expressive hero
                val callInteraction = remember { MutableInteractionSource() }
                val callPressed by callInteraction.collectIsPressedAsState()
                val callScale by animateFloatAsState(if (callPressed) 1.09f else 1f, spring(dampingRatio = 0.55f, stiffness = 550f), label = "cs")
                val callCorner = if (callPressed) 20.dp else 32.dp
                Box(
                    modifier = Modifier
                        .height(64.dp)
                        .widthIn(min = 160.dp)
                        .graphicsLayer { scaleX = callScale; scaleY = callScale }
                        .clip(RoundedCornerShape(callCorner))
                        .background(accent)
                        .combinedClickable(
                            interactionSource = callInteraction,
                            indication = null,
                            onClick = onAudioCall,
                            onLongClick = onVideoCall,
                        )
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Call, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                        Text(
                            text = "Call",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Backspace — chunky tonal blob
                val bsInteraction = remember { MutableInteractionSource() }
                val bsPressed by bsInteraction.collectIsPressedAsState()
                val bsScale by animateFloatAsState(if (bsPressed) 1.12f else 1f, spring(dampingRatio = 0.55f, stiffness = 550f), label = "bs")
                val bsCorner = if (bsPressed) 18.dp else 28.dp
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { scaleX = bsScale; scaleY = bsScale }
                        .clip(RoundedCornerShape(bsCorner))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(
                            interactionSource = bsInteraction,
                            indication = null,
                            onClick = onBackspace,
                            onLongClick = onClear,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SculptedDialKey(
    spec: DialKeySpec,
    size: Dp,
    isDark: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // MaterialGlass/docs/motion.md §6: morph into rounded rect + scale up 1.12x on bouncy spring!
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 580f),
        label = "key_scale",
    )
    val corner = if (pressed) 18.dp else size / 2f
    val bg = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.72f else 0.78f)
    }
    val digitColor = if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    val subColor = digitColor.copy(alpha = 0.70f)

    Box(
        modifier = Modifier
            .width(size * 1.24f)
            .height(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = spec.digit,
                fontFamily = VersSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 25.sp,
                lineHeight = 27.sp,
                color = digitColor,
            )
            if (spec.letters.isNotEmpty()) {
                Text(
                    text = spec.letters,
                    fontFamily = VersMonoFamily,
                    fontSize = 8.5.sp,
                    letterSpacing = 1.sp,
                    color = subColor,
                )
            }
        }
    }
}

@Composable
private fun MicroChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
        Text(label, fontFamily = VersSansFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
