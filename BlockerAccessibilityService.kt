package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BlockerAccessibilityService : AccessibilityService() {

    private lateinit var voiceAlert: VoiceAlertManager
    private val handler = Handler(Looper.getMainLooper())
    private var lastBlockTime = 0L
    private val gameCache = mutableMapOf<String, Boolean>()

    private val blockedAppPackages = setOf(
        "com.netflix.mediaclient"
    )

    private val blockedWholeWords = listOf(
        "sex", "porn", "puna", "xxx", "xnx", "xnxx",
        "xvideos", "xhamster", "pornhub", "brazzers",
        "redtube", "onlyfans", "hentai", "nude", "nudes",
        "xxxvideo", "chudai"
    ).map { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE) }

    // Standalone "18+" NOT blocked — only adult combinations & domains
    private val blockedPhrases = listOf(
        "18+sex", "81+sex", "18+porn", "puna18+", "18+xxx",
        "18+video", "sexvideo", "sexvideos",
        "pornvideo", "punavideo", "adultvideo", "bluefilm",
        "xnxx.com", "xvideos.com", "pornhub.com", "xhamster",
        "qorno.com", "freeporn", "xxxmovies"
    )

    private val settingsPackages = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller"
    )

    private val protectedSettingsTerms = listOf(
        "focusguard", "aura ai shield", "downloaded apps",
        "device admin apps", "deactivate", "uninstall",
        "force stop", "private dns"
    )

    private val ignoredExactPackages = setOf(
        "com.focusguard.app",
        "com.android.systemui",
        "com.android.launcher",
        "com.oppo.launcher",
        "com.realme.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.miui.home",
        "com.sec.android.app.launcher"
    )

    override fun onCreate() {
        super.onCreate()
        voiceAlert = VoiceAlertManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkgName = event?.packageName?.toString() ?: return
        val pkgLower = pkgName.lowercase()

        if (pkgName in ignoredExactPackages || pkgLower.contains("launcher")) return
        if (isGameApp(pkgName)) return

        if (pkgName in blockedAppPackages) {
            blockAndClose("Netflix block hai. Apne focus par dhyan dijiye.")
            return
        }

        if (CooldownManager.isMonkModeActive(this) && pkgName in settingsPackages) {
            val screenText = collectAllText(rootInActiveWindow).lowercase()
            if (protectedSettingsTerms.any { screenText.contains(it) }) {
                blockAndClose("Monk Mode active hai. Aap ise uninstall ya band nahi kar sakte.")
                return
            }
            return
        }

        val eventText = event.text?.joinToString(" ").orEmpty()
        val sourceText = event.source?.text?.toString().orEmpty()
        val contentDesc = event.contentDescription?.toString().orEmpty()
        val combined = if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            "$eventText $sourceText $contentDesc"
        } else {
            "$eventText $sourceText $contentDesc ${collectAllText(rootInActiveWindow)}"
        }
        val lower = combined.lowercase()
        val compact = lower.replace(" ", "")

        if (blockedPhrases.any { compact.contains(it) } ||
            blockedWholeWords.any { it.containsMatchIn(lower) }
        ) {
            blockAndClose("Phir se aapka dhyan bhatak raha hai. Main aapki raksha karungi.")
        }
    }

    private fun isGameApp(pkgName: String): Boolean {
        gameCache[pkgName]?.let { return it }
        val isGame = try {
            val info = packageManager.getApplicationInfo(pkgName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                info.category == ApplicationInfo.CATEGORY_GAME
            } else {
                (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }
        } catch (_: Exception) {
            false
        }
        gameCache[pkgName] = isGame
        return isGame
    }

    private fun collectAllText(node: AccessibilityNodeInfo?, depth: Int = 0): String {
        if (node == null || depth > 8) return ""
        val sb = StringBuilder()
        node.text?.let { sb.append(it).append(" ") }
        for (i in 0 until node.childCount) {
            sb.append(collectAllText(node.getChild(i), depth + 1))
        }
        return sb.toString()
    }

    private fun blockAndClose(message: String) {
        val now = System.currentTimeMillis()
        if (now - lastBlockTime < 800L) return
        lastBlockTime = now

        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 120L)
        voiceAlert.speakAlert(message)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        voiceAlert.shutdown()
        super.onDestroy()
    }
}
