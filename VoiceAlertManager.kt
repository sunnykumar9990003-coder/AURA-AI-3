package com.focusguard.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAlertManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false
    private var lastSpokenTime = 0L
    private val cooldownMs = 3500L

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hindiLocale = Locale("hi", "IN")
            val result = tts?.setLanguage(hindiLocale)
            isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    fun speakAlert(message: String) {
        val now = System.currentTimeMillis()
        if (!isReady || (now - lastSpokenTime) < cooldownMs) return
        lastSpokenTime = now
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "aura_alert")
    }

    fun speakNow(message: String) {
        if (!isReady) return
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "aura_reply")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
