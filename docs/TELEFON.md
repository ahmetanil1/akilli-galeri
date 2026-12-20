# Telefona kurulum (APK)

## APK nerede?
`android/app/build/outputs/apk/debug/app-debug.apk` (~323 MB; modeller içinde, internet gerekmez).
Üretmek için: `cd android && ./gradlew clean assembleDebug`

## Telefona atmanın iki yolu
**A) USB ile (önerilen, `adb`)**
1. Telefonda: Ayarlar > Telefon hakkında > Yapı numarasına 7 kez dokun > Geliştirici seçenekleri > **USB hata ayıklama** aç.
2. Kabloyla bağla, telefondaki "bu bilgisayara güven" iznini onayla.
3. `adb devices` ile telefonu gör; `adb install -r android/app/build/outputs/apk/debug/app-debug.apk`
**B) Dosya olarak:** APK'yı telefona gönder (kablo, Drive), dosyaya dokun, "bilinmeyen kaynaklardan yükleme"ye izin ver.
Hata verirse: `adb uninstall com.example.galeriarama` yapıp tekrar kur (imza uyuşmazlığı).

## İlk açılış
1. Galeri izni sorulur: **Tümüne izin ver** önerilir ("kısıtlı erişim" yalnızca seçilen fotoğrafları görür).
2. "Arama motoru hazırlanıyor": model dosyaları (~220 MB) bir kez uygulama alanına kopyalanır (birkaç saniye).
3. İlk kez fotoğraflar indekslenir (üstte ilerleme çubuğu). Uygulama AÇIKKEN sürer, kapatırsan kaldığı yerden devam eder. Süre fotoğraf sayısıyla artar; emülatörde 369 fotoğraf 114 sn sürdü. İndeksleme bitene kadar arama yapılamaz (indeks bitince belleğe alınır; kutuya yazılanlar sonuç vermez). Büyük galerilerde (binlerce fotoğraf) ilk indeksleme uzun sürebilir; gerçek telefon süresi ölçülmedi.
4. Sonra her açılışta yalnızca yeni fotoğraflar indekslenir.

## Sorun giderme
| Belirti | Çözüm |
|---|---|
| Galeri boş | İzin verildi mi? Ayarlar > Uygulamalar > Akıllı Galeri > İzinler. Uygulamada "Ayarları aç" düğmesi var. |
| "Yeterli depolama yok" | Modeller için ~220 MB (APK) + ~220 MB (kopya) boş yer gerekir. |
| Çok yavaş indeksleme | Telefonu şarja tak, ekranı açık tut; pil tasarrufu modunu kapat. |
| Telefonu değiştirdin | İndeks yedeklenmez (bilerek: fotoğraf numaraları cihaza özeldir); yeni telefonda yeniden indekslenir. |
| Türkçe harf çıkmıyor | Telefonun klavyesini Türkçe yap (Gboard > Diller). Uygulama karaktersiz yazımı da düzeltir. |
