# Mimari

Bu belge Akıllı Galeri'nin mimarisini diyagramlarla ve mimari karar kayıtlarıyla anlatır. Diyagramlar [Mermaid](https://mermaid.js.org/) ile yazılmıştır; GitHub bunları doğrudan çizer.

## 1. Genel akış

Uygulamanın iki ayrı yolu vardır: fotoğrafları bir kez vektöre çeviren **indeksleme** ve her tuşta çalışan **arama**. Aramada hiçbir fotoğraf yeniden analiz edilmez; yalnızca sorgu metni yerel metin modeliyle vektöre çevrilir.

```mermaid
flowchart LR
    subgraph IDX["A. İndeksleme (bir kez, arka planda)"]
        direction LR
        G[Galeri<br/>MediaStore] --> P[Ön işleme<br/>bütün + parçalar 224x224]
        P --> IE[CLIP görüntü<br/>kodlayıcı]
        IE --> DB[(SQLite indeksi<br/>~7 vektör / foto)]
    end
    subgraph SRC["B. Arama (her tuşta)"]
        direction LR
        Q[Türkçe sorgu] --> T[Şablon +<br/>İngilizce karşılık]
        T --> TE[Çok dilli metin<br/>kodlayıcı]
        TE --> S[İç çarpım<br/>+ parça cezası]
        S --> Z[z-skoru eşiği]
        Z --> R[Sonuçlar /<br/>en yakın sonuçlar]
    end
    DB -. hazır vektörler .-> S
```

## 2. Bileşenler

Kod üç katmana ayrılır. Üst katman yalnızca altındakileri çağırır; ML katmanı arayüzden habersizdir, bu yüzden birim testlerle bilgisayarda sınanabilir.

```mermaid
flowchart TB
    subgraph UI["ui/ (Jetpack Compose)"]
        GS[GalleryScreen<br/>izin, galeri]
        SS[SearchScreen<br/>arama durumu, ızgara]
        PV[PhotoViewer<br/>büyütme, etiketler]
        PG[Paging, Thumbnail, theme]
    end
    subgraph ML["ml/"]
        QE[QueryEncoder<br/>EnglishQuery, QueryPrompt]
        TX[TextEncoder<br/>WordPieceTokenizer]
        SE[Search]
        RF[ResultFilter]
        IX[Indexer]
        IP[ImagePrep, ImageEncoder]
        SG[Suggestions, TagMatch, TurkishFold]
    end
    subgraph DATA["data/"]
        MS[MediaStoreReader]
        IDB[IndexDb<br/>SQLiteOpenHelper]
        VC[VectorCodec]
    end
    EXT1[(Android MediaStore)]
    EXT2[(SQLite index.db)]
    EXT3{{ONNX Runtime}}

    GS --> MS
    GS --> IX
    SS --> QE --> TX
    SS --> SE --> RF
    SS --> SG
    PV --> SG
    IX --> IP --> VC --> IDB
    SE --> IDB
    MS --> EXT1
    IDB --> EXT2
    TX --> EXT3
    IP --> EXT3
```

| Dosya | Görev |
|---|---|
| `ml/ImagePrep.kt` | Fotoğrafı CLIP girişine hazırlar: bütün görüntü ve örtüşen 224×224 parçalar |
| `ml/Indexer.kt` | Galeride indekste olmayanları işler, silinenleri indeksten atar |
| `ml/QueryEncoder.kt` | Sorgu vektörü = normalize(Türkçe şablon vektörü + İngilizce karşılık vektörü) |
| `ml/Search.kt` | Fotoğraf puanı = max(bütün, en iyi parça − 0.02) |
| `ml/ResultFilter.kt` | z-skoruyla karar: `Found` / `Near` / `None` |
| `ml/Suggestions.kt` | Etiket sözlüğü, fotoğraf etiketleri, “Bunu mu demek istediniz?” |
| `data/IndexDb.kt` | SQLite indeksi (şema sürüm 3) |

## 3. Kullanım senaryoları

```mermaid
flowchart LR
    K((Kullanıcı))
    A((Android<br/>sistemi))
    D((Geliştirici))
    subgraph APP["Akıllı Galeri"]
        U1[Galeri izni ver]
        U2[Fotoğrafları indeksle]
        U3[Türkçe istem yaz]
        U4[Sonuçları sayfalı gör]
        U5[Fotoğrafı büyüt, etiketleri gör]
        U6[Öneri / etiket seçip yeniden ara]
        U7[Ölçüm ve birim testleri]
    end
    K --- U1 & U3 & U4 & U5 & U6
    A --- U1 & U2
    D --- U7
    U5 -. extend .-> U4
    U6 -. extend .-> U3
```

## 4. Arama sırası

```mermaid
sequenceDiagram
    actor K as Kullanıcı
    participant UI as SearchScreen
    participant QE as QueryEncoder
    participant TE as TextEncoder
    participant DB as IndexDb (bellekte)
    participant RF as ResultFilter

    K->>UI: "kırmızı otobüs" yazar
    Note over UI: 120 ms bekler (debounce)
    UI->>QE: encode(metin)
    QE->>TE: "bir kırmızı otobüs fotoğrafı"
    QE->>TE: "a photo of red bus"
    TE-->>QE: iki vektör
    QE-->>UI: ortalaması (uzunluk 1)
    UI->>DB: tüm fotoğraf vektörleri
    UI->>UI: her foto için puan (bütün, parçalar)
    UI->>RF: sıralı puanlar
    RF-->>UI: Found / Near
    UI-->>K: sonuç ızgarası ya da "en yakın sonuçlar"
```

## 5. Veri modeli

Tek tablo yeterlidir. Vektörler fotoğraf başına tek bir `BLOB` olarak, n×512 `float` arka arkaya saklanır; ilk vektör bütün fotoğrafın, sonrakiler parçalarındır.

