# Arama kalitesi ölçümü (rapor 1.1.3)

**Yöntem.** 60 fotoğraf (COCO val2017, 12 kategori x 5, `ml/photos/labels.tsv`), her kategori için bir Türkçe sorgu (köpek, kedi, at, pizza, bisiklet, otobüs, uçak, tren, fil, zürafa, oyuncak ayı, muz). Doğru cevap = etiketi o kategori olan 5 fotoğraf. Ölçüm, gerçek uygulama boru hattıyla (Android ön işleme + ONNX Runtime) emülatörde yapıldı: `androidTest/.../RetrievalEvalTest.kt`. Çalıştırma:

    cd android && ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.galeriarama.ml.RetrievalEvalTest
    adb logcat -d -s GaleriEval

**Metrikler.** Hit@1: ilk sonuç doğru mu (12 sorguda kaç tanesi). P@5: ilk 5 sonucun kaçı doğru (ortalama). mAP: her sorgunun Average Precision değerinin ortalaması (sıralamanın tamamının kalitesi; 1.0 = 5 doğru fotoğraf ilk 5 sırada).

| Sorgu şablonu | Hit@1 | P@5 | mAP |
|---|---|---|---|
| `{q}` (ham kelime) | 9/12 | 0.650 | 0.717 |
| `{q} görüntüsü` | 10/12 | 0.683 | 0.761 |
| `{q} fotoğrafı` | 9/12 | 0.750 | 0.777 |
| **`bir {q} fotoğrafı` (seçilen)** | **11/12** | **0.850** | **0.879** |
| `{q} resmi` | 9/12 | 0.633 | 0.727 |
| `içinde {q} olan bir fotoğraf` | 12/12 | 0.800 | 0.857 |
| `{q} var` | 8/12 | 0.600 | 0.641 |
| Topluluk A (bir X fotoğrafı + içinde X olan bir fotoğraf) | 11/12 | 0.817 | 0.874 |
| Topluluk B (A + X görüntüsü) | 11/12 | 0.800 | 0.871 |
| Topluluk C (7 şablonun hepsi) | 11/12 | 0.717 | 0.800 |

**Bulgular.**
- Şablon seçimi sonucu çok değiştiriyor: ham kelime 0.717, seçilen şablon 0.879 (CLIP alt yazı benzeri tam cümlelerle eğitildiği için).
- Birden çok şablonun vektörünü ortalamak (prompt ensemble) tek en iyi şablondan **daha iyi çıkmadı**; basit olan seçildi.
- Zayıf kategoriler (seçilen şablonla AP): muz 0.19, kedi 0.71, oyuncak ayı 0.86, köpek 0.85. Diğer 8 kategori 0.94-1.00.
- Seçilen şablonla ham kelime arasındaki fark, Android'in küçültme farkından (görüntü vektörü benzerliği 0.946-0.984, bkz UYGULAMA.md) daha büyük; yani ön işleme farkı asıl darboğaz değil.

**Sınırlar (raporda dürüstçe yazılacak).** Sadece 12 sorgu ve 60 fotoğraf; şablon bu 12 sorguda seçildi (aşırı uyum olasılığı var). Sorgular tek/iki kelime, uzun cümle ölçülmedi. Sonuç ayrıca "muz" gibi kısa, parçalara bölünen (`mu`, `##z`) kelimelerde zayıf.

**Süreler (emülatör).** Foto -> vektör 25-50 ms; 60 foto indeksleme ~5-8,5 sn; cümle -> vektör 1-9 ms; tam arama 22-78 ms.

---
# Genişletilmiş ölçüm: cümle sorguları ve "var mı / yok mu?" kararı

**Veri.** 369 COCO val2017 fotoğrafı (`ml/fetch_photos.sh` + `ml/fetch_extra.sh`), her birinin 5 İngilizce açıklaması (`ml/photos/captions.tsv`). **44 Türkçe sorgu** (`ml/photos/sorgular.tsv`): tek kelime, renk+nesne, eylem/sahne cümleleri ve galeride olmayan 6 sorgu (uzay roketi, denizaltı, piyano, yanardağ, balina, çadır). Bir fotoğraf, açıklamalarından biri sorgunun anahtar kelimelerini içeriyorsa "doğru cevap" sayılır (ör. "kırmızı otobüs" = aynı açıklamada `red` ve `bus|buses`). Ölçüm: `SentenceEvalTest.kt` (emülatör, gerçek boru hattı). Açıklamalardan otomatik etiketleme gürültülüdür (görünüp açıklanmamış nesneler "yanlış" sayılır), yani kesinlik değerleri gerçekte biraz daha iyi olabilir.

| Sorgu biçimi (38 sorguda) | Hit@1 | P@5 | mAP |
|---|---|---|---|
| ham sorgu | 23/38 | 0.584 | 0.558 |
| **"bir {q} fotoğrafı" (seçilen)** | **31/38** | **0.668** | **0.668** |

