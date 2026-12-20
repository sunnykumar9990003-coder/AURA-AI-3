package com.focusguard.app

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var dpm: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var voiceAlert: VoiceAlertManager

    private lateinit var tvStatus: TextView
    private lateinit var tvMonkTimer: TextView
    private lateinit var tvMicStatus: TextView
    private lateinit var tvOutput: TextView
    private lateinit var btnLiveCall: Button
    private lateinit var etCommand: EditText

    private var speechRecognizer: SpeechRecognizer? = null
    private var isLiveCallActive = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startService(Intent(this, LocalDnsVpnService::class.java))
            logOutput("Browser DNS Shield VPN started.")
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startLiveCall()
        } else {
            logOutput("Microphone permission denied.")
            Toast.makeText(this, "Live Call ke liye Mic permission dein", Toast.LENGTH_SHORT).show()
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(this, "Camera permission zaroori hai", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, FocusDeviceAdminReceiver::class.java)
        voiceAlert = VoiceAlertManager(this)

        tvStatus = findViewById(R.id.tvStatus)
        tvMonkTimer = findViewById(R.id.tvMonkTimer)
        tvMicStatus = findViewById(R.id.tvMicStatus)
        tvOutput = findViewById(R.id.tvOutput)
        btnLiveCall = findViewById(R.id.btnLiveCall)
        etCommand = findViewById(R.id.etCommand)

        val toggleCall = {
            if (isLiveCallActive) stopLiveCall() else ensureMicAndStartCall()
        }

        findViewById<FrameLayout>(R.id.avatarRing).setOnClickListener { toggleCall() }
        btnLiveCall.setOnClickListener { toggleCall() }

        findViewById<Button>(R.id.btnRun).setOnClickListener {
            val cmd = etCommand.text.toString().trim()
            if (cmd.isNotEmpty()) {
                handleCommand(cmd)
                etCommand.setText("")
            }
        }

        etCommand.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                val cmd = etCommand.text.toString().trim()
                if (cmd.isNotEmpty()) {
                    handleCommand(cmd)
                    etCommand.setText("")
                }
                true
            } else false
        }

        findViewById<Button>(R.id.btnFrontEye).setOnClickListener { openCamera(isFront = true) }
        findViewById<Button>(R.id.btnBackEye).setOnClickListener { openCamera(isFront = false) }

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
                logOutput("Browser DNS Shield already active.")
            }
        }

        findViewById<Button>(R.id.btnMonkMode).setOnClickListener {
            CooldownManager.activateMonkMode(this)
            val msg = "72 ghante ka Monk Mode lock chalu ho gaya hai. Ab dhyan mat bhatkao."
            logOutput(msg)
            voiceAlert.speakNow(msg)
            refreshStatus()
        }
    }

    private fun ensureMicAndStartCall() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startLiveCall() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startLiveCall() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            logOutput("Speech recognition is phone mein available nahi hai.")
            return
        }
        isLiveCallActive = true
        btnLiveCall.text = "End Live Call"
        tvMicStatus.text = "MIC LIVE"
        tvMicStatus.setTextColor(0xFF00E676.toInt())
        logOutput("Live Call started. Boliye: 'open WhatsApp', 'status', 'monk mode'...")
        voiceAlert.speakNow("Namaste boss. Boliye, main aapki kaise madad karoon?")
        mainHandler.postDelayed({ if (isLiveCallActive) startListeningOnce() }, 1800)
    }

    private fun stopLiveCall() {
        isLiveCallActive = false
        speechRecognizer?.stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        btnLiveCall.text = "Start Live Call"
        tvMicStatus.text = "MIC PAUSED"
        tvMicStatus.setTextColor(0xFFFFD54F.toInt())
        logOutput("Live Call ended.")
    }

    private fun startListeningOnce() {
        if (!isLiveCallActive) return
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    tvMicStatus.text = "LISTENING..."
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    tvMicStatus.text = "THINKING..."
                }
                override fun onError(error: Int) {
                    if (isLiveCallActive) {
                        mainHandler.postDelayed({ startListeningOnce() }, 1200)
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) {
                        handleCommand(spoken)
                    }
                    if (isLiveCallActive) {
                        mainHandler.postDelayed({ startListeningOnce() }, 2200)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val cmd = raw.lowercase()
        logOutput("> You: $raw")

        when {
            cmd.contains("whatsapp") -> launchApp("com.whatsapp", "WhatsApp")
            cmd.contains("youtube") -> launchApp("com.google.android.youtube", "YouTube")
            cmd.contains("chrome") -> launchApp("com.android.chrome", "Chrome")
            cmd.contains("instagram") -> launchApp("com.instagram.android", "Instagram")
            cmd.contains("settings") -> {
                startActivity(Intent(Settings.ACTION_SETTINGS))
                reply("Settings khol rahi hoon.")
            }
            cmd.contains("monk mode") || cmd.contains("lock") -> {
                CooldownManager.activateMonkMode(this)
                refreshStatus()
                reply("72 ghante ka Monk Mode lock chalu kar diya hai.")
            }
            cmd.contains("status") -> {
                val acc = if (isAccessibilityServiceEnabled()) "ON" else "OFF"
                val adm = if (dpm.isAdminActive(adminComponent)) "ON" else "OFF"
                reply("Accessibility $acc hai, aur Anti-Uninstall $adm hai.")
            }
            cmd.contains("front") -> openCamera(true)
            cmd.contains("back") || cmd.contains("camera") -> openCamera(false)
            cmd.contains("stop") || cmd.contains("bye") || cmd.contains("band karo") -> {
                reply("Theek hai boss, dhyan rakhiyega.")
                stopLiveCall()
            }
            else -> {
                reply("Main aapke saath hoon boss. Apne focus aur padhai par dhyan dijiye.")
            }
        }
    }

    private fun launchApp(packageName: String, label: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            startActivity(launchIntent)
            reply("$label khol rahi hoon.")
        } else {
            reply("$label phone mein install nahi mila.")
        }
    }

    private fun openCamera(isFront: Boolean) {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra("android.intent.extras.CAMERA_FACING", if (isFront) 1 else 0)
            putExtra("android.intent.extras.LENS_FACING_FRONT", if (isFront) 1 else 0)
            putExtra("android.intent.extra.USE_FRONT_CAMERA", isFront)
        }
        try {
            startActivity(intent)
            logOutput(if (isFront) "Front Eye camera opened." else "Back Eye camera opened.")
        } catch (e: Exception) {
            logOutput("Camera open nahi ho saka.")
        }
    }

    private fun reply(message: String) {
        logOutput("AURA: $message")
        voiceAlert.speakNow(message)
    }

    private fun logOutput(line: String) {
        tvOutput.text = line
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
            append("Blocked: Netflix + All Browsers + 18+ Search")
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

    override fun onDestroy() {
        stopLiveCall()
        voiceAlert.shutdown()
        super.onDestroy()
    }
}
