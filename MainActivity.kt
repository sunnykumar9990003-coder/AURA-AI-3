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
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var dpm: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var voiceAlert: VoiceAlertManager

    private lateinit var ivAvatar: ImageView
    private lateinit var tvCharName: TextView
    private lateinit var tvLiveBadge: TextView
    private lateinit var tvOutput: TextView
    private lateinit var tvMemoryList: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvMonkTimer: TextView
    private lateinit var btnStartAi: Button
    private lateinit var etCommand: EditText
    private lateinit var etMemoryInput: EditText

    private lateinit var panelMemory: LinearLayout
    private lateinit var panelSkills: LinearLayout
    private lateinit var panelCharacter: LinearLayout
    private lateinit var panelSetting: LinearLayout

    private lateinit var tabMemory: Button
    private lateinit var tabSkills: Button
    private lateinit var tabCharacter: Button
    private lateinit var tabSetting: Button

    private var speechRecognizer: SpeechRecognizer? = null
    private var isLiveCallActive = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startService(Intent(this, LocalDnsVpnService::class.java))
            logOutput("Browser DNS Shield VPN active.")
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startLiveCall()
        else Toast.makeText(this, "Mic permission dein", Toast.LENGTH_SHORT).show()
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(this, "Camera permission dein", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, FocusDeviceAdminReceiver::class.java)
        voiceAlert = VoiceAlertManager(this)

        ivAvatar = findViewById(R.id.ivAvatar)
        tvCharName = findViewById(R.id.tvCharName)
        tvLiveBadge = findViewById(R.id.tvLiveBadge)
        tvOutput = findViewById(R.id.tvOutput)
        tvMemoryList = findViewById(R.id.tvMemoryList)
        tvStatus = findViewById(R.id.tvStatus)
        tvMonkTimer = findViewById(R.id.tvMonkTimer)
        btnStartAi = findViewById(R.id.btnStartAi)
        etCommand = findViewById(R.id.etCommand)
        etMemoryInput = findViewById(R.id.etMemoryInput)

        panelMemory = findViewById(R.id.panelMemory)
        panelSkills = findViewById(R.id.panelSkills)
        panelCharacter = findViewById(R.id.panelCharacter)
        panelSetting = findViewById(R.id.panelSetting)

        tabMemory = findViewById(R.id.tabMemory)
        tabSkills = findViewById(R.id.tabSkills)
        tabCharacter = findViewById(R.id.tabCharacter)
        tabSetting = findViewById(R.id.tabSetting)

        // Default Day 1 memory
        if (MemoryManager.getMemories(this).isEmpty()) {
            MemoryManager.addMemory(this, "Day 1: Tum sach mein sun sakti ho?")
        }
        applyCharacter(MemoryManager.getCharacter(this))
        refreshMemories()

        // Tabs
        tabMemory.setOnClickListener { showTab("memory") }
        tabSkills.setOnClickListener { showTab("skills") }
        tabCharacter.setOnClickListener { showTab("character") }
        tabSetting.setOnClickListener { showTab("setting") }

        // Start / Terminate AI Live Call
        btnStartAi.setOnClickListener {
            if (isLiveCallActive) stopLiveCall() else ensureMicAndStartCall()
        }
        ivAvatar.setOnClickListener {
            if (isLiveCallActive) stopLiveCall() else ensureMicAndStartCall()
        }

        // Command Bar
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

        // Memory controls
        findViewById<Button>(R.id.btnSaveMemory).setOnClickListener {
            val txt = etMemoryInput.text.toString().trim()
            if (txt.isNotEmpty()) {
                MemoryManager.addMemory(this, txt)
                etMemoryInput.setText("")
                refreshMemories()
                reply("Yaad rakh liya: $txt")
            }
        }
        findViewById<Button>(R.id.btnClearMemory).setOnClickListener {
            MemoryManager.clearMemories(this)
            refreshMemories()
            logOutput("Memories cleared.")
        }

        // Skills controls
        findViewById<Button>(R.id.btnSkillWhatsApp).setOnClickListener { launchApp("com.whatsapp", "WhatsApp") }
        findViewById<Button>(R.id.btnSkillYouTube).setOnClickListener { launchApp("com.google.android.youtube", "YouTube") }
        findViewById<Button>(R.id.btnSkillFrontCam).setOnClickListener { openCamera(true) }
        findViewById<Button>(R.id.btnSkillBackCam).setOnClickListener { openCamera(false) }
        findViewById<Button>(R.id.btnSkillAlarm).setOnClickListener { setVoiceAlarm(7, 0, "AURA Alarm") }
        findViewById<Button>(R.id.btnSkillCamera).setOnClickListener { openCamera(false) }
        findViewById<Button>(R.id.btnSkillStatus).setOnClickListener { handleCommand("status") }

        // Character controls (both user-uploaded logos)
        findViewById<LinearLayout>(R.id.cardCharCyan).setOnClickListener {
            MemoryManager.saveCharacter(this, "cyan")
            applyCharacter("cyan")
            reply("NOVA mode active hai. Main yahin hoon.")
        }
        findViewById<LinearLayout>(R.id.cardCharAura).setOnClickListener {
            MemoryManager.saveCharacter(this, "aura")
            applyCharacter("aura")
            reply("Namaste boss, AURA aapki raksha ke liye taiyaar hai.")
        }

        // Setting controls (3-Layer 18+ Shield)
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
            if (vpnIntent != null) vpnPermissionLauncher.launch(vpnIntent)
            else {
                startService(Intent(this, LocalDnsVpnService::class.java))
                logOutput("Browser DNS Shield active.")
            }
        }
        findViewById<Button>(R.id.btnMonkMode).setOnClickListener {
            CooldownManager.activateMonkMode(this)
            refreshStatus()
            reply("72 ghante ka Monk Mode lock chalu ho gaya hai.")
        }
    }

    private fun showTab(name: String) {
        panelMemory.visibility = if (name == "memory") View.VISIBLE else View.GONE
        panelSkills.visibility = if (name == "skills") View.VISIBLE else View.GONE
        panelCharacter.visibility = if (name == "character") View.VISIBLE else View.GONE
        panelSetting.visibility = if (name == "setting") View.VISIBLE else View.GONE

        val active = 0xFF00E676.toInt()
        val inactive = 0xFF8EA3B8.toInt()
        tabMemory.setTextColor(if (name == "memory") active else inactive)
        tabSkills.setTextColor(if (name == "skills") active else inactive)
        tabCharacter.setTextColor(if (name == "character") active else inactive)
        tabSetting.setTextColor(if (name == "setting") active else inactive)
    }

    private fun applyCharacter(charId: String) {
        if (charId == "aura") {
            ivAvatar.setImageResource(R.drawable.avatar_aura)
            tvCharName.text = "●  aura is ready"
        } else {
            ivAvatar.setImageResource(R.drawable.avatar_cyan)
            tvCharName.text = "●  love is ready"
        }
    }

    private fun refreshMemories() {
        val list = MemoryManager.getMemories(this)
        tvMemoryList.text = if (list.isEmpty()) {
            "Abhi koi memory saved nahi hai."
        } else {
            list.takeLast(8).joinToString("\n") { "• $it" }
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
            logOutput("Speech recognition available nahi hai.")
            return
        }
        isLiveCallActive = true
        btnStartAi.text = "TERMINATE"
        btnStartAi.setBackgroundColor(0xFFFF4B4B.toInt())
        btnStartAi.setTextColor(0xFFFFFFFF.toInt())
        tvLiveBadge.text = "LIVE"
        tvCharName.text = "●  love is listening"
        reply("Haan boss, sun rahi hoon. Boliye.")
        mainHandler.postDelayed({ if (isLiveCallActive) startListeningOnce() }, 1800)
    }

    private fun stopLiveCall() {
        isLiveCallActive = false
        speechRecognizer?.stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        btnStartAi.text = "START AI"
        btnStartAi.setBackgroundColor(0xFF00E676.toInt())
        btnStartAi.setTextColor(0xFF050C14.toInt())
        tvLiveBadge.text = "READY"
        applyCharacter(MemoryManager.getCharacter(this))
        logOutput("Session terminated.")
    }

    private fun startListeningOnce() {
        if (!isLiveCallActive) return
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { tvCharName.text = "●  listening..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { tvCharName.text = "●  thinking..." }
                override fun onError(error: Int) {
                    if (isLiveCallActive) mainHandler.postDelayed({ startListeningOnce() }, 1200)
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) handleCommand(spoken)
                    if (isLiveCallActive) mainHandler.postDelayed({ startListeningOnce() }, 2200)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        }
        speechRecognizer?.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val cmd = raw.lowercase()
        logOutput("> $raw")
        MemoryManager.addMemory(this, raw)
        refreshMemories()

        when {
            cmd.contains("alarm") || cmd.contains("baje") -> parseAndSetAlarm(cmd)
            cmd.contains("camera") || cmd.contains("photo") -> openCamera(cmd.contains("front") || cmd.contains("selfie"))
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
            cmd.contains("yaad") || cmd.contains("memory") -> {
                val last = MemoryManager.getMemories(this).takeLast(2).joinToString(", ")
                reply("Mujhe yaad hai: $last")
            }
            cmd.contains("stop") || cmd.contains("bye") || cmd.contains("band karo") -> {
                reply("Theek hai, dhyan rakhiyega.")
                stopLiveCall()
            }
            else -> {
                reply("Maine sun liya aur yaad rakh liya. Main yahin hoon.")
            }
        }
    }

    private fun launchApp(pkg: String, label: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            startActivity(intent)
            reply("$label khol rahi hoon.")
        } else {
            reply("$label install nahi mila.")
        }
    }

    private fun parseAndSetAlarm(cmd: String) {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?").find(cmd)
        val hour = match?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = match?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        setVoiceAlarm(hour, minute, "AURA AI Alarm")
    }

    private fun setVoiceAlarm(hour: Int, minute: Int, label: String) {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        try {
            startActivity(intent)
            reply("Alarm set kar rahi hoon: $hour bajkar $minute minute par.")
        } catch (_: Exception) {
            reply("Clock app nahi mila.")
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
            logOutput(if (isFront) "Front Eye opened." else "Back Eye opened.")
        } catch (_: Exception) {
            logOutput("Camera open nahi ho saka.")
        }
    }

    private fun reply(message: String) {
        logOutput("AI: $message")
        MemoryManager.addMemory(this, "AI: $message")
        refreshMemories()
        tvCharName.text = "●  love is speaking"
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
            append("Games: Open ✅ | Settings: Open ✅ | Via/All Browsers: Guarded ✅")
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
