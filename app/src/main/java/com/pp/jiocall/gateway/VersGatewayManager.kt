package com.pp.jiocall.gateway

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import com.pp.jiocall.App
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Optional Remote Landline Gateway HTTP REST API (:8088) + mDNS discovery (_verscall._tcp.),
 * inspired by jf-landline so companion devices on the LAN/VPN can monitor status,
 * pair with a 4-digit PIN, and trigger/hang up calls.
 */
object VersGatewayManager {
    private const val TAG = "VersGateway"
    const val DEFAULT_PORT = 8088
    private const val SERVICE_TYPE = "_verscall._tcp."

    @Volatile var running: Boolean = false
        private set
    @Volatile var pairingPin: String = generatePin()
        private set

    private val tokens = ConcurrentHashMap.newKeySet<String>()
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var nsdManager: NsdManager? = null
    private var nsdListener: NsdManager.RegistrationListener? = null
    private val pool = Executors.newCachedThreadPool()
    private val rng = SecureRandom()

    fun regeneratePin(): String {
        pairingPin = generatePin()
        return pairingPin
    }

    fun pairedCount(): Int = tokens.size

    fun clearTokens() {
        tokens.clear()
    }

    @Synchronized
    fun start(app: App, port: Int = DEFAULT_PORT) {
        if (running) return
        running = true
        acceptThread = Thread({
            runCatching {
                val ss = ServerSocket(port)
                serverSocket = ss
                registerMdns(app, port)
                Log.i(TAG, "VersCall Gateway listening on :$port (PIN=$pairingPin)")
                while (running && !ss.isClosed) {
                    val client = ss.accept()
                    pool.execute { handleClient(app, client) }
                }
            }.onFailure {
                if (running) Log.w(TAG, "Gateway stopped: ${it.message}")
            }
            running = false
        }, "vers-gateway-accept").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        unregisterMdns()
    }

    private fun handleClient(app: App, socket: Socket) {
        socket.use { s ->
            s.soTimeout = 5_000
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val out = s.getOutputStream()
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')

            val headers = mutableMapOf<String, String>()
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val k = line.substring(0, colon).trim().lowercase()
                    val v = line.substring(colon + 1).trim()
                    headers[k] = v
                    if (k == "content-length") contentLength = v.toIntOrNull()?.coerceIn(0, 16_384) ?: 0
                }
            }

            if (method == "OPTIONS") {
                sendJson(out, 200, JSONObject().put("ok", true))
                return
            }

            val bodyText = if (contentLength > 0) {
                val buf = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = reader.read(buf, read, contentLength - read)
                    if (n <= 0) break
                    read += n
                }
                String(buf, 0, read)
            } else ""

            val authToken = headers["authorization"]?.removePrefix("Bearer ")?.trim().orEmpty()
            val authorized = authToken.isNotEmpty() && tokens.contains(authToken)

            when {
                method == "GET" && path == "/api/status" -> {
                    val acc = app.accountsFlow.value.firstOrNull { it.enabled }
                    val reg = acc?.let { app.engine.statuses.value[it.id]?.state == com.pp.jiocall.sip.RegState.REGISTERED } ?: false
                    val call = app.engine.call.value
                    val (battery, charging) = batteryStatus(app)
                    val json = JSONObject()
                        .put("status", if (call != null) call.state.name else "IDLE")
                        .put("registered", reg)
                        .put("account", acc?.label ?: "")
                        .put("number", acc?.username ?: "")
                        .put("activeCallNumber", call?.number ?: JSONObject.NULL)
                        .put("batteryLevel", battery)
                        .put("isCharging", charging)
                        .put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}")
                        .put("port", DEFAULT_PORT)
                        .put("pairedDevices", tokens.size)
                        .put("timestamp", System.currentTimeMillis())
                    sendJson(out, 200, json)
                }

                method == "POST" && path == "/api/pair" -> {
                    val req = runCatching { JSONObject(bodyText) }.getOrNull()
                    val pin = req?.optString("pin").orEmpty()
                    if (pin != pairingPin) {
                        sendJson(out, 403, JSONObject().put("error", "Invalid PIN"))
                        return
                    }
                    val token = ByteArray(16).also { rng.nextBytes(it) }.joinToString("") { "%02x".format(it) }
                    tokens += token
                    val acc = app.accountsFlow.value.firstOrNull { it.enabled }
                    sendJson(
                        out,
                        200,
                        JSONObject()
                            .put("status", "PAIRED")
                            .put("token", token)
                            .put("number", acc?.username ?: "")
                            .put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}"),
                    )
                }

                method == "POST" && path == "/api/call" -> {
                    if (!authorized) {
                        sendJson(out, 401, JSONObject().put("error", "Unauthorized"))
                        return
                    }
                    val req = runCatching { JSONObject(bodyText) }.getOrNull()
                    val number = req?.optString("number")?.trim().orEmpty()
                    val video = req?.optBoolean("video", false) ?: false
                    val acc = app.accountsFlow.value.firstOrNull { it.enabled }
                    if (number.isBlank() || acc == null) {
                        sendJson(out, 400, JSONObject().put("error", "Missing number or active account"))
                        return
                    }
                    app.engine.dial(acc.id, number, video = video)
                    sendJson(out, 200, JSONObject().put("status", "CALLING").put("number", number).put("video", video))
                }

                method == "POST" && path == "/api/hangup" -> {
                    if (!authorized) {
                        sendJson(out, 401, JSONObject().put("error", "Unauthorized"))
                        return
                    }
                    app.engine.hangup()
                    sendJson(out, 200, JSONObject().put("status", "HANGUP_REQUESTED"))
                }

                else -> sendJson(out, 404, JSONObject().put("error", "Not found"))
            }
        }
    }

    private fun sendJson(out: OutputStream, status: Int, json: JSONObject) {
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            else -> "Not Found"
        }
        val body = json.toString().toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: application/json\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Headers: Content-Type, Authorization\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        out.write(header)
        out.write(body)
        out.flush()
    }

    private fun batteryStatus(context: Context): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    private fun registerMdns(context: Context, port: Int) {
        runCatching {
            val info = NsdServiceInfo().apply {
                serviceName = "VersCall-Gateway"
                serviceType = SERVICE_TYPE
                this.port = port
                setAttribute("version", "1.0")
                setAttribute("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            }
            val nm = context.getSystemService(NsdManager::class.java) ?: return
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            nsdManager = nm
            nsdListener = listener
            nm.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterMdns() {
        val nm = nsdManager
        val listener = nsdListener
        if (nm != null && listener != null) {
            runCatching { nm.unregisterService(listener) }
        }
        nsdManager = null
        nsdListener = null
    }

    private fun generatePin(): String = "%04d".format(SecureRandom().nextInt(10_000))
}