```mermaid
erDiagram
    PHOTO {
        INTEGER id PK "MediaStore fotoğraf kimliği"
        TEXT name "dosya adı"
        BLOB vector "n x 512 float (bütün + parçalar)"
    }
```

## 6. Mimari kararlar

Her karar: sorun, seçilen çözüm, neden, bedeli. Sayılar emülatörde, COCO val2017 fotoğraflarıyla ölçülmüştür (şablon karşılaştırması 60, diğerleri 369 fotoğraf).

### K1. Fotoğraf ve metin için ortak anlam uzayı (CLIP)
- **Sorun:** Etiketsiz fotoğrafları serbest Türkçe cümleyle aramak.
- **Karar:** CLIP ViT-B/32 görüntü kodlayıcısı + çok dilli metin kodlayıcısı; benzerlik iç çarpımdır.
- **Neden:** Sabit etiket kümesi gerekmez (ML Kit etiketlemesi bunu sınırlar); başlık üretme yöntemi yavaş ve hatalı cümle üretir; iç çarpım çok hızlıdır.
- **Bedel:** Modeller ≈220 MB, APK ≈320 MB; çok küçük nesneler zayıf.

### K2. Arama anında görüntü analizi yok (önceden indeks)
- **Karar:** Fotoğraflar bir kez vektörlenip SQLite'ta saklanır; aramada yalnızca sorgu (1–4 ms) kodlanır.
- **Neden:** Her tuşta yüzlerce fotoğrafı yeniden işlemek mümkün değildir; yeni fotoğraf eklenince yalnızca o işlenir.
- **Bedel:** İlk indeksleme sürer (366 fotoğraf ≈64 sn); bitene kadar arama yapılamaz.

### K3. Room yerine doğrudan SQLite
- **Karar:** `SQLiteOpenHelper` ve tek tablo.
- **Neden:** Şema tek tablodur; Room'un kod üretimi ve ek bağımlılığı bu iş için gereksiz.
- **Bedel:** SQL elle yazılır; şema değişince `onUpgrade` tabloyu yeniden kurar (indeks yeniden üretilir).

### K4. Parçalı indeks
- **Sorun:** Tek vektör fotoğrafın ortasını temsil eder; köşedeki küçük nesne kaybolur.
- **Karar:** Her fotoğraf için bütün + en çok 8 örtüşen 224×224 parça; puan = max(bütün, parça − 0.02).
- **Neden:** Küçük nesne mAP 0.321 → 0.411; ceza, bağlamdan kopuk parçaların rastgele yüksek puan almasını önler (ceza 0.04 fazla sert: 0.361).
- **Bedel:** Fotoğraf başına ≈7 vektör, indeksleme ≈175 ms/foto.

### K5. Sabit eşik yerine galeriye göre göreli eşik (z-skoru)
- **Sorun:** Puanın mutlak değeri galeriye ve sorguya göre değişir.
- **Karar:** z = (puan − ortalama) / standart sapma; z ≥ 2.5 gösterilir, en yüksek z < 3.0 ise “en yakın sonuçlar”.
- **Neden:** En iyi sabit puan farkı F1 0.582, z ≥ 2.5 ise 0.655 verdi.
- **Bedel:** “Galeride var” ve “yok” sorguları z'ye göre tam ayrılmaz (var: 3.0–5.6, yok: 3.0–4.1).

### K6. “Bulunamadı” yerine “en yakın sonuçlar”
- **Karar:** Hiçbir fotoğraf eşiği geçmezse en yakın 15 fotoğraf “tam eşleşme bulunamadı” notuyla gösterilir; yalnızca galeri boşsa sonuç yoktur.
- **Neden:** “Var” ve “yok” sorguları ayrılamadığı için kesin “yok” demek yanlış olurdu; boş ekran yerine yakın sonuç daha yararlıdır.

### K7. Her fotoğrafa en az 3 etiket
- **Karar:** z ≥ 3.0 ifadeler etiket olur (en çok 12); 3'ten azsa en iyi adaylarla 3'e tamamlanır.
- **Neden:** Her fotoğraf yazdıkça etiket aramasında bulunabilir olmalı.
- **Bedel:** Tamamlanan zayıf etiketler bazen yanlıştır (örneğin klavyeye “yaya geçidi çizgileri”).

### K8. Türkçe sorguya İngilizce karşılık eklemek
- **Karar:** Sorgu vektörü = Türkçe şablon vektörü + (sözlükle çevrilmiş) İngilizce vektörü.
- **Neden:** Hit@1 33/38 → 36/38, mAP 0.738 → 0.791; ayrı çeviri modeli gerekmez.
- **Bedel:** Sözlük ≈270 sözcüklüktür; sözlükte olmayan sözcükte yalnızca Türkçe vektör kullanılır.

### K9. Denenip bırakılanlar
- **Geri bildirimle sorgu güncelleme (Rocchio):** mAP 0.738 → 0.726; ilk sonuç yanlışsa yanlışı pekiştirdiği için koddan çıkarıldı.
- **Yalnızca sabit puan farkı eşiği:** F1 en fazla 0.582, z-skoru kadar iyi değil.
- **Ham sorgu:** “muz” gibi tek kelime, şablonlu sorgudan daha kötüdür (mAP 0.717 → 0.879).

## 7. Sınırlar

Ölçümler emülatörde ve 369 COCO fotoğrafında yapıldı; gerçek telefon süreleri ölçülmedi. Küçük nesneler (çatal, fincan, saksı bitkisi) ve renkli sorgular zayıftır. Debug APK debug anahtarıyla imzalıdır; mağaza dağıtımı için release imzası gerekir.
