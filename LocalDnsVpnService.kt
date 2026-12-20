package com.focusguard.app

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

class LocalDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startDnsShield()
        return START_STICKY
    }

    private fun startDnsShield() {
        if (vpnInterface != null) return
        val builder = Builder()
            .setSession("AURA DNS Shield")
            .addAddress("10.111.222.1", 24)
            .addDnsServer("185.228.168.168")
            .addDnsServer("185.228.169.168")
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
