package com.mika.ai.os

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

class NetGuardVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null

    companion object {
        const val ACTION_START = "com.mika.ai.os.NETGUARD_START"
        const val ACTION_STOP = "com.mika.ai.os.NETGUARD_STOP"
        const val EXTRA_ALLOWED_PACKAGE = "allowed_package"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var activeGamePackage: String = ""
            private set

        private val ESSENTIAL_AUTH_WHITELIST = listOf(
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.play.games",
            "com.android.vending",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.android.providers.downloads",
            "com.android.chrome"
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val allowedPkg = intent?.getStringExtra(EXTRA_ALLOWED_PACKAGE).orEmpty()
                startTunnel(allowedPkg)
            }
        }
        return START_STICKY
    }

    private fun startTunnel(allowedGamePkg: String) {
        stopTunnel()
        activeGamePackage = allowedGamePkg

        val builder = Builder()
            .setSession("Mika AI Net Guard")
            .addAddress("10.88.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .setMtu(1400)

        runCatching { builder.addDisallowedApplication(packageName) }
        if (allowedGamePkg.isNotBlank()) {
            runCatching { builder.addDisallowedApplication(allowedGamePkg) }
        }
        for (pkg in ESSENTIAL_AUTH_WHITELIST) {
            runCatching { builder.addDisallowedApplication(pkg) }
        }

        vpnInterface = runCatching { builder.establish() }.getOrNull()
        isRunning = vpnInterface != null
    }

    private fun stopTunnel() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        isRunning = false
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }
}
