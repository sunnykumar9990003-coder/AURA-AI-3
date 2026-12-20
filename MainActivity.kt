package com.focusguard.app

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var dpm: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var tvStatus: TextView
    private lateinit var tvMonkTimer: TextView

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startService(Intent(this, LocalDnsVpnService::class.java))
            Toast.makeText(this, "Browser DNS Shield started", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, FocusDeviceAdminReceiver::class.java)

        tvStatus = findViewById(R.id.tvStatus)
        tvMonkTimer = findViewById(R.id.tvMonkTimer)

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnDeviceAdmin).setOnClickListener {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.device_admin_desc))
            }
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnVpn).setOnClickListener {
            val vpnIntent = VpnService.prepare(this)
            if (vpnIntent != null) {
                vpnPermissionLauncher.launch(vpnIntent)
            } else {
                startService(Intent(this, LocalDnsVpnService::class.java))
                Toast.makeText(this, "Browser DNS Shield active", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnMonkMode).setOnClickListener {
            CooldownManager.activateMonkMode(this)
            Toast.makeText(this, "72-Hour Monk Mode Lock Activated!", Toast.LENGTH_LONG).show()
            refreshStatus()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val accOn = isAccessibilityServiceEnabled()
        val adminOn = dpm.isAdminActive(adminComponent)
        tvStatus.text = buildString {
            appendLine("Accessibility Blocker: ${if (accOn) "ON ✅" else "OFF ❌"}")
            appendLine("Device Admin (Anti-Uninstall): ${if (adminOn) "ON ✅" else "OFF ❌"}")
            append("Blocked: Netflix + All Browsers + Adult Search")
        }
        tvMonkTimer.text = if (CooldownManager.isMonkModeActive(this)) {
            "Monk Mode: ACTIVE (${CooldownManager.getRemainingHoursMinutes(this)})"
        } else {
            "Monk Mode: Inactive"
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(packageName)
    }
}
