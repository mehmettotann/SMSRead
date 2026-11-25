package com.example.smsread.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmsLogEntry(
    val time: String,
    val sender: String,
    val status: String,
    val detail: String
)

object SettingsStore {
    const val PREF_NAME = "smsread_prefs"
    private const val KEY_BOT_TOKEN = "bot_token"
    private const val KEY_CHAT_ID = "chat_id"
    private const val KEY_ALLOWED_SENDERS = "allowed_senders"
    const val KEY_LOGS = "sms_logs"
    private const val MAX_LOGS = 50

    fun saveBotToken(context: Context, value: String) {
        prefs(context).edit().putString(KEY_BOT_TOKEN, value).apply()
    }

    fun getBotToken(context: Context): String {
        return prefs(context).getString(KEY_BOT_TOKEN, "") ?: ""
    }

    fun saveChatId(context: Context, value: String) {
        prefs(context).edit().putString(KEY_CHAT_ID, value).apply()
    }

    fun getChatId(context: Context): String {
        return prefs(context).getString(KEY_CHAT_ID, "") ?: ""
    }

    fun saveAllowedSenders(context: Context, value: String) {
        prefs(context).edit().putString(KEY_ALLOWED_SENDERS, value).apply()
    }

    fun getAllowedSenders(context: Context): String {
        return prefs(context).getString(KEY_ALLOWED_SENDERS, "") ?: ""
    }

    @Synchronized
    fun addLog(context: Context, sender: String, status: String, detail: String) {
        try {
            val timeFormat = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())
            val now = timeFormat.format(Date())

            val currentArray = JSONArray(prefs(context).getString(KEY_LOGS, "[]") ?: "[]")
            val newArray = JSONArray()

            val newObj = JSONObject().apply {
                put("time", now)
                put("sender", sender)
                put("status", status)
                put("detail", detail.take(160))
            }
            newArray.put(newObj)

            val limit = minOf(currentArray.length(), MAX_LOGS - 1)
            for (i in 0 until limit) {
                newArray.put(currentArray.getJSONObject(i))
            }

            prefs(context).edit().putString(KEY_LOGS, newArray.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun getLogs(context: Context): List<SmsLogEntry> {
        return try {
            val raw = prefs(context).getString(KEY_LOGS, "[]") ?: "[]"
            val arr = JSONArray(raw)
            val list = ArrayList<SmsLogEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    SmsLogEntry(
                        time = obj.optString("time", ""),
                        sender = obj.optString("sender", ""),
                        status = obj.optString("status", ""),
                        detail = obj.optString("detail", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearLogs(context: Context) {
        prefs(context).edit().putString(KEY_LOGS, "[]").apply()
    }

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
}