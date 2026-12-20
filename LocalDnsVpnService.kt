package com.focusguard.app

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

/**
 * Starter Local DNS VPN Shield.
 * Routes DNS requests to CleanBrowsing Adult Filter (185.228.168.168 / 185.228.169.168)
 * to block adult domains across browsers & Incognito mode.
 *
 * Note: For full production packet forwarding, integrate a TUN packet loop
 * or a lightweight DNS-only packet parser on vpnInterface.
 */
class LocalDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startDnsShield()
        return START_STICKY
    }

    private fun startDnsShield() {
        if (vpnInterface != null) return
        val builder = Builder()
            .setSession("FocusGuard DNS Shield")
            .addAddress("10.111.222.1", 24)
            .addDnsServer("185.228.168.168") // CleanBrowsing Adult Filter Primary
            .addDnsServer("185.228.169.168") // CleanBrowsing Adult Filter Secondary
            .addRoute("185.228.168.168", 32)
            .addRoute("185.228.169.168", 32)

        vpnInterface = builder.establish()
    }

    override fun onDestroy() {
        vpnInterface?.close()
        vpnInterface = null
        super.onDestroy()
    }
}
