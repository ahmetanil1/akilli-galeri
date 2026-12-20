# Akıllı Galeri: Türkçe istemle galeride fotoğraf arama

Telefondaki fotoğrafları internete bağlanmadan, serbest Türkçe ifadelerle (“kırmızı otobüs”, “dur levhası”, “muz”) arayan bir Android uygulaması. KTÜ Bilgisayar Mühendisliği Mobil Programlama dersi dönem projesidir.

## Nasıl çalışır?
- **İndeksleme (bir kez):** Her fotoğraf, CLIP görüntü modeliyle (ONNX Runtime, cihaz içi) 512 boyutlu vektörlere çevrilip SQLite'ta saklanır. Köşedeki küçük nesneleri de bulmak için fotoğraf başına bütün görüntü + 224×224 parçalar vektörlenir.
- **Arama (her tuşta):** Yazılan Türkçe metin, çok dilli CLIP metin modeliyle aynı vektör uzayına çevrilir ve fotoğraf vektörleriyle iç çarpılır. Aramada hiçbir fotoğraf analiz edilmez, bulut ya da ağ kullanılmaz.
- **Ek özellikler:** sorgu şablonu ve eş anlamlı sözlük, Türkçe karaktersiz yazımın düzeltilmesi, z-skoruyla göreli eşik, otomatik fotoğraf etiketleri ve yazdıkça etiket araması, büyütme ekranı, sayfalama.

Ayrıntılar ve ölçümler: [`docs/`](docs/README.md).

## Gereksinimler
- Android Studio (ya da JDK 11+ ve Android SDK), minSdk 29, bir emülatör ya da telefon
- Model ve veri indirmek için: `bash`, `curl`, `jq`, `unzip`

## Kurulum
Modeller (~220 MB) ve test fotoğrafları büyük olduğu için repoda **yok**; betiklerle indirilir (tekrar çalıştırılabilir, var olanı atlar):

```bash
cd ml
./fetch_models.sh    # ml/models/: CLIP görüntü + çok dilli metin modeli (Hugging Face)
./fetch_photos.sh    # ml/photos/: COCO val2017'den 60 fotoğraf + etiketler (252 MB açıklama dosyası indirir)
./fetch_extra.sh     # +309 fotoğraf ve açıklamaları (toplam 369)
./fetch_objects.sh   # nesne kutuları (küçük nesne ölçümü için, isteğe bağlı)
```
Test fotoğraflarını emülatöre gönderme: [`docs/EMULATOR.md`](docs/EMULATOR.md). Kendi telefonunda test edeceksen fotoğraf indirmene gerek yok, yalnızca modeller yeterli.

## Derleme ve çalıştırma
```bash
cd android
./gradlew installDebug          # bağlı emülatör/telefona kurar (APK ~320 MB)
./gradlew testDebugUnitTest     # birim testler (bilgisayarda, hızlı)
```
Telefona kurulum ve sorun giderme: [`docs/TELEFON.md`](docs/TELEFON.md). Cihaz (ölçüm) testleri: [`docs/UYGULAMA.md`](docs/UYGULAMA.md).

## Klasörler
| Klasör | İçerik |
|---|---|
| `android/` | Kotlin + Jetpack Compose uygulaması (`ui/`, `ml/`, `data/`) ve testler |
| `ml/` | Model ve veri indirme betikleri (modeller ve fotoğraflar repoda yok) |
| `docs/` | Emülatör, model, ölçüm ve uygulama dokümanları |

## Bilinen sınırlar
Küçük nesneler (çatal, bardak) zayıf bulunur; modelin zayıf bildiği bazı Türkçe sözcükler için elle eş anlamlı sözlük gerekir; ölçümler emülatörde, küçük bir veri setiyle ve tek koşuyla alınmıştır. Ayrıntı: [`docs/OLCUM.md`](docs/OLCUM.md).

## Lisans ve kaynaklar
Kaynak kod için lisans belirtilmedi. Kullanılan model ve veriler kendi lisanslarına tabidir; kullanmadan önce kaynaklarından kontrol edin: CLIP ViT-B/32 (Xenova ONNX dönüşümü), `sentence-transformers/clip-ViT-B-32-multilingual-v1`, ONNX Runtime, MS COCO val2017.
