#!/usr/bin/env bash
# Her fotoğraftaki TÜM nesneleri ve kapladıkları alan oranını yazar: photos/objects.tsv
#   dosya<TAB>kategori:oran;kategori:oran;...   (oran = nesne alanı / fotoğraf alanı)
# Amaç: "köşedeki küçük nesne de aranınca bulunuyor mu?" ölçümü için doğru cevap listesi (COCO'nun elle çizilmiş kutuları).
set -euo pipefail
cd "$(dirname "$0")"
JSON=cache/instances_val2017.json
[ -s "$JSON" ] || { echo "önce ./fetch_photos.sh çalıştır"; exit 1; }
ls photos/*.jpg | xargs -n1 basename | sort > cache/have.txt
jq -r --rawfile have cache/have.txt '
  ($have | split("\n") | map(select(length>0))) as $files |
  (.categories | map({key:(.id|tostring), value:.name}) | from_entries) as $name |
  (.images | map({key:(.id|tostring), value:{f:((("000000000000"+(.id|tostring))|.[-12:])+".jpg"), a:(.width*.height)}}) | from_entries) as $img |
  [.annotations[] | {i:(.image_id|tostring), c:$name[(.category_id|tostring)], r:(.area/$img[(.image_id|tostring)].a)}]
  | group_by(.i) | .[]
  | $img[.[0].i].f as $f | select($files | index($f))
  | [$f, (group_by(.c) | map("\(.[0].c):\((map(.r)|max*1000|round)/1000)") | join(";"))] | @tsv
' "$JSON" > photos/objects.tsv
echo "satır: $(wc -l < photos/objects.tsv)"; head -3 photos/objects.tsv
