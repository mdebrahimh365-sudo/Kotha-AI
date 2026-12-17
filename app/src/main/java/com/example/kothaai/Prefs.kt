package com.example.kothaai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ChatEntry(
    val sender: String,
    val text: String,
    val emotion: String,
    val timestamp: Long
)

object Prefs {
    private const val PREF_NAME = "kotha_ai_local_prefs"
    private const val KEY_CHAT_HISTORY = "chat_history"
    private const val KEY_BUBBLE_X = "bubble_x"
    private const val KEY_BUBBLE_Y = "bubble_y"
    private const val KEY_TTS_ENABLED = "tts_enabled"

    fun isTtsEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TTS_ENABLED, true)
    }

    fun setTtsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TTS_ENABLED, enabled)
            .apply()
    }

    fun saveBubblePosition(context: Context, x: Int, y: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BUBBLE_X, x)
            .putInt(KEY_BUBBLE_Y, y)
            .apply()
    }

    fun getBubblePosition(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getInt(KEY_BUBBLE_X, 40), prefs.getInt(KEY_BUBBLE_Y, 320))
    }

    fun saveChatEntry(context: Context, entry: ChatEntry) {
        val list = getChatHistory(context).toMutableList()
        list.add(entry)
        val trimmed = list.takeLast(120)
        val arr = JSONArray()
        trimmed.forEach { item ->
            val obj = JSONObject().apply {
                put("sender", item.sender)
                put("text", item.text)
                put("emotion", item.emotion)
                put("timestamp", item.timestamp)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHAT_HISTORY, arr.toString())
            .apply()
    }

    fun getChatHistory(context: Context): List<ChatEntry> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CHAT_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<ChatEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    ChatEntry(
                        sender = obj.optString("sender", "ai"),
                        text = obj.optString("text", ""),
                        emotion = obj.optString("emotion", "NORMAL"),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearChatHistory(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CHAT_HISTORY)
            .apply()
    }
}
