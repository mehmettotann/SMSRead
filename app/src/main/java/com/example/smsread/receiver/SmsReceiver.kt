package com.example.smsread.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.smsread.data.SettingsStore
import com.example.smsread.network.TelegramApi
import com.example.smsread.service.SmsForegroundService
import java.util.Locale
import kotlin.concurrent.thread

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        try {
            if (intent == null) return
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

            SmsForegroundService.start(context)

            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) return

            val firstMsg = messages.first()
            val sender = firstMsg.originatingAddress
                ?.takeIf { it.isNotBlank() }
                ?: firstMsg.displayOriginatingAddress
                ?: "Bilinmeyen"
            val body = messages.joinToString(separator = "") { it.displayMessageBody ?: it.messageBody ?: "" }

            Log.d("SMSRead", "SMS geldi. Sender=$sender Body=$body")

            val allowedRaw = SettingsStore.getAllowedSenders(context)
            val allowedList = allowedRaw.split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val matched = allowedList.any { allowed ->
                isSenderMatched(sender, allowed)
            }

            Log.d("SMSRead", "Allowed list=$allowedList matched=$matched")

            if (!matched) {
                SettingsStore.addLog(
                    context = context,
                    sender = sender,
                    status = "⏭️ Filtreye uymadı",
                    detail = body
                )
                return
            }

            val botToken = SettingsStore.getBotToken(context)
            val chatId = SettingsStore.getChatId(context)

            if (botToken.isBlank() || chatId.isBlank()) {
                Log.e("SMSRead", "Bot token veya chat id boş")
                SettingsStore.addLog(
                    context = context,
                    sender = sender,
                    status = "⚠️ Token/Chat ID eksik",
                    detail = body
                )
                return
            }

            val messageText = buildString {
                append("Yeni SMS alındı\n")
                append("Gönderen: ").append(sender).append("\n")
                append("Mesaj: ").append(body)
            }

            val pendingResult = goAsync()
            thread {
                try {
                    val result = TelegramApi.sendMessage(
                        botToken = botToken,
                        chatId = chatId,
                        text = messageText
                    )
                    Log.d("SMSRead", "Telegram gönderim sonucu=$result")
                    SettingsStore.addLog(
                        context = context,
                        sender = sender,
                        status = if (result) "✅ Telegram'a iletildi" else "❌ Gönderim hatası",
                        detail = body
                    )
                } catch (e: Exception) {
                    Log.e("SMSRead", "Telegram gönderim hatası", e)
                    SettingsStore.addLog(
                        context = context,
                        sender = sender,
                        status = "❌ Hata: ${e.localizedMessage ?: "Bilinmeyen"}",
                        detail = body
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        } catch (e: Exception) {
            Log.e("SMSRead", "SmsReceiver genel hata", e)
        }
    }

    private fun isSenderMatched(sender: String, allowed: String): Boolean {
        if (sender.isBlank() || allowed.isBlank()) return false

        // 1. Metin / Firma adı karşılaştırması (Türkçe karakter ve büyük/küçük harf duyarsız)
        val normSenderText = normalizeText(sender)
        val normAllowedText = normalizeText(allowed)
        if (normSenderText.isNotEmpty() && normAllowedText.isNotEmpty()) {
            if (normSenderText.contains(normAllowedText) || normAllowedText.contains(normSenderText)) {
                return true
            }
        }

        // 2. Telefon numarası karşılaştırması (+90532... ile 0532... veya boşluklu numaralar için)
        val senderDigits = sender.filter { it.isDigit() }
        val allowedDigits = allowed.filter { it.isDigit() }

        // Eğer izinli filtrede en az 3 rakam varsa ve harf içermiyorsa numara olarak da karşılaştır
        val allowedHasLetters = allowed.any { it.isLetter() }
        if (!allowedHasLetters && senderDigits.isNotEmpty() && allowedDigits.length >= 3) {
            val senderVariants = buildPhoneVariants(senderDigits)
            val allowedVariants = buildPhoneVariants(allowedDigits)

            for (sVar in senderVariants) {
                for (aVar in allowedVariants) {
                    if (sVar.contains(aVar) || aVar.contains(sVar)) {
                        return true
                    }
                }
            }
        }

        return false
    }

    private fun normalizeText(input: String): String {
        val trLocale = Locale("tr", "TR")
        val lower = input.lowercase(trLocale)
        return buildString(lower.length) {
            for (ch in lower) {
                when (ch) {
                    'ı' -> append('i')
                    'ğ' -> append('g')
                    'ü' -> append('u')
                    'ş' -> append('s')
                    'ö' -> append('o')
                    'ç' -> append('c')
                    ' ', '-', '_', '.', '(', ')', '+' -> {} // Sembol ve boşlukları yoksay
                    else -> append(ch)
                }
            }
        }
    }

    private fun buildPhoneVariants(digits: String): Set<String> {
        val variants = mutableSetOf(digits)
        // +905321234567 -> 905321234567 -> 05321234567 ve 5321234567
        if (digits.startsWith("90") && digits.length >= 11) {
            val withoutCountry = digits.removePrefix("90")
            variants.add(withoutCountry)
            variants.add("0$withoutCountry")
        }
        // 05321234567 -> 5321234567 ve 905321234567
        if (digits.startsWith("0") && digits.length >= 4) {
            val withoutZero = digits.removePrefix("0")
            variants.add("90$withoutZero")
        }
        return variants
    }
}