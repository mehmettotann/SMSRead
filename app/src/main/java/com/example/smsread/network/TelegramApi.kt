package com.example.smsread.network

import android.util.Log
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object TelegramApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun sendMessage(botToken: String, chatId: String, text: String): Boolean {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isBlank() || cleanChatId.isBlank() || text.isBlank()) return false

        val url = "https://api.telegram.org/bot$cleanToken/sendMessage"

        val formBody = FormBody.Builder()
            .add("chat_id", cleanChatId)
            .add("text", text)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(formBody)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("SMSRead", "Telegram API hatası: HTTP ${response.code} - ${response.body?.string()}")
                }
                response.isSuccessful
            }
        } catch (e: IOException) {
            Log.e("SMSRead", "Telegram ağ hatası", e)
            false
        }
    }
}