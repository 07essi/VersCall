package com.pp.jiocall.telecom

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.net.toUri
import com.pp.jiocall.App

/**
 * Registers VersCall as a native Android Telecom PhoneAccount (inspired by jf-landline).
 */
object VersTelecomManager {
    private const val TAG = "VersTelecomManager"
    private const val ACCOUNT_ID = "verscall_voip_account"

    fun handle(context: Context): PhoneAccountHandle =
        PhoneAccountHandle(
            ComponentName(context, VersConnectionService::class.java),
            ACCOUNT_ID,
        )

    fun isAccountRegistered(context: Context): Boolean = runCatching {
        val tm = context.getSystemService(TelecomManager::class.java) ?: return false
        tm.getPhoneAccount(handle(context)) != null
    }.getOrDefault(false)

    fun isDefaultDialer(context: Context): Boolean = runCatching {
        val tm = context.getSystemService(TelecomManager::class.java) ?: return false
        tm.defaultDialerPackage == context.packageName
    }.getOrDefault(false)

    fun openCallingAccounts(context: Context) {
        val candidates = listOf(
            Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openDefaultDialerPicker(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                val intent = runCatching { rm.createRequestRoleIntent(RoleManager.ROLE_DIALER) }.getOrNull()
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(intent) }.isSuccess) return
                }
            }
        }
        val legacy = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(legacy) }.isSuccess) return
        val fallback = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(fallback) }.isSuccess) return
        openAppDetails(context)
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) return
        openAppDetails(context)
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }

    fun registerAccount(context: Context, label: String = "VersCall Landline"): Boolean {
        val tm = context.getSystemService(TelecomManager::class.java) ?: return false
        return runCatching {
            val account = PhoneAccount.builder(handle(context), label)
                .setCapabilities(
                    PhoneAccount.CAPABILITY_SELF_MANAGED or
                        PhoneAccount.CAPABILITY_SUPPORTS_VIDEO_CALLING,
                )
                .addSupportedUriScheme(PhoneAccount.SCHEME_TEL)
                .addSupportedUriScheme(PhoneAccount.SCHEME_SIP)
                .build()
            tm.registerPhoneAccount(account)
            true
        }.onFailure {
            Log.w(TAG, "PhoneAccount registration failed: ${it.message}")
        }.getOrDefault(false)
    }

    fun placeOutgoing(context: Context, number: String, video: Boolean): Boolean {
        val tm = context.getSystemService(TelecomManager::class.java) ?: return false
        return runCatching {
            val uri = Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null)
            val extras = Bundle().apply {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle(context))
                if (video) {
                    putInt(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, android.telecom.VideoProfile.STATE_BIDIRECTIONAL)
                }
            }
            tm.placeCall(uri, extras)
            true
        }.onFailure {
            Log.w(TAG, "Telecom placeCall failed: ${it.message}")
        }.getOrDefault(false)
    }
}

class VersConnectionService : ConnectionService() {
    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest,
    ): Connection {
        val number = request.address?.schemeSpecificPart.orEmpty()
        val conn = VersConnection(this, number)
        conn.setAddress(request.address, TelecomManager.PRESENTATION_ALLOWED)
        conn.setInitializing()
        val app = application as? App
        val acc = app?.accountsFlow?.value?.firstOrNull { it.enabled }
        if (app != null && acc != null && number.isNotBlank()) {
            val video = request.videoState != android.telecom.VideoProfile.STATE_AUDIO_ONLY
            app.engine.dial(acc.id, number, video = video)
            conn.setDialing()
        } else {
            conn.setDisconnected(DisconnectCause(DisconnectCause.ERROR, "No active SIP account"))
            conn.destroy()
        }
        return conn
    }

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest,
    ): Connection {
        val number = request.address?.schemeSpecificPart.orEmpty()
        val conn = VersConnection(this, number)
        conn.setAddress(request.address, TelecomManager.PRESENTATION_ALLOWED)
        conn.setRinging()
        return conn
    }
}

class VersConnection(
    private val service: VersConnectionService,
    private val number: String,
) : Connection() {
    init {
        connectionProperties = PROPERTY_SELF_MANAGED
        connectionCapabilities = CAPABILITY_HOLD or CAPABILITY_SUPPORT_HOLD or CAPABILITY_MUTE
    }

    override fun onAnswer() {
        (service.application as? App)?.engine?.answer()
        setActive()
    }

    override fun onReject() {
        (service.application as? App)?.engine?.hangup()
        setDisconnected(DisconnectCause(DisconnectCause.REJECTED))
        destroy()
    }

    override fun onDisconnect() {
        (service.application as? App)?.engine?.hangup()
        setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
        destroy()
    }

    override fun onHold() {
        val eng = (service.application as? App)?.engine
        if (eng?.call?.value?.onHold == false) eng.toggleHold()
        setOnHold()
    }

    override fun onUnhold() {
        val eng = (service.application as? App)?.engine
        if (eng?.call?.value?.onHold == true) eng.toggleHold()
        setActive()
    }
}