Şablon cümle sorgularında da yarar sağladı. Zayıf sorgular: muz (0.04), ata binen insan (0.02), yemek yiyen insan (0.22), çocuklar (0.32), trafik ışığı (0.27).

## Hangi sonuçlar gösterilsin? (eşik tasarımı)
İç çarpım puanları (0.2-0.3) tek başına güvenilir değil: galeride olmayan sorguların en yüksek puanı (0.263-0.285) var olanlarınkiyle (0.249-0.327) iç içe geçti. Bu yüzden:

1. **Göreli puan (z-skoru).** Sorgunun, galerideki *tüm* fotoğraflar üzerindeki puan dağılımına göre z = (puan - ort) / std. En iyi F1: `z >= 2.5` (kesinlik 0.648, duyarlılık 0.566, F1 0.551, ortalama 6.9 sonuç). En iyi marj kuralı ("en iyiden 0.04 düşüğe kadar") F1 0.534 verdi ve ~31 sonuç gösterdi, seçilmedi.
2. **Kelime dağarcığı farkı (contrast).** Her ifade için, sonuç fotoğrafının sorgu puanı ile aynı fotoğrafın ~380 bilinen ifadeden (sorgunun kendisi hariç) aldığı en iyi puan arasındaki fark (ilk 3 sonucun ortalaması). Galeride olmayan sorgular −0.025 ile −0.036 aralığında, olanların çoğu bunun üstünde (ör. pizza −0.010, kayak yapan insan +0.044, sörf yapan insan +0.056).

**Karar kuralı** (`ResultFilter.kt`): fark < −0.030 -> "bulunamadı" (galeride olmayan 6 sorgunun 4'ü, olan 38'in 2'si); −0.030..−0.024 -> "tam eşleşme yok, en yakınlar" (olmayanların kalan 2'si); aksi halde en iyi z >= 3.0 ise "sonuçlar", değilse "en yakınlar". z < 2.5 olan fotoğraf hiç gösterilmez. Galeri 20 fotoğraftan küçükse istatistik anlamsızdır, ilk 12 gösterilir.

**Sınırlar.** Eşikler aynı 44 sorguda ayarlandı (aşırı uyum riski). Dağarcık farkı, dağarcıkta karşılığı olmayan ama galeride var olan bir kavramı ("heykel") yanlışlıkla zayıf sayabilir. "Galeride yok" kararı kesin değil, olasılıksal bir sezgi; bu yüzden en zayıf durum bile "en yakın sonuçlar" olarak gösterilir.

## Öneriler ("Bunu mu demek istediniz?")
`Suggestions.kt`: ~380 ifade (10 renk x 32 nesne, 19 sahne, 10 eylem). Her ifade galeride aranır; en iyi z >= 3.5 ise "galeride var" sayılır. Sorgu sonuçsuz/zayıfsa, sorguya anlamca (vektör iç çarpımı) en yakın 3 *var olan* ifade önerilir. Boş ekranda en belirgin 10 basit nesne/sahne "Galerinde bunları arayabilirsin" olarak gösterilir. Süre (emülatör): metin modeli yükleme 1,6 sn, dağarcık hazırlama 2,1 sn.

---
# Parçalı indeks: fotoğrafın köşesindeki küçük nesneler (F7)

**Sorun.** CLIP bir fotoğraf için tek vektör üretir; bu vektör baskın nesneyi anlatır. Yaya geçidi fotoğrafının köşesindeki küçük bir dur levhası bu vektörde kaybolur.
**Çözüm.** İndekslemede her fotoğraf için *bütün* (ortadan kare, eski yöntem) + *parçalar* vektörlenir. Parçalar: kısa kenarı 448 piksele getirilmiş fotoğrafın 224'lük kareleri, üst üste biner (kısa kenarda 2, uzun kenarda en çok 4 konum; 4:3 bir fotoğrafta 6 parça, toplam 7 vektör). Aramada fotoğrafın puanı = bütün puanı ile **(parça puanı − ceza)** değerlerinin en yükseği. Hepsi indeks zamanında yapılır; aramada görüntü analizi yoktur (özgünlük şartı korunur).

