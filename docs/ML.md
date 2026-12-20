# ML hazırlığı: modeller ve test fotoğrafları

Hepsi `ml/` altında. İki bash script var, ikisi de tekrar çalıştırılabilir (var olanı atlar). `ml/models`, `ml/photos`, `ml/cache` .gitignore'da (büyük dosyalar).

## ml/fetch_models.sh -> ml/models/
| Dosya | Boyut | Kaynak | Ne işe yarar |
|---|---|---|---|
| clip_vision.onnx | ~85 MB | Xenova/clip-vit-base-patch32 (`onnx/vision_model_quantized.onnx`, 8-bit) | Fotoğraf (224x224) -> 512 sayılık vektör. **İndeksleme sırasında** çalışır |
| clip_text.onnx | ~129 MB | sentence-transformers/clip-ViT-B-32-multilingual-v1 (`onnx/model_qint8_arm64.onnx`) | Türkçe cümle -> 768 sayı. **Arama sırasında** çalışır |
| dense.bin | 1,5 MB | aynı repo `2_Dense/model.safetensors` | 768 -> 512 dönüşüm matrisi (512x768 float32). Metin vektörünü görüntü vektörüyle aynı uzaya taşır |
| vocab.txt | ~1 MB | aynı repo | Tokenizer sözlüğü (kelime parçası -> sayı) |
| dense.safetensors | 1,5 MB | aynı repo | dense.bin'in kaynağı (saklı) |

### Neden iki ayrı model?
CLIP, fotoğrafı ve cümleyi **aynı 512 boyutlu uzaya** koyar; yakın olanlar benzerdir. Orijinal CLIP İngilizce bilir. `clip-ViT-B-32-multilingual-v1` Türkçe dahil 50+ dili, orijinal CLIP'in metin uzayına hizalanmış öğrenir. Böylece fotoğraf tarafı orijinal CLIP, metin tarafı çok dilli model olur.

### dense.bin neden `tail -c 1572864`?
safetensors dosyası = [8 bayt: başlık uzunluğu][JSON başlık][ham veri]. Tek tensör var (`linear.weight`, F32, [512,768]) ve veri dosyanın sonunda: 512*768*4 = 1.572.864 bayt. Son bu kadar baytı kesince Python gerekmeden ham matrisi elde ederiz. Kotlin bunu `FloatBuffer` ile okur.

## ml/fetch_photos.sh -> ml/photos/
COCO val2017 (CC BY 4.0 açıklamalar, görseller Flickr lisanslı) veri setinden:
- 252 MB `annotations_trainval2017.zip` indirilir, içinden `instances_val2017.json` çıkarılır (`ml/cache`).
- `jq` ile 12 kategorinin her birinden, nesnenin fotoğrafın **%25'inden fazlasını kapladığı** 5 foto seçilir -> toplam 60 foto.
- Kategoriler: dog, cat, horse, pizza, bicycle, bus, airplane, train, elephant, giraffe, teddy bear, banana.
- `ml/photos/labels.tsv`: `dosya<TAB>kategori`. Bu, değerlendirmede "doğru cevap" tablosudur (Hit@1/mAP için).

Seçim nedeni: gerçek bir veri seti (rapor 1.1.2), ücretsiz, etiketli (doğru cevap otomatik biliniyor), indirmesi basit.

## Emülatöre gönderme
    adb push ml/photos/*.jpg /sdcard/Pictures/
Sonra her dosya için `MEDIA_SCANNER_SCAN_FILE` yayını (galeriye "yeni foto var" haberi). Emülatörde Fotoğraflar uygulamasında görünür.

## Modellerin giriş/çıkış sözleşmesi
| Model | Girdi | Çıktı |
|---|---|---|
| clip_vision.onnx | `pixel_values` float `[1,3,224,224]` (RGB, (x/255-mean)/std) | `image_embeds` float `[1,512]` |
| clip_text.onnx | `input_ids` int64 `[1,N]`, `attention_mask` int64 `[1,N]` | `last_hidden_state` float `[1,N,768]` -> ortalama havuz -> dense.bin (768->512) -> normalize |
CLIP ön işleme: mean = [0.48145466, 0.4578275, 0.40821073], std = [0.26862954, 0.26130258, 0.27577711].

## Tokenizer (F3) kısa özet
Model: DistilBERT çok dilli **cased** sözlüğü (119.547 parça). `do_lower_case=false`, aksan silinmez. Özel numaralar: [PAD]=0, [UNK]=100, [CLS]=101, [SEP]=102. Türkçe kelimeler küçük parçalara bölünür: `köpek` -> `k`, `##öp`, `##ek`. Model yine de anlam çıkarır, çünkü metin modeli çok dilli eğitildi.

## ml/fetch_objects.sh
`photos/objects.tsv` üretir: her fotoğraftaki tüm nesneler ve kapladıkları alan oranı (COCO `instances_val2017.json`'dan, jq ile). Köşedeki küçük nesne ölçümünün (PartsEvalTest, QueryProbeTest) doğru cevap listesidir. Önce `fetch_photos.sh` çalışmış olmalı.
