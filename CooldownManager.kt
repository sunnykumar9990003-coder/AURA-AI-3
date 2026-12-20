package com.focusguard.app

import android.content.Context

object CooldownManager {
    private const val PREFS_NAME = "focus_guard_prefs"
    private const val KEY_LOCK_UNTIL = "monk_mode_lock_until"
    private const val MONK_DURATION_MS = 72L * 60L * 60L * 1000L // 72 hours

    fun activateMonkMode(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lockUntil = System.currentTimeMillis() + MONK_DURATION_MS
        prefs.edit().putLong(KEY_LOCK_UNTIL, lockUntil).apply()
    }

    fun isMonkModeActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lockUntil = prefs.getLong(KEY_LOCK_UNTIL, 0L)
        return System.currentTimeMillis() < lockUntil
    }

    fun getRemainingHoursMinutes(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val remaining = prefs.getLong(KEY_LOCK_UNTIL, 0L) - System.currentTimeMillis()
        if (remaining <= 0L) return "Inactive"
        val hours = remaining / (1000 * 60 * 60)
        val minutes = (remaining / (1000 * 60)) % 60
        return "${hours}h ${minutes}m remaining"
    }
}
