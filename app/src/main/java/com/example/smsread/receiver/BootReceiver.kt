package com.example.smsread.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.smsread.data.SettingsStore
import com.example.smsread.service.SmsForegroundService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.d("SMSRead", "BootReceiver tetiklendi: $action")
            SmsForegroundService.start(context)
            SettingsStore.addLog(
                context = context,
                sender = "SİSTEM",
                status = "ℹ️ Servis Başlatıldı",
                detail = "Cihaz açılışı / güncelleme sonrası arka plan servisi aktif edildi."
            )
        }
    }
}
