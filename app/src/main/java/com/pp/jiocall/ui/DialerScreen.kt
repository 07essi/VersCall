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
import androidx.compose.foundation.layout.heightIn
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    val lookupIndex = remember(contactLookup, contacts) {
        contactLookup ?: ContactLookupIndex(contacts)
    }
    val dialLimit = if (number.isBlank()) 40 else 30
    val useSyncSearch = lookupIndex.rustSynced || lookupIndex.contacts.size <= 400 || number.isBlank()
    val syncMatches = remember(number, lookupIndex, dialLimit, useSyncSearch) {
        if (useSyncSearch) {
            lookupIndex.searchDial(number, limit = dialLimit)
        } else {
            null
        }
    }
    var asyncMatches by remember(lookupIndex) {
        mutableStateOf(lookupIndex.searchDial("", limit = 40))
    }
    LaunchedEffect(number, lookupIndex, dialLimit, useSyncSearch) {
        if (!useSyncSearch) {
            asyncMatches = withContext(Dispatchers.Default) {
                lookupIndex.searchDial(number, limit = dialLimit)
            }
        }
    }
    val matchedContacts = syncMatches ?: asyncMatches
    // O(1) lookup via Rust native hash map / Kotlin bucket index — zero libphonenumber scans!
    val exactMatch = remember(number, lookupIndex) {
        if (number.length >= 3) lookupIndex.resolveName(number) else null
    }

    val placeAudio: (String) -> Unit = remember(lastNumber, activeAccount?.id, onDial) {
        { target ->
            val clean = target.ifBlank { lastNumber }
            if (clean.isBlank()) {
                errorMsg = "Enter a number"
            } else {
                errorMsg = onDial(clean, activeAccount?.id)
            }
        }
    }

    val placeVideo: (String) -> Unit = remember(lastNumber, activeAccount?.id, onDialVideo, onDial) {
        { target ->
            val clean = target.ifBlank { lastNumber }
            if (clean.isBlank()) {
                errorMsg = "Enter a number"
            } else {
                errorMsg = onDialVideo?.invoke(clean, activeAccount?.id) ?: onDial(clean, activeAccount?.id)
            }
        }
    }

    val pasteFromClipboard: () -> Unit = remember(context) {
        {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            val raw = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0)?.coerceToText(context)?.toString()
            } else {
                null
            }
            val clean = extractDialableFromClipboard(raw)
            if (clean.isNotEmpty()) {
                number = clean
                errorMsg = null
            }
        }
    }

    val copyNumber: () -> Unit = remember(context, number) {
        {
            if (number.isNotBlank()) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("number", number))
            }
        }
    }

    val onDigitCallback: (String) -> Unit = remember(haptic) {
        { d ->
            errorMsg = null
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            number += d
        }
    }
    val onLongDigitCallback: (String) -> Unit = remember(haptic, onDialVoicemail, activeAccount?.id) {
        { d ->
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
        }
    }
    val onBackspaceCallback: () -> Unit = remember {
        {
            if (number.isNotEmpty()) {
                errorMsg = null
                number = number.dropLast(1)
            }
        }
    }
    val onClearCallback: () -> Unit = remember {
        {
            errorMsg = null
            number = ""
        }
    }
    val onAudioCallCurrent: () -> Unit = remember(placeAudio, number) { { placeAudio(number) } }
    val onVideoCallCurrent: () -> Unit = remember(placeVideo, number) { { placeVideo(number) } }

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
                        onPickAudio = placeAudio,
                        onPickVideo = placeVideo,
                        modifier = Modifier.weight(1.08f).fillMaxHeight(),
                    )
                    GlassKeypadDeck(
                        number = number,
                        exactMatch = exactMatch,
                        errorMsg = errorMsg,
                        isDark = isDark,
                        keySize = 66.dp,
                        onDigit = onDigitCallback,
                        onLongDigit = onLongDigitCallback,
                        onBackspace = onBackspaceCallback,
                        onClear = onClearCallback,
                        onPaste = pasteFromClipboard,
                        onCopy = copyNumber,
                        onAudioCall = onAudioCallCurrent,
                        onVideoCall = onVideoCallCurrent,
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
                    onPickAudio = placeAudio,
                    onPickVideo = placeVideo,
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
                        onDigit = onDigitCallback,
                        onLongDigit = onLongDigitCallback,
                        onBackspace = onBackspaceCallback,
                        onClear = onClearCallback,
                        onPaste = pasteFromClipboard,
                        onCopy = copyNumber,
                        onAudioCall = onAudioCallCurrent,
                        onVideoCall = onVideoCallCurrent,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickContactsPane(
    contacts: List<DialMatchItem>,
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
                items(
                    items = contacts,
                    key = { it.key },
                    contentType = { "quick_contact" },
                ) { item ->
                    val contact = item.contact
                    val audioClick = remember(contact.number, onPickAudio) { { onPickAudio(contact.number) } }
                    val videoClick = remember(contact.number, onPickVideo) { { onPickVideo(contact.number) } }
                    VersSurfaceCard(
                        cornerRadius = 22.dp,
                        onClick = audioClick,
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
                                    text = item.formattedNumber,
                                    fontFamily = VersMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val callTint = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                                MiniActionCircle(
                                    icon = Icons.Rounded.Videocam,
                                    tint = MaterialTheme.colorScheme.primary,
                                    bg = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f),
                                    contentDescription = "Video call",
                                    onClick = videoClick,
                                )
                                MiniActionCircle(
                                    icon = Icons.Rounded.Call,
                                    tint = callTint,
                                    bg = callTint.copy(alpha = if (isDark) 0.20f else 0.12f),
                                    contentDescription = "Call",
                                    onClick = audioClick,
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
            .size(44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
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
    val displayNumber = remember(number) {
        if (number.isBlank()) "Enter number" else PhoneUtils.formatAsYouTypeFast(number)
    }
    val displayFontSize = when {
        displayNumber.length >= 18 -> 17.sp
        displayNumber.length >= 14 -> 20.sp
        displayNumber.length >= 11 -> 24.sp
        else -> 28.sp
    }
    VersSurfaceCard(
        modifier = modifier,
        cornerRadius = 36.dp,
        tint = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.96f else 0.97f),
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
                    text = displayNumber,
                    fontFamily = if (number.isBlank()) VersSansFamily else VersMonoFamily,
                    fontWeight = if (number.isBlank()) FontWeight.Medium else FontWeight.SemiBold,
                    fontSize = displayFontSize,
                    color = if (number.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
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
                        color = if (errorMsg != null) MaterialTheme.colorScheme.error else accent,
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
                            val keyClick = remember(spec.digit, onDigit) { { onDigit(spec.digit) } }
                            val keyLongClick: (() -> Unit)? = if (spec.digit == "0" || spec.digit == "1") {
                                remember(spec.digit, onLongDigit) { { onLongDigit(spec.digit) } }
                            } else {
                                null
                            }
                            SculptedDialKey(
                                spec = spec,
                                size = keySize,
                                isDark = isDark,
                                onClick = keyClick,
                                onLongClick = keyLongClick,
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
                val vidScaleState = animateFloatAsState(
                    if (vidPressed) 1.06f else 1f,
                    spring(dampingRatio = 0.72f, stiffness = 880f),
                    label = "vs",
                )
                val vidRestShape = remember { RoundedCornerShape(28.dp) }
                val vidPressedShape = remember { RoundedCornerShape(18.dp) }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            val s = vidScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(if (vidPressed) vidPressedShape else vidRestShape)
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
                val callScaleState = animateFloatAsState(
                    if (callPressed) 1.05f else 1f,
                    spring(dampingRatio = 0.72f, stiffness = 880f),
                    label = "cs",
                )
                val callRestShape = remember { RoundedCornerShape(32.dp) }
                val callPressedShape = remember { RoundedCornerShape(20.dp) }
                Box(
                    modifier = Modifier
                        .height(64.dp)
                        .widthIn(min = 160.dp)
                        .graphicsLayer {
                            val s = callScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(if (callPressed) callPressedShape else callRestShape)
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
                val bsScaleState = animateFloatAsState(
                    if (bsPressed) 1.06f else 1f,
                    spring(dampingRatio = 0.72f, stiffness = 880f),
                    label = "bs",
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            val s = bsScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(if (bsPressed) vidPressedShape else vidRestShape)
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
    onLongClick: (() -> Unit)?,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Snappy Material 3 Expressive morph read strictly inside graphicsLayer draw phase
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 900f),
        label = "key_scale",
    )
    val restShape = remember(size) { RoundedCornerShape(size / 2f) }
    val pressedShape = remember { RoundedCornerShape(18.dp) }
    val bg = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.72f else 0.78f)
    }
    val digitColor = if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    val subColor = digitColor.copy(alpha = 0.70f)

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    }

    Box(
        modifier = Modifier
            .width(size * 1.24f)
            .height(size)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(if (pressed) pressedShape else restShape)
            .background(bg)
            .then(clickModifier),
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
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Text(label, fontFamily = VersSansFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
