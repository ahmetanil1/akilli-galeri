#!/usr/bin/env bash
# Modelleri Hugging Face'ten indirir -> ml/models/ . Tekrar çalıştırırsan var olanı atlar.
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p models

HF=https://huggingface.co
IMG=$HF/Xenova/clip-vit-base-patch32/resolve/main                       # görüntü modeli (CLIP)
TXT=$HF/sentence-transformers/clip-ViT-B-32-multilingual-v1/resolve/main # çok dilli metin modeli

get() {  # get <url> <hedef-dosya>
  [ -s "models/$2" ] && { echo "var: $2"; return; }
  echo "indiriliyor: $2"; curl -fSL --silent --show-error -o "models/$2" "$1"
}

get "$IMG/onnx/vision_model_quantized.onnx" clip_vision.onnx     # fotoğraf -> 512 sayı (~87 MB)
get "$TXT/onnx/model_qint8_arm64.onnx"      clip_text.onnx       # cümle -> 768 sayı (~132 MB)
get "$TXT/vocab.txt"                        vocab.txt            # tokenizer sözlüğü
get "$TXT/2_Dense/model.safetensors"        dense.safetensors    # 768 -> 512 katmanı (kaynak)

# safetensors = [8 bayt başlık uzunluğu][JSON başlık][ham float32 veri]. Veri 512x768x4 = 1572864 bayt
# ve dosyanın SONUNDA; kuyruğunu kesince Kotlin'in doğrudan okuyabileceği ham matris elde ederiz.
[ -s models/dense.bin ] || tail -c 1572864 models/dense.safetensors > models/dense.bin
ls -lh models
