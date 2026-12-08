# SMSRead — Android SMS to Telegram Forwarder

**SMSRead**, belirlediğiniz kişi veya firmalardan (bankalar, kargo şirketleri, kurumsal başlıklar veya telefon numaraları) gelen SMS mesajlarını otomatik olarak bir **Telegram grubuna veya sohbetine** yönlendiren Android uygulamasıdır.

---

## Özellikler

- **Akıllı Gönderen Filtreleme:**
  - **Telefon Numarası Normalizasyonu:** Operatörden `+90532...` formatında gelen numaraları `0532...`, `532...`, `+90532...` veya boşluklu yazımlarla otomatik eşleştirir.
  - **Türkçe Karakter & Büyük/Küçük Harf Duyarsız Firma Eşleştirme:** `GARANTİ` / `garanti`, `İŞBANK` / `isbank`, `ZİRAAT` / `ziraat` gibi kurumsal SMS başlıklarını Türkçe karakter farklarından etkilenmeden yakalar.
- **Kesintisiz Arka Plan Çalışması (`Foreground Service` & `BootReceiver`):**
  - Xiaomi, Samsung, Huawei gibi agresif pil optimizasyonu yapan cihazlarda uygulamanın uyutulmasını önlemek için bildirim çubuğunda çalışan koruyucu ön plan servisi (`SmsForegroundService`).
  - Telefon yeniden başlatıldığında (`BOOT_COMPLETED`) veya uygulama güncellendiğinde otomatik devreye girme (`BootReceiver`).
  - Pil optimizasyonu muafiyeti (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) desteği.
- **Canlı İşlem Geçmişi (Log Ekranı):**
  - Gelen son 50 SMS işlemini (`✅ Telegram'a iletildi`, `⏭️ Filtreye uymadı`, `❌ Gönderim hatası`) uygulama içinden anlık olarak takip edebilme.
  - Filtreye takılan bir SMS gönderenini log kartı üzerindeki **`+ İzinli Ekle`** butonuyla tek dokunuşla izinli listesine ekleyebilme.
- **Test Gönderimi:**
  - Bot Token ve Chat ID ayarlarını uygulama içinden tek tuşla test edebilme.

---

## Kurulum ve Kullanım

### 1. Telegram Bot Token ve Chat ID Alma
1. Telegram'da [@BotFather](https://t.me/BotFather) ile konuşarak `/newbot` komutuyla yeni bir bot oluşturun ve verilen **Bot Token** değerini kopyalayın.
2. Mesajların gitmesini istediğiniz Telegram grubuna botunuzu ekleyin.
3. Grubun veya sohbetin **Chat ID** değerini öğrenin (ör. gruba bir mesaj atıp `https://api.telegram.org/bot<BOT_TOKEN>/getUpdates` adresinden `-100...` veya `-...` ile başlayan grup ID'sini alabilirsiniz).

### 2. Uygulamayı Derleme ve Yükleme
Projeyi Android Studio ile açıp çalıştırabilir veya terminal üzerinden derleyip bağlı cihaza yükleyebilirsiniz:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 3. Uygulama İçi Ayarlar
1. Uygulamayı ilk açtığınızda istenen **SMS Okuma/Alma**, **Bildirim** ve **Pil Optimizasyonunu Yoksayma** izinlerini onaylayın.
2. **Telegram Bot Token** ve **Telegram Chat ID** alanlarını doldurun.
3. **İzinli Gönderenler** alanına yönlendirilmesini istediğiniz firma başlıklarını veya telefon numaralarını virgülle ayırarak yazın (Örn: `GARANTI, ZIRAAT, 4440444, 05321234567`).
4. **Kaydet** butonuna basın ve **Test Gönder** butonu ile bağlantıyı doğrulayın.

---

## Proje Yapısı

```text
app/src/main/java/com/example/smsread/
├── MainActivity.kt                  # Jetpack Compose arayüzü, ayarlar ve canlı log ekranı
├── data/
│   └── SettingsStore.kt             # SharedPreferences tabanlı ayar ve işlem geçmişi (log) yönetimi
├── network/
│   └── TelegramApi.kt               # OkHttp ile Telegram Bot API (sendMessage) istemcisi
├── receiver/
│   ├── SmsReceiver.kt               # Gelen SMS'leri yakalayan, filtreleyen ve ileten BroadcastReceiver
│   └── BootReceiver.kt              # Cihaz açılışında arka plan servisini başlatan BroadcastReceiver
└── service/
    └── SmsForegroundService.kt      # Uygulamanın arka planda kapatılmasını önleyen Foreground Service
```

---

## Gereksinimler

- **Minimum SDK:** Android 8.0 (API 26)
- **Hedef SDK:** Android 14 (API 34)
- **Dil & UI:** Kotlin, Jetpack Compose (Material 3)

---

## Lisans

Bu proje tamamen açık kaynaklıdır ve [MIT Lisansı](LICENSE) altında sunulmaktadır; dilediğiniz gibi kullanabilir, değiştirebilir ve paylaşabilirsiniz.
