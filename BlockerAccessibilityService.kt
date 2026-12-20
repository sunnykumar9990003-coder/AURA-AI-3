package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BlockerAccessibilityService : AccessibilityService() {

    private lateinit var voiceAlert: VoiceAlertManager

    // Blocked apps (Netflix + add any other distracting apps here)
    private val blockedAppPackages = setOf(
        "com.netflix.mediaclient"
    )

    // Browsers & search apps to monitor for adult keywords/URLs
    private val monitoredSearchAndBrowserPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.google.android.googlequicksearchbox",
        "com.sec.android.app.sbrowser",
        "com.duckduckgo.mobile.android"
    )

    // Add your own blocked keywords/domains list here
    private val blockedKeywords = listOf(
        "porn", "xxx", "xnxx", "xvideos", "xhamster", "pornhub",
        "sex video", "brazzers", "redtube", "onlyfans", "hentai"
    )

    // Settings packages guarded during Monk Mode to prevent uninstall / bypass
    private val settingsPackages = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller"
    )

    private val protectedSettingsTerms = listOf(
        "focusguard", "accessibility", "device admin", "uninstall", "force stop"
    )

    override fun onCreate() {
        super.onCreate()
        voiceAlert = VoiceAlertManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkgName = event?.packageName?.toString() ?: return

        // 1. Block Netflix immediately
        if (pkgName in blockedAppPackages) {
            goHomeWithAlert("Netflix block hai. Apne focus par dhyan dijiye.")
            return
        }

        // 2. Anti-uninstall / Settings guard when Monk Mode is active
        if (CooldownManager.isMonkModeActive(this) && pkgName in settingsPackages) {
            val screenText = collectAllText(rootInActiveWindow).lowercase()
            if (protectedSettingsTerms.any { screenText.contains(it) }) {
                goHomeWithAlert("Monk Mode active hai. Aap ise uninstall ya band nahi kar sakte.")
                return
            }
        }

        // 3. Block adult search queries & URLs across browsers and Google app
        if (pkgName in monitoredSearchAndBrowserPackages) {
            val eventText = event.text?.joinToString(" ")?.lowercase().orEmpty()
            val windowText = if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            ) {
                eventText + " " + collectUrlBarText(rootInActiveWindow).lowercase()
            } else {
                eventText
            }

            if (blockedKeywords.any { keyword -> windowText.contains(keyword) }) {
                goHomeWithAlert("Phir se aapka dhyan bhatak raha hai. Main aapki raksha karungi.")
            }
        }
    }

    private fun collectUrlBarText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""
        val sb = StringBuilder()
        val id = node.viewIdResourceName?.lowercase().orEmpty()
        if (id.contains("url_bar") || id.contains("search_box") || id.contains("address")) {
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
