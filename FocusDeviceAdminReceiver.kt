package com.focusguard.app

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FocusGuard Anti-Uninstall ON", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return if (CooldownManager.isMonkModeActive(context)) {
            "Monk Mode active hai! ${CooldownManager.getRemainingHoursMinutes(context)} baad hi band hoga."
        } else {
            "FocusGuard protection hatana chahte hain?"
        }
    }
}
