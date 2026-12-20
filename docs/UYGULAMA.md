# Android uygulaması: dosya haritası

Kök: `android/app/src/main/java/com/example/galeriarama/`

| Dosya | Ne yapar | Web karşılığı |
|---|---|---|
| MainActivity.kt | Uygulamanın giriş noktası; GalleryScreen'i açar | index.html + main.jsx |
| ui/GalleryScreen.kt | İzin ister (Android 14+ "seçili fotoğraflar" dahil), galeriyi okur, uygulamaya her dönüşte tazeler, SearchScreen'i açar | bir React component'i |
| data/Photo.kt | Galerideki bir fotoğraf (id, uri, ad) | bir JSON nesnesi / TypeScript tipi |
| data/MediaStoreReader.kt | Android'in medya veritabanından fotoğraf listesi okur (SELECT) | veritabanı sorgu katmanı |
| data/IndexDb.kt | Arama indeksi: tablo `photo(id, name, vector BLOB)`; put / indexedIds / loadAll / count / clear | kendi SQLite DB'miz |
| data/VectorCodec.kt | FloatArray <-> ByteArray (BLOB'a yazmak için) | serialize / deserialize |

Testler: `test/.../VectorCodecTest.kt` (bilgisayarda, hızlı), `androidTest/.../IndexDbTest.kt` (emülatörde, gerçek SQLite).

## Kararlar
- **Room yerine SQLiteOpenHelper.** Room 3.0 yeni bir Gradle eklentisi (KSP) ve paket adı (androidx.room3) ister; proje Android Gradle Plugin 9 kullandığı için uyumluluk riski var. Tek tablo için düz SQL yeterli ve anlatması kolay.
- **Küçük resimler** Android'in `loadThumbnail` fonksiyonuyla yüklenir (Coil gibi ek kütüphane yok).
- **İzin:** Android 13+ `READ_MEDIA_IMAGES`, eskiler `READ_EXTERNAL_STORAGE` (AndroidManifest.xml).

## Çalıştırma
- Hızlı testler: `cd android && ./gradlew testDebugUnitTest`
- Emülatör testi (emülatör açık olmalı): `./gradlew connectedDebugAndroidTest`
- Derle: `./gradlew assembleDebug`

## Aşama F1-F2: fotoğraf -> vektör ve indeksleme
| Dosya (`ml/` paketi) | Ne yapar |
|---|---|
| ml/ImagePrep.kt | Fotoğrafı 224x224 kareye getirir: önce decoder ile ~2x boyuta, sonra filtreli küçültme, sonra ortadan kare kesme |
| ml/ImageEncoder.kt | `clip_vision.onnx` modelini ONNX Runtime ile çalıştırır; girdi `[1,3,224,224]`, çıktı 512 sayı (uzunluğu 1'e normalleştirilir) |
| ml/Vectors.kt | `normalize` (uzunluğu 1 yap), `dot` (iç çarpım = benzerlik) |
| ml/Indexer.kt | Tüm fotoğrafları arka planda vektörleyip `IndexDb`'ye yazar; indekslenmişleri atlar |

- Gradle: `onnxruntime-android 1.32.0`; `ml/models` klasörü `sourceSets...assets.directories` ile doğrudan uygulamanın asset'i olarak paketlenir (kopyalama yok). APK ~410 MB (debug).
- Ölçüm: tek fotoğraf encode süresi emülatörde **25-37 ms** (model yüklemesi hariç).
- Test: `androidTest/.../ImageEncoderTest.kt` (emülatörde) Kotlin çıktısını Python referansıyla (`androidTest/assets/golden_*.txt`) karşılaştırır.

### Python referansıyla fark (dürüst not)
Aynı fotoğrafın vektörü Python (Pillow bicubic) ile Kotlin arasında birebir aynı değil: benzerlik 0.946 ve 0.984 ölçüldü. Sebep **sadece küçültme algoritması** (Python'da aynı fotoğraf bilinear ile 0.978, box ile 0.954, nearest ile 0.944 verdi). Android'de bicubic hazır yok; elle yazmak kodu büyütür. Gerçek ölçüt arama doğruluğu (Hit@1, mAP); Aşama G'de ölçülecek.

## Aşama F3-F4: Türkçe cümle -> vektör, arama ve ekran
| Dosya | Ne yapar |
|---|---|
| ml/WordPieceTokenizer.kt | Cümleyi sözlük numaralarına çevirir: boşluk/noktalamaya böl -> her kelimeyi en uzun eşleşen parçalara böl (`##` = devam) -> başa [CLS]=101, sona [SEP]=102 ekle. Büyük/küçük harf korunur, en fazla 128 token. Saf Kotlin (Android'siz) |
| ml/TextEncoder.kt | tokenizer -> `clip_text.onnx` (N x 768) -> ortalama havuz (768) -> `dense.bin` ile 768->512 matris çarpımı -> uzunluğu 1 yap |
| ml/ModelFiles.kt | Model dosyasını asset'ten cache'e bir kez kopyalar, ONNX Runtime'a dosya yolu verir (130 MB'ı ByteArray yapmak OutOfMemory veriyordu) |
| ml/Search.kt | `rank`: sorgu vektörü ile her fotoğraf vektörünün iç çarpımı, büyükten küçüğe sırala, ilk 30 |
| ui/SearchScreen.kt | Ana ekran: arama kutusu, otomatik indeksleme + ilerleme, sonuç ızgarası + benzerlik puanı |
| ui/GalleryScreen.kt | İzin ister, galeriyi okur, SearchScreen'i açar |
| ui/Thumbnail.kt | Tek fotoğraf karesi (arka planda yüklenir) |

### Ölçümler (emülatör, Pixel 8 API 37, arm64)
- Fotoğraf -> vektör: **25-50 ms** / foto. 60 fotoğrafı indeksleme (model yükleme dahil): **~5,1 sn**.
- Cümle -> vektör: **1-9 ms**. Uygulamadaki ilk "kedi" aramasının tamamı (encode + 60 kayıt sıralama): **60 ms**.
- Kotlin vs Python cümle vektörü benzerliği: 0,9997 - 1,0000 (8 cümle, İ/ı/ç/ğ ve noktalama dahil). Token numaraları 8/8 birebir.

### Testler
- `./gradlew testDebugUnitTest` (bilgisayarda): VectorCodec, WordPieceTokenizer (golden_text.tsv ile Python'a karşı), Search.
- `./gradlew connectedDebugAndroidTest` (emülatör açık): IndexDb, ImageEncoder, TextEncoder. **Uyarı:** bu komut bittiğinde uygulamayı telefondan siler; ardından `adb install -r app/build/outputs/apk/debug/app-debug.apk` ya da Android Studio'dan Run ile geri yükle.
- Referans dosyaları: `androidTest/assets/golden_*.txt|tsv` (Docker'da Python ile bir kez üretildi; projeye Python script eklenmedi).

### Bilinen not
Derleme klasöründe macOS/iCloud'un yinelenen " 2" dosyaları bir kez dex hatası verdi; `./gradlew clean` çözdü.

## Aşama F5: sonuç filtreleme, öneriler, yeni arayüz
| Dosya | Ne yapar |
|---|---|
| ml/ResultFilter.kt | Hangi sonuçlar gösterilir? z-skoru + dağarcık farkı kuralı; çıktı: Found (güvenli) / Near (en yakınlar) / None (bulunamadı) |
| ml/Suggestions.kt | İfade dağarcığı (~380), `contrast` (var/yok kıyaslaması), `didYouMean`, `starters` |
| ml/QueryPrompt.kt | "pizza" -> "bir pizza fotoğrafı" (küçük harfe çevirir) |
| ui/SearchScreen.kt | Arama kutusu + duruma göre 4 görünüm (arama yok / sonuçlar / en yakınlar / bulunamadı), öneri düğmeleri, otomatik indeksleme, hazır değilken yapılan aramayı bekletme |

Ekran puan göstermez. Fotoğraf puanları (0.2-0.3) kullanıcıya anlamlı gelmediği için kaldırıldı.
Ek ml betikleri: `ml/fetch_extra.sh` (369 foto + açıklama). Ek testler: `ResultFilterTest` (8), `SentenceEvalTest`, `RetrievalEvalTest`.

### Canlı arama (F6)
Arama Enter'a bağlı değil: `SearchScreen.kt` içinde `LaunchedEffect(query, encoder, vocab)` kutudaki yazı her değiştiğinde çalışır, son tuştan 400 ms sonra arar (debounce; yeni harf gelince önceki arama iptal olur). Kutu boşalınca tüm galeri ve öneriler geri gelir. Öneri düğmeleri sadece `query`'yi değiştirir, arama aynı yoldan çalışır. Klavyedeki büyüteç tuşu yalnızca klavyeyi kapatır.
Bilinen sınır: Türkçe karaktersiz yazım ("kirmizi otobus") modelde farklı parçalanır ve zayıf sonuç verir; gerçek Türkçe harflerle ("kırmızı otobüs") ölçümler geçerlidir.

## Aşama F7: parçalı indeks, etiketler, sayfalama, büyütme (kod haritası)
| Dosya | Ne yapar |
|---|---|
| ml/ImagePrep.kt `decodeWithTiles` | Fotoğraf -> [bütün, parça1, parça2, ...] (224x224 bitmap listesi) |
| ml/Indexer.kt | Bütün + parçaları vektörler; bozuk fotoğrafı atlar; galeriden silinenleri indeksten atar |
| data/IndexDb.kt (sürüm 3) | `vector` sütunu n x 512 float; `IndexedPhoto.vector` = bütün, `.parts` = parçalar; `retainOnly` |
| ml/Search.kt | `score`/`rank`: bütün ve (cezalı) parçaların en iyisi; `Hit.best` = puanı veren vektör |
| ml/Suggestions.kt | ~464 ifade; `tagsFor` (fotoğraf etiketleri); dağarcık farkı yalnızca çekirdek 381 ifadeyle |
| ml/QueryPrompt.kt | Eş anlamlı sözlük + `TurkishFold` + "bir X fotoğrafı" şablonu |
| ml/TurkishFold.kt | Türkçe karaktersiz yazımı düzeltir |
| ml/TagMatch.kt | Sorgu parçaları aynı tek etiketin içinde geçiyorsa eşleşen fotoğrafları öne alır (SearchScreen'de bağlı) |
| ui/Paging.kt | 3 sütun x ROWS satır sayfalama (saf Kotlin; PagingTest) |
| ui/PhotoViewer.kt | Tam ekran büyük fotoğraf, ‹ › ve kaydırma, altta etiket düğmeleri (dokununca o ifade aranır) |
| ui/SearchScreen.kt | Canlı arama, ızgara + sayfa çubuğu, indeks bellekte |

Yeni testler: `PagingTest`, `TagMatchTest`, `QueryPromptTest` (eş anlamlı + karaktersiz yazım), `IndexDbTest` (parça + retainOnly), emülatörde `PartsEvalTest`, `QueryProbeTest`.
**Hızlı emülatör testi (uygulamayı silmeden):** `./gradlew installDebug installDebugAndroidTest`, sonra `adb shell am instrument -w -e class com.example.galeriarama.ml.QueryProbeTest com.example.galeriarama.test/androidx.test.runner.AndroidJUnitRunner`. `connectedDebugAndroidTest` bitince uygulamayı siler. `QueryProbeTest` uygulamanın kurulu indeksini okur (yeniden indekslemez), `assets/probe.tsv` içindeki sorguları dener.
**Kod incelemesi bulguları (düzeltildi):** (1) galeriden biri silinip biri eklenince yeni fotoğraf hiç indekslenmiyordu (karşılaştırma sayıyla yapılıyordu, kimlikle olmalıydı); (2) tek bozuk fotoğraf tüm indekslemeyi durduruyor, ilerleme çubuğu takılı kalıyordu; (3) her aramada indeks diskten yeniden okunuyordu; (4) `Vocab.contrast` boş listede bölme hatası verebilirdi; (5) `MainActivity`'de gereksiz/çakışan `enableEdgeToEdge` import'u. **Açık kalanlar:** galeri yalnızca açılışta okunuyor (yeni çekilen fotoğraf için uygulamayı yeniden açmak gerekir); Android 14+ "seçili fotoğraf erişimi" desteklenmiyor (lint uyarısı); bağımlılıklar eski sürümde (güvenlik sorunu değil).

## Arama davranışı: "yazdıkça ara" (güncel)
Her tuşta (120 ms bekleme) şu sırayla çalışır:
1. **Etiket eşleşmesi** (`TagMatch`): yazılan metin, bir etiketin İÇİNDE art arda geçiyorsa eşleşir ("m", "mu", "muz", "muz k" -> "muz kabuğu"). Büyük/küçük harf ve Türkçe karakter farkı gözetilmez. Etiketler: ifade z >= 3.0 olanlar (`tagsFor(strongOnly=true)`); "mavi muz" gibi renkli birleşik, nesnenin kendisi de en az z >= 2.5 değilse atılır (ölçüm: sörf fotoğrafına "mavi muz" yapışıyordu).
2. **Yarım yazı** (son kelime 1-2 harf): yalnızca etiket eşleşmesi gösterilir; eşleşme yoksa "bulunamadı". Anlam araması yapılmaz (alakasız sonuç göstermesin).
3. **Anlam araması** (tam kelime/cümle, CLIP): sonuç sırası = hem etiketle hem anlamla bulunanlar, yalnızca anlamla bulunanlar, en sonda yalnızca etiketle eşleşenler.
Sınır: etiket sözlüğü ~550 hazır ifade; 106/369 fotoğrafın güçlü etiketi yok (yalnızca anlam aramasıyla bulunur). "muz" modelin zayıf bildiği bir sözcüktü (yalnızca 1 fotoğrafta etiket, o da yanlış); `QueryPrompt` sözlüğüne "muz -> banana" eklenince 8 sonuçtan 7'si doğru muz fotoğrafı oldu. Başka zayıf sözcükler için aynı yöntem gerekir.

## Son temizlik ve telefon için düzeltmeler
**Silinenler:** Android Studio şablonundan kalan `ExampleUnitTest`, `ExampleInstrumentedTest`, boş `data_extraction_rules.xml` / `backup_rules.xml`; APK'dan `dense.safetensors` (yalnızca model hazırlamada gerekir) ve 32-bit işlemci kütüphaneleri çıkarıldı. APK 410 MB -> 323 MB (modeller 220 MB, azaltılamaz).
**Düzeltilen telefon riskleri:**
| Sorun | Düzeltme |
|---|---|
| `allowBackup=true`: telefon değişince indeks geri yüklenir, fotoğraf numaraları başka fotoğraflara denk gelir (yanlış sonuç) | `allowBackup=false` |
| Android 14+ "yalnızca seçtiklerim" izni desteklenmiyordu (galeri boş görünür) | `READ_MEDIA_VISUAL_USER_SELECTED` eklendi, tam ya da kısmi erişim yeter |
| Galeri yalnızca açılışta okunuyordu (yeni fotoğraf için uygulamayı kapatmak gerekirdi) | Uygulamaya her dönüşte (`ON_RESUME`) okunur; liste değiştiyse yalnızca yeni fotoğraflar indekslenir |
| Ekran dönünce model/indeks yeniden yükleniyordu | Dikey ekran kilidi (`screenOrientation=portrait`) |
| İzin kalıcı reddedilince "İzin ver" düğmesi işe yaramıyordu | "Ayarları aç" düğmesi eklendi |
| <20 fotoğraflı galeride z-skoru anlamsız, uydurma etiket üretir | Bu durumda etiket üretilmez (arama anlam yoluyla sürer) |
| Uygulama adı "GaleriArama" idi, ekranda "Akıllı Galeri" | Uygulama adı "Akıllı Galeri" |
**Bilinen, düzeltilmeyen sınırlar:** (1) İndeksleme yalnızca uygulama açıkken sürer; telefonda ~0.3 sn/fotoğraf varsayımıyla 5000 fotoğraf yaklaşık 25 dk (emülatörde ölçülen: 369 fotoğraf 114 sn; gerçek telefon süresi ölçülmedi). Yarıda kalırsa kaldığı yerden devam eder. (2) Tüm vektörler bellekte (5000 fotoğraf ~70 MB). (3) Etiket sözlüğü ~550 hazır ifade; modelin zayıf bildiği Türkçe sözcükler için elle sözlük gerekir (`QueryPrompt`). (4) Release (imzalı) APK üretilmedi; telefona debug APK kurulur.
