package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BlockerAccessibilityService : AccessibilityService() {

    private lateinit var voiceAlert: VoiceAlertManager

    private val blockedAppPackages = setOf(
        "com.netflix.mediaclient"
    )

    private val knownSearchAndBrowserPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.google.android.googlequicksearchbox",
        "com.sec.android.app.sbrowser",
        "com.duckduckgo.mobile.android",
        "com.heytap.browser",
        "com.coloros.browser",
        "com.vivo.browser",
        "com.mi.globalbrowser",
        "com.UCMobile.intl"
    )

    private val blockedWholeWords = listOf(
        "sex", "porn", "puna", "xxx", "xnx", "xnxx",
        "xvideos", "xhamster", "pornhub", "brazzers",
        "redtube", "onlyfans", "hentai", "nude", "nudes",
        "sexy", "xxxvideo", "chudai", "bf"
    ).map { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE) }

    private val blockedPhrases = listOf(
        "18+", "18+ video", "18 plus",
        "sex video", "porn video", "puna video",
        "adult video", "hot video", "blue film",
        "xnxx.com", "xvideos.com", "pornhub.com", "xhamster.com"
    )

    private val settingsPackages = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller"
    )

    private val protectedSettingsTerms = listOf(
        "focusguard", "aura ai shield", "accessibility",
        "device admin", "uninstall", "force stop", "private dns"
    )

    private val ignoredPackages = setOf(
        "com.focusguard.app"
    )

    override fun onCreate() {
        super.onCreate()
        voiceAlert = VoiceAlertManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkgName = event?.packageName?.toString() ?: return
        if (pkgName in ignoredPackages) return

        // 1. Block Netflix immediately
        if (pkgName in blockedAppPackages) {
            goHomeWithAlert("Netflix block hai. Apne focus par dhyan dijiye.")
            return
        }

        // 2. Anti-uninstall + Private DNS guard during Monk Mode
        if (CooldownManager.isMonkModeActive(this) && pkgName in settingsPackages) {
            val screenText = collectAllText(rootInActiveWindow).lowercase()
            if (protectedSettingsTerms.any { screenText.contains(it) }) {
                goHomeWithAlert("Monk Mode active hai. Aap ise uninstall ya band nahi kar sakte.")
                return
            }
        }

        // 3. Universal browser & search-bar 18+ detection
        val pkgLower = pkgName.lowercase()
        val isKnownBrowser = pkgName in knownSearchAndBrowserPackages ||
            pkgLower.contains("browser") ||
            pkgLower.contains("chrome") ||
            pkgLower.contains("firefox") ||
            pkgLower.contains("opera") ||
            pkgLower.contains("search")

        val eventText = event.text?.joinToString(" ").orEmpty()
        val sourceId = event.source?.viewIdResourceName?.lowercase().orEmpty()
        val isSearchField = sourceId.contains("url_bar") ||
            sourceId.contains("omnibox") ||
            sourceId.contains("search_box") ||
            sourceId.contains("search_src_text") ||
            sourceId.contains("address") ||
            sourceId.contains("search_bar")

        if (!isKnownBrowser && !isSearchField) return

        val sourceText = event.source?.text?.toString().orEmpty()
        val combined = if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            "$eventText $sourceText"
        } else {
            "$eventText $sourceText ${collectUrlBarText(rootInActiveWindow)}"
        }
        val lower = combined.lowercase()

        val matchedPhrase = blockedPhrases.any { lower.contains(it) }
        val matchedWord = blockedWholeWords.any { it.containsMatchIn(lower) }
        if (matchedPhrase || matchedWord) {
            goHomeWithAlert("Phir se aapka dhyan bhatak raha hai. Main aapki raksha karungi.")
        }
    }

    private fun collectUrlBarText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""
        val sb = StringBuilder()
        val id = node.viewIdResourceName?.lowercase().orEmpty()
        if (id.contains("url_bar") || id.contains("search_box") ||
            id.contains("address") || id.contains("omnibox") ||
            id.contains("search_src_text") || id.contains("search_bar")
        ) {
            node.text?.let { sb.append(it).append(" ") }
        }
        for (i in 0 until node.childCount) {
            sb.append(collectUrlBarText(node.getChild(i)))
        }
        return sb.toString()
    }

    private fun collectAllText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""
        val sb = StringBuilder()
        node.text?.let { sb.append(it).append(" ") }
        node.contentDescription?.let { sb.append(it).append(" ") }
        for (i in 0 until node.childCount) {
            sb.append(collectAllText(node.getChild(i)))
        }
        return sb.toString()
    }

    private fun goHomeWithAlert(message: String) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        voiceAlert.speakAlert(message)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        voiceAlert.shutdown()
        super.onDestroy()
    }
}
