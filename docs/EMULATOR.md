# Emülatör rehberi (Android Studio + adb)

Emülatör = bilgisayarın içinde çalışan sanal telefon. Docker'a benzetebilirsin: AVD (Android Virtual Device) "image", çalışan emülatör "container".

Bu makinede mevcut sanal telefon: `Medium_Phone_API_37.0`

## 1. Başlatma / durdurma
- Android Studio -> sağ üst **Device Manager** (telefon simgesi) -> `Medium_Phone_API_37.0` yanındaki **▶**.
- Terminalden: `emulator -avd Medium_Phone_API_37.0`
- Kapatma: emülatör penceresinde sağdaki araç çubuğunda **⏻ (Power)** ya da pencereyi kapat. Kapatırken "Save snapshot" sorarsa **Yes** (açılış hızlanır).

## 2. adb = telefonun SSH'ı gibi
PATH'e ekle (bir kez, ~/.zshrc):
    export PATH="$PATH:$HOME/Library/Android/sdk/platform-tools:$HOME/Library/Android/sdk/emulator"
Sonra yeni terminal aç.

| Komut | Ne yapar |
|---|---|
| `adb devices` | Bağlı telefon/emülatör listesi. `emulator-5554  device` görmelisin. `offline` ise bekle ya da `adb kill-server && adb start-server` |
| `adb push dosya /sdcard/Pictures/` | Bilgisayardan telefona dosya kopyalar |
| `adb shell ls /sdcard/Pictures` | Telefonun içinde komut çalıştırır |
| `adb logcat -s ADI` | Uygulama loglarını canlı izler (`console.log` karşılığı) |
| `adb install -r app.apk` | APK yükler |

## 3. Logcat (Android Studio'da)
Alttaki **Logcat** sekmesi. Üstteki kutuya `package:mine` yaz -> sadece kendi uygulamanın logları.

## 4. Sık sorunlar
- **Emülatör açılmıyor / siyah ekran:** Device Manager -> ⋮ -> **Cold Boot Now**.
- **Her şey bozuldu, sıfırla:** Device Manager -> ⋮ -> **Wipe Data** (telefona fabrika ayarı; fotoğraflar da silinir).
- **adb devices boş:** emülatör tam açılmamıştır (ana ekranı bekle).
- **Galeride foto görünmüyor:** `adb push` sonrası Fotoğraflar uygulamasını aç; görünmezse emülatörü yeniden başlat ya da `adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/dosya.jpg`.

## Türkçe harf yazmak
Uygulamada ekran üstü harf düğmeleri YOK (telefonun kendi Türkçe klavyesi kullanılır). Emülatöre bilgisayar klavyesinden yazarken ç ğ ı ö ş ü çıkmıyorsa: emülatörde Ayarlar > Sistem > Diller ve giriş > Fiziksel klavye > klavye düzeni > **Turkish**. Çıkmasa bile Türkçe karaktersiz yazım ("kirmizi otobus", "dur levhasi") otomatik düzeltilir (`TurkishFold`).
## iCloud ve `... 2.class` hatası
Proje `Desktop` altında olduğu için iCloud `build/` içinde ` 2` ekli kopya dosyalar üretebilir. Derleme "Type ... is defined multiple times" diye patlarsa: `cd android && ./gradlew clean`. Kalıcı çözüm: projeyi iCloud'un senkronlamadığı bir klasöre (ör. `~/dev`) taşımak.
## Emülatör adı
Emülatörün adı `Pixel_8` (`emulator -list-avds`). Kapalıysa: `emulator -avd Pixel_8 -no-snapshot-save`.
