#!/usr/bin/env bash
# يتحقق من ملفي الأذان ويكمل النسخة الناقصة من الأخرى (لا يحتاج إنترنت).
set -e; cd "$(dirname "$0")"
RAW=app/src/main/res/raw; WEB=app/src/main/assets/www/audio; mkdir -p "$RAW" "$WEB"
for f in adhan_fajr.mp3 adhan_regular.mp3 dua_wasila.mp3; do
  if [ ! -s "$RAW/$f" ] && [ -s "$WEB/$f" ]; then cp "$WEB/$f" "$RAW/$f"; fi
  if [ ! -s "$WEB/$f" ] && [ -s "$RAW/$f" ]; then cp "$RAW/$f" "$WEB/$f"; fi
  if [ ! -s "$RAW/$f" ] || [ ! -s "$WEB/$f" ]; then echo "ناقص: $f - ضعه في $RAW وفي $WEB"; exit 1; fi
  [ "$(wc -c < "$RAW/$f")" -gt 20000 ] || { echo "الملف $f فاسد"; exit 1; }
done
echo "ملفات الصوت موجودة وسليمة: adhan_fajr.mp3 (الفجر) و adhan_regular.mp3 (بقية الصلوات) و dua_wasila.mp3 (دعاء الوسيلة بعد الأذان)."