**Ölçüm** (`PartsEvalTest`, emülatör, 366 fotoğraf; doğru cevaplar COCO'nun elle çizilmiş nesne kutuları, `ml/fetch_objects.sh` -> `ml/photos/objects.tsv`). "Küçük nesne" = fotoğrafın %0.5-6'sını kaplayan nesne; aynı kategoriden daha büyük bir nesne içeren fotoğraflar nötr sayıldı. 17 kategori (saat, şişe, kitap, kravat, cep telefonu, bıçak...), kategori başına en az 4 küçük örnek:

| Yöntem | Küçük nesne mAP | İlk 21'de bulma | Ana nesne mAP (38 sorgu) | Ana nesne Hit@1 |
|---|---|---|---|---|
| Eski: tek vektör | 0.281 | 0.352 | 0.668 | 31/38 |
| Parçalı, ceza 0 | 0.360 | 0.448 | 0.686 | 34/38 |
| **Parçalı, ceza 0.02 (seçilen)** | 0.353 | 0.426 | **0.714** | 32/38 |
| Parçalı, ceza 0.04 | 0.305 | 0.383 | 0.684 | 31/38 |

Küçük nesne aramasında yaklaşık %26 göreli iyileşme; ana nesne araması bozulmadı. **Maliyet:** indeksleme 366 fotoğraf için 18 sn -> 114 sn (emülatör, tek seferlik); veritabanı ~7 kat büyük (369 fotoğraf ~5 MB). **Sınır:** küçük nesne aramasının mAP'i hâlâ 0.35; çok küçük nesneler (çatal, bardak) zayıf kalıyor. Parçalar nesneyi bulmayı kolaylaştırır, garanti etmez.

## Model Türkçeyi her sözcükte iyi bilmiyor: eş anlamlı sözlük
Ölçüm (`QueryProbeTest`): köşede dur levhası olan fotoğraf için `dur levhası` -> 27. sıra (z=1.4), `dur işareti` -> 1. (z=4.6), `stop tabelası` -> 1. (z=5.5). "Levha" sözcüğü çok dilli metin modelinde zayıf. `QueryPrompt` bilinen zayıf ifadeleri eş anlamlısına çevirir (dur levhası -> stop tabelası, levha -> tabela, trafik lambası -> trafik ışığı). Sonuç: `dur levhası` 1. sıra, z=5.5, "Bulundu". Sözlük elle yazılmış küçük bir listedir; dışındaki zayıf sözcükler aynı sorunu yaşar.

## Karar kuralının güncellenmesi
Parçalar puan dağılımını kaydırdı; eski "dağarcık farkı" eşiğiyle (−0.030) galeride olan `köpek`, `fil`, `kar` gibi sorgular yanlışlıkla "bulunamadı" çıktı (VAR->None 2'den 6'ya). İki düzeltme:
1. Farkı hesaplarken sorguyla aynı kavramın alt/üst ifadeleri ("köpek" için "beyaz köpek") rakip sayılmaz. 6 -> 4.
2. Küçük nesnelerde (şişe −0.050, dur levhası, kırmızı ışık) ve galeride olmayan sorgularda (uzay roketi −0.039, yanardağ −0.041) fark aynı aralığa düşüyor; **ayırt edemiyor**. Bu yüzden fark artık "bulunamadı" demek için kullanılmıyor, yalnızca "tam eşleşme" yerine "en yakın sonuçlar" gösterilmesine yol açıyor (`CONTRAST_NEAR = -0.024`). "Bulunamadı" yalnızca hiçbir fotoğraf z >= 2.5 eşiğini geçmezse çıkar. Gerekçe: var olan bir fotoğrafa "yok" demek, olmayan bir şeye "en yakın sonuçlar" göstermekten daha pahalı.
Güncel tablo (44 sorgu, aynı veriyle ayarlandı, aşırı uyum riski var): var olan 38 sorgudan 31'i "bulundu", 3'ü "en yakın"; galeride olmayan 6 sorgunun hepsi "en yakın sonuçlar" (+ öneriler) gösterir. z >= 2.5 eşiği: kesinlik 0.586, duyarlılık 0.625, F1 0.558 (ort. 8.0 sonuç).
**Bilinen sınır:** `insan` gibi galerinin yarısında bulunan sorguda z-skoru dağılımı bozuk olduğu için yalnızca 2 sonuç çıkıyor (161 gerçek fotoğraf var).

## Fotoğraf etiketleri
Büyütme ekranında, o fotoğrafla güçlü eşleşen ifadeler gösterilir (`Suggestions.tagsFor`). Fotoğrafın puanı = bütün/parça en iyisi; z = (puan − ifadenin galeri ortalaması)/sapması. z >= 3.0 olanların hepsi (en çok 8), 3'ten azsa z >= 2.5 adaylarla 3'e tamamlanır. Aynı nesnenin birden çok renkli hali tekrarlanmaz. Örnek: köşede küçük dur levhası olan karlı yol -> "dur levhası, kar, köprü". z >= 2.5 tek başına denendi: bazı doğru etiketler eklendi ("kar") ama yanlışlar da ("sarı kediye turuncu köpek"); bu yüzden karma kural seçildi.

## Türkçe karaktersiz yazım
`TurkishFold`: bilinen ifade sözcüklerinden "sadeleştirilmiş -> gerçek" sözlüğü kurulur; kullanıcının sözcüğü bilinmiyorsa ve sadeleştirilmişi tek bir bilinen sözcüğe uyuyorsa o sözcük kullanılır. `kirmizi otobus` -> `kırmızı otobüs`: eskiden tek alakasız fotoğraf, şimdi "11 fotoğraf bulundu" (ilk sonuçlar otobüs). Bilinmeyen sözcüklere dokunulmaz.
