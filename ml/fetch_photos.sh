#!/usr/bin/env bash
# COCO val2017'den 12 kategori x 5 fotoğraf seçer -> ml/photos/ ve ml/photos/labels.tsv (dosya<TAB>kategori)
# "Kategorinin fotoğrafın büyük kısmını kaplaması" (alan > %25) şartı arar; böylece doğru cevap net olur.
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p cache photos

ZIP=cache/annotations.zip; JSON=cache/instances_val2017.json
[ -s "$ZIP" ] || curl -fSL --silent --show-error -o "$ZIP" http://images.cocodataset.org/annotations/annotations_trainval2017.zip
[ -s "$JSON" ] || unzip -p "$ZIP" annotations/instances_val2017.json > "$JSON"

CATS='["dog","cat","horse","pizza","bicycle","bus","airplane","train","elephant","giraffe","teddy bear","banana"]'

# jq: her anotasyon için kategori adı + kapladığı alan oranı hesapla; eşiği geçenleri kategoriye göre grupla, ilk 5'i al.
jq -r --argjson cats "$CATS" '
  (.categories | map({key:(.id|tostring), value:.name}) | from_entries) as $name |
  (.images     | map({key:(.id|tostring), value:(.width*.height)}) | from_entries) as $size |
  [ .annotations[]
    | {id:.image_id, cat:$name[(.category_id|tostring)], r:(.area/$size[(.image_id|tostring)])}
    | select(.cat as $c | $cats | index($c))
    | select(.r > 0.25) ]
  | group_by(.cat) | .[] | (map(.id) | unique | .[0:5]) as $ids | .[0].cat as $c | $ids[] | "\(.)\t\($c)"
' "$JSON" > cache/secim.tsv

: > photos/labels.tsv
while IFS=$'\t' read -r id cat; do
  f=$(printf '%012d.jpg' "$id")
  [ -s "photos/$f" ] || curl -fsS -o "photos/$f" "http://images.cocodataset.org/val2017/$f"
  printf '%s\t%s\n' "$f" "$cat" >> photos/labels.tsv
done < cache/secim.tsv
echo "foto: $(ls photos/*.jpg | wc -l)  etiket satırı: $(wc -l < photos/labels.tsv)"
