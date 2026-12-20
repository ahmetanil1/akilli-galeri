#!/usr/bin/env bash
# fetch_photos.sh'ten SONRA çalıştır. COCO val2017'den ~310 çeşitli fotoğraf daha indirir (ml/photos/)
# ve her fotoğrafın 5 İngilizce açıklamasını ml/photos/captions.tsv'ye yazar (dosya<TAB>küçük harfli açıklamalar).
# Açıklamalar, cümle sorgularının "doğru cevap"larını otomatik bulmak için kullanılır (ölçüm).
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p cache photos

ZIP=cache/annotations.zip; CAP=cache/captions_val2017.json
[ -s "$ZIP" ] || { echo "önce ./fetch_photos.sh çalıştır"; exit 1; }
[ -s "$CAP" ] || unzip -p "$ZIP" annotations/captions_val2017.json > "$CAP"

# Fotoğraf id'lerini sırala, her 16.'yı al: veri setine yayılmış ~310 farklı sahne.
jq -r '[.images[].id] | sort | to_entries | map(select(.key % 16 == 0)) | .[].value' "$CAP" > cache/extra_ids.txt
while read -r id; do
  f=$(printf '%012d.jpg' "$id")
  [ -s "photos/$f" ] || curl -fsS -o "photos/$f" "http://images.cocodataset.org/val2017/$f"
done < cache/extra_ids.txt

# id -> açıklamalar tablosu; sonra sadece elimizdeki dosyaları tut.
jq -r '(.annotations | group_by(.image_id)
        | map({key: (.[0].image_id|tostring), value: (map(.caption | ascii_downcase | gsub("[\n\t]"; " ")) | join(" ; "))})
        | from_entries) as $c
       | .images[] | (.id|tostring) as $i
       | [((("000000000000"+$i) | .[-12:]) + ".jpg"), $c[$i]] | @tsv' "$CAP" > cache/captions_all.tsv
ls photos/*.jpg | xargs -n1 basename | sort > cache/have.txt
awk -F'\t' 'NR==FNR{h[$1]=1; next} ($1 in h)' cache/have.txt cache/captions_all.tsv > photos/captions.tsv
echo "foto: $(ls photos/*.jpg | wc -l)  açıklama satırı: $(wc -l < photos/captions.tsv)"
