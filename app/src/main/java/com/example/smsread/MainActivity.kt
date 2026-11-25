package com.example.smsread

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.smsread.data.SettingsStore
import com.example.smsread.data.SmsLogEntry
import com.example.smsread.network.TelegramApi
import com.example.smsread.service.SmsForegroundService
import com.example.smsread.ui.theme.SMSReadTheme
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            SmsForegroundService.start(this)
            requestBatteryOptimizationExemptionIfNeeded()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        requestPermissionsAndStartService()

        setContent {
            SMSReadTheme {
                SmsReadApp(
                    initialBotToken = SettingsStore.getBotToken(this),
                    initialChatId = SettingsStore.getChatId(this),
                    initialAllowedSenders = SettingsStore.getAllowedSenders(this),
                    onSave = { botToken, chatId, allowedSenders ->
                        SettingsStore.saveBotToken(this, botToken.trim())
                        SettingsStore.saveChatId(this, chatId.trim())
                        SettingsStore.saveAllowedSenders(this, allowedSenders.trim())
                        SmsForegroundService.start(this)
                    },
                    onTestSend = { botToken, chatId, onResult ->
                        thread {
                            val ok = TelegramApi.sendMessage(
                                botToken = botToken.trim(),
                                chatId = chatId.trim(),
                                text = "Test mesajı: SMSRead çalışıyor."
                            )
                            SettingsStore.addLog(
                                context = this,
                                sender = "TEST",
                                status = if (ok) "✅ Telegram'a iletildi" else "❌ Gönderim hatası",
                                detail = "Test mesajı: SMSRead çalışıyor."
                            )
                            runOnUiThread {
                                onResult(ok)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun requestPermissionsAndStartService() {
        val needed = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECEIVE_SMS)
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.READ_SMS)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            SmsForegroundService.start(this)
            requestBatteryOptimizationExemptionIfNeeded()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryOptimizationExemptionIfNeeded() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        } catch (_: Exception) {
        }
    }
}

@Composable
fun SmsReadApp(
    initialBotToken: String,
    initialChatId: String,
    initialAllowedSenders: String,
    onSave: (String, String, String) -> Unit,
    onTestSend: (String, String, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var botToken by remember { mutableStateOf(initialBotToken) }
    var chatId by remember { mutableStateOf(initialChatId) }
    var allowedSenders by remember { mutableStateOf(initialAllowedSenders) }
    var status by remember { mutableStateOf("") }
    var logs by remember { mutableStateOf(SettingsStore.getLogs(context)) }

    DisposableEffect(context) {
        val prefs = SettingsStore.prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsStore.KEY_LOGS) {
                logs = SettingsStore.getLogs(context)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        logs = SettingsStore.getLogs(context)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "SMSRead Ayarları",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "🟢 Arka plan servisi aktif (Kapanmaya karşı korumalı)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                OutlinedTextField(
                    value = botToken,
                    onValueChange = { botToken = it },
                    label = { Text("Telegram Bot Token") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = chatId,
                    onValueChange = { chatId = it },
                    label = { Text("Telegram Chat ID") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = allowedSenders,
                    onValueChange = { allowedSenders = it },
                    label = { Text("İzinli Gönderenler (virgülle ayır)") },
                    placeholder = { Text("GARANTI, 4440444, 0532...") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSave(botToken, chatId, allowedSenders)
                            status = "Ayarlar kaydedildi ✅"
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Kaydet")
                    }

                    OutlinedButton(
                        onClick = {
                            onSave(botToken, chatId, allowedSenders)
                            status = "Test mesajı gönderiliyor..."
                            onTestSend(botToken, chatId) { ok ->
                                status = if (ok) {
                                    "Test mesajı başarıyla gönderildi ✅"
                                } else {
                                    "Test mesajı gönderilemedi ❌"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test Gönder")
                    }
                }

                if (status.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Son İşlemler / Log (${logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (logs.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                SettingsStore.clearLogs(context)
                                logs = emptyList()
                            }
                        ) {
                            Text("Temizle")
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "Henüz kayıtlı SMS veya işlem yok. Gelen SMS'ler ve gönderim durumları burada anlık görünecek.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(logs) { log ->
                    LogItemCard(
                        log = log,
                        onAddSender = if (
                            log.status.contains("Filtreye uymadı") &&
                            log.sender.isNotBlank() &&
                            log.sender != "SİSTEM" &&
                            log.sender != "TEST"
                        ) {
                            {
                                val currentList = allowedSenders.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .toMutableList()
                                if (currentList.none { it.equals(log.sender, ignoreCase = true) }) {
                                    currentList.add(log.sender)
                                    allowedSenders = currentList.joinToString(", ")
                                    onSave(botToken, chatId, allowedSenders)
                                    status = "'${log.sender}' izinli gönderenlere eklendi ✅"
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
fun LogItemCard(
    log: SmsLogEntry,
    onAddSender: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.sender,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = log.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.status,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                if (onAddSender != null) {
                    TextButton(onClick = onAddSender) {
                        Text("+ İzinli Ekle")
                    }
                }
            }

            if (log.detail.isNotBlank()) {
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}