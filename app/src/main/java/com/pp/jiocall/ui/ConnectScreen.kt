package com.pp.jiocall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pp.jiocall.data.Account
import com.pp.jiocall.data.JioMode
import com.pp.jiocall.jio.JioClient
import com.pp.jiocall.jio.JioRouter
import com.pp.jiocall.ui.glass.VersMonoFamily
import com.pp.jiocall.ui.glass.VersSansFamily
import com.pp.jiocall.ui.glass.VersSurfaceCard
import kotlinx.coroutines.launch

/** OTP attempts before starting over, as the router's own tool allows. */
private const val OTP_ATTEMPTS = 3

private sealed interface ConnectStep {
    data object Discovering : ConnectStep
    data object AskHost : ConnectStep
    data class Checking(val host: String) : ConnectStep
    data class Found(val host: String, val line: JioRouter.RouterAccount) : ConnectStep
    data class Requesting(val host: String, val line: JioRouter.RouterAccount, val mode: JioMode) : ConnectStep
    data class NotRegistered(val host: String, val line: JioRouter.RouterAccount) : ConnectStep
    data class Registering(val host: String, val line: JioRouter.RouterAccount) : ConnectStep
    data class Otp(
        val host: String,
        val line: JioRouter.RouterAccount,
        val session: JioClient.OtpSession,
        val attempts: Int,
    ) : ConnectStep
    data class Verifying(
        val host: String,
        val line: JioRouter.RouterAccount,
        val session: JioClient.OtpSession,
        val attempts: Int,
    ) : ConnectStep
}

/**
 * Expressive Liquid Glass "Connect JioFiber/AirFiber" flow.
 */
