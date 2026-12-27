#!/usr/bin/env bash
# فك الملفات الثنائية المحفوظة بصيغة .b64 (صور المنتجات الأولية).
# سبب هذا النمط: أداة رفع الملفات للمستودع تقبل UTF-8 فقط، فالثنائيات
# تسافر كنص base64 وتُستعاد وقت البناء. النسخة المشفرة لا تُحذف:
# تُنقل إلى .local/restored-b64/ حتى لا تدخل أصول التطبيق وتبقى قابلة للاسترجاع.
set -euo pipefail
cd "$(dirname "$0")/.."
# قرار محمود: صور المنتجات من الخادم فقط، لا صور مدمجة بالتطبيق.
# نحذف مجلد بذرة الصور قبل البناء حتى لو بقيت ملفاته بالمستودع مؤقتاً.
rm -rf app/src/main/assets/seed
find . -name '*.b64' -not -path './build/*' -not -path './.local/*' -not -path './app/build/*' | while read -r encoded; do
  target="${encoded%.b64}"
  mkdir -p "$(dirname "$target")"
  base64 -d "$encoded" > "$target"
  echo "restored: $target"
  backup=".local/restored-b64/${encoded#./}"
  mkdir -p "$(dirname "$backup")"
  mv -f "$encoded" "$backup"
done
