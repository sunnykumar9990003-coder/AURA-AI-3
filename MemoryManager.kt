package com.focusguard.app

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MemoryManager {
    private const val PREFS = "aura_memory_prefs"
    private const val KEY_MEMORIES = "memories_json"
    private const val KEY_CHARACTER = "selected_character"

    fun addMemory(context: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        val entry = "[$stamp] $clean"

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_MEMORIES, "[]") ?: "[]")
        arr.put(entry)
        val trimmed = JSONArray()
        val start = (arr.length() - 50).coerceAtLeast(0)
        for (i in start until arr.length()) {
            trimmed.put(arr.getString(i))
        }
        prefs.edit().putString(KEY_MEMORIES, trimmed.toString()).apply()
    }

    fun getMemories(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_MEMORIES, "[]") ?: "[]")
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.getString(i))
        }
        return list
    }

    fun clearMemories(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_MEMORIES).apply()
    }

    fun saveCharacter(context: Context, charId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_CHARACTER, charId).apply()
    }

    fun getCharacter(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CHARACTER, "cyan") ?: "cyan"
    }
}