@Composable
fun ConnectScreen(
    jio: JioClient,
    hostname: String,
    onDone: (Account) -> Unit,
    onBack: () -> Unit,
) {
    var step by remember { mutableStateOf<ConnectStep>(ConnectStep.Discovering) }
    var hostInput by rememberSaveable { mutableStateOf("") }
    var otpInput by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val found = jio.discover()
        step = if (found != null) ConnectStep.Found(found.first, found.second) else ConnectStep.AskHost
    }

    fun requestCredentials(host: String, line: JioRouter.RouterAccount, mode: JioMode) {
        scope.launch {
            error = null
            step = ConnectStep.Requesting(host, line, mode)
            runCatching { jio.requestCredentials(host, hostname, mode) }
                .onSuccess { answer ->
                    when (answer) {
                        is JioClient.CredentialsAnswer.Credentials ->
                            onDone(JioRouter.newAccount(host, mode, answer.credentials))

                        is JioClient.CredentialsAnswer.Refused ->
                            if (mode == JioMode.PERMANENT) {
                                step = ConnectStep.NotRegistered(host, line)
                            } else {
                                error = buildString {
                                    append("The router refused temporary credentials (${answer.status})")
                                    if (answer.detail.isNotBlank()) append(": ${answer.detail}")
                                }
                                step = ConnectStep.Found(host, line)
                            }
                    }
                }
                .onFailure {
                    error = it.message ?: "Could not get credentials"
                    step = ConnectStep.Found(host, line)
                }
        }
    }

    fun sendOtp(host: String, line: JioRouter.RouterAccount) {
        scope.launch {
            error = null
            step = ConnectStep.Registering(host, line)
            runCatching { jio.registerDevice(host, hostname) }
                .onSuccess {
                    otpInput = ""
                    step = ConnectStep.Otp(host, line, it, 0)
                }
                .onFailure {
                    error = it.message ?: "The router did not send an OTP"
                    step = ConnectStep.NotRegistered(host, line)
                }
        }
    }

    fun verify(host: String, line: JioRouter.RouterAccount, session: JioClient.OtpSession, attempts: Int) {
        if (otpInput.trim().length < 4) {
            error = "Enter the OTP digits from the SMS."
            return
        }
        scope.launch {
            error = null
            step = ConnectStep.Verifying(host, line, session, attempts)
            runCatching { jio.verifyOtp(host, session, otpInput.trim()) }
                .onSuccess { requestCredentials(host, line, JioMode.PERMANENT) }
                .onFailure { failure ->
                    if (attempts + 1 >= OTP_ATTEMPTS) {
                        error = "${failure.message ?: "Wrong OTP"}. Too many attempts; send a new OTP."
                        step = ConnectStep.NotRegistered(host, line)
                    } else {
                        error = failure.message ?: "Wrong OTP"
                        otpInput = ""
                        step = ConnectStep.Otp(host, line, session, attempts + 1)
                    }
                }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Connect JioFiber / AirFiber", onBack = onBack)

        when (val current = step) {
            ConnectStep.Discovering -> BusyCard("Looking for your JioFiber / AirFiber router…")

            ConnectStep.AskHost -> VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Router not detected automatically",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Enter the router IP address — usually 192.168.29.1 on JioFiber / AirFiber Wi-Fi.",
                        fontFamily = VersSansFamily,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Field(hostInput, { hostInput = it }, "Router address", "e.g. 192.168.29.1")
                    Button(
                        onClick = {
                            val host = hostInput.trim()
                            if (host.isBlank()) {
                                error = "Enter your router IP address first."
                                return@Button
                            }
                            scope.launch {
                                error = null
                                step = ConnectStep.Checking(host)
                                runCatching { jio.requestAccount(host) }
                                    .onSuccess { step = ConnectStep.Found(jio.numericHost(host), it) }
                                    .onFailure {
                                        error = it.message
                                        step = ConnectStep.AskHost
                                    }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text("Check router", fontWeight = FontWeight.SemiBold) }
                }
            }

            is ConnectStep.Checking -> BusyCard("Checking ${current.host}…")

            is ConnectStep.Found -> {
                LineDetailsCard(current.host, current.line)
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Register this device",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "The router gives $hostname its own SIP credentials.",
                            fontFamily = VersSansFamily,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { requestCredentials(current.host, current.line, JioMode.PERMANENT) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Register permanently (OTP)", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                        Hint("An OTP is sent to the registered mobile number. These credentials last.")
                        Spacer(Modifier.height(2.dp))
                        FilledTonalButton(
                            onClick = { requestCredentials(current.host, current.line, JioMode.TEMPORARY) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Text("Register temporarily (no OTP)", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        }
                        Hint("Instant setup; credentials expire and renew automatically.")
                    }
                }
            }

            is ConnectStep.Requesting -> BusyCard("Getting ${current.mode.label} SIP credentials…")

            is ConnectStep.NotRegistered -> {
                LineDetailsCard(current.host, current.line)
                VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "One-time OTP needed",
                            fontFamily = VersSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "This device isn't registered for permanent credentials yet. The router will send an OTP to your Jio registered mobile number.",
                            fontFamily = VersSansFamily,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { sendOtp(current.host, current.line) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) { Text("Send OTP", fontWeight = FontWeight.SemiBold) }
                        TextButton(
                            onClick = { step = ConnectStep.Found(current.host, current.line) },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) { Text("Back") }
                    }
                }
            }

            is ConnectStep.Registering -> BusyCard("Asking the router to send an OTP…")

            is ConnectStep.Otp -> VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val to = current.session.sentTo ?: "the registered mobile number"
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Verify OTP", fontFamily = VersSansFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Sent to $to", fontFamily = VersSansFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Field(otpInput, { otpInput = it.filter(Char::isDigit).take(8) }, "OTP code", "Digits from SMS")
                    if (current.attempts > 0) {
                        Hint("${OTP_ATTEMPTS - current.attempts} attempts left")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { verify(current.host, current.line, current.session, current.attempts) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Verify", fontWeight = FontWeight.SemiBold) }
                        FilledTonalButton(
                            onClick = { sendOtp(current.host, current.line) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("New OTP") }
                    }
                }
            }

            is ConnectStep.Verifying -> BusyCard("Checking the OTP…")
        }

        error?.let {
            VersSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            ) {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    fontFamily = VersSansFamily,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BusyCard(text: String) {
    VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(14.dp))
            Text(text, fontFamily = VersSansFamily, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun LineDetailsCard(host: String, line: JioRouter.RouterAccount) {
    VersSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Router, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text(
                        "Your JioFiber / AirFiber Line",
                        fontFamily = VersSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        line.msisdn.ifBlank { host },
                        fontFamily = VersMonoFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            ConnectInfoRow("Phone number", line.msisdn)
            ConnectInfoRow("Router", host)
            if (line.mode.isNotBlank()) ConnectInfoRow("Router type", line.mode)
            if (line.serialNumber.isNotBlank()) ConnectInfoRow("Serial number", line.serialNumber)
            if (line.macAddress.isNotBlank()) ConnectInfoRow("MAC address", line.macAddress)
            if (line.services.isNotEmpty()) ConnectInfoRow("Services", line.services.joinToString(", "))
        }
    }
}

@Composable
private fun ConnectInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = VersSansFamily, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = VersMonoFamily, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
