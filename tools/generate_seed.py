#!/usr/bin/env python3
"""توليد بيانات أولية حقيقية من كتالوج المحل.

يقرأ catalog.md (جدول: الاسم | التصنيف | الوحدة | السعر | مصدر السعر | ملف الصورة)
ويولّد:
  - app/.../data/SeedCatalog.kt
  - app/src/main/assets/seed/*.jpg.b64  (صور مضغوطة: أقصى بعد 600px،
    جودة تنازلية حتى يبقى مجموعها خفيفاً على APK؛ تُستعاد وقت البناء
    بـ tools/restore_binaries.sh لأن رفع المستودع يقبل UTF-8 فقط)

الاستعمال:
  python3 tools/generate_seed.py ~/workspace/baqala-seed/catalog.md
المنتجات بلا سعر تبقى بلا سعر (تظهر «السعر عند المحل») — لا نخترع أسعاراً.
"""
import base64
import io
import pathlib
import sys

from PIL import Image

ROOT = pathlib.Path(__file__).parent.parent
SEED_KT = ROOT / "app/src/main/java/me/abiad/baqala/data/SeedCatalog.kt"
ASSETS = ROOT / "app/src/main/assets/seed"
MAX_DIM = 600
TARGET_BYTES = 30_000


def parse_catalog(path: pathlib.Path):
    rows = []
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line.startswith("|") or "الاسم" in line or "---" in line:
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) >= 6:
            rows.append(cells)
    return rows


def compress(photo: pathlib.Path) -> bytes:
    img = Image.open(photo).convert("RGB")
    img.thumbnail((MAX_DIM, MAX_DIM), Image.LANCZOS)
    quality = 78
    while True:
        buf = io.BytesIO()
        img.save(buf, "JPEG", quality=quality, optimize=True)
        data = buf.getvalue()
        if len(data) <= TARGET_BYTES or quality <= 45:
            return data
        quality -= 9


def kotlin_escape(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"')


def main() -> None:
    catalog = pathlib.Path(sys.argv[1]).expanduser()
    rows = parse_catalog(catalog)
    assert rows, "الكتالوج فارغ"
    ASSETS.mkdir(parents=True, exist_ok=True)
    for old in ASSETS.glob("*"):
        old.unlink()

    items = []
    total = 0
    for name, category, unit, price, _src, photo_rel, *_ in rows:
        photo = catalog.parent / photo_rel
        assert photo.exists(), f"صورة مفقودة: {photo}"
        data = compress(photo)
        total += len(data)
        filename = photo.name
        (ASSETS / filename).write_bytes(data)
        (ASSETS / (filename + ".b64")).write_bytes(base64.b64encode(data))
        price_kt = f"{float(price)}" if price else "null"
        items.append(
            f'        SeedItem("seed-{photo.stem}", "{kotlin_escape(name)}", '
            f'"{kotlin_escape(category)}", "{kotlin_escape(unit)}", '
            f'"seed/{filename}", price = {price_kt}),'
        )

    SEED_KT.write_text(
        '''package me.abiad.baqala.data

import me.abiad.baqala.domain.Product

/**
 * منتجات أول تشغيل — مولّدة آلياً من كتالوج المحل الحقيقي
 * بـ tools/generate_seed.py، لا تعدّلها يدوياً.
 * الصور في assets/seed/ (تُستعاد وقت البناء من .b64).
 * الأسعار بالليرة الجديدة؛ الغائب منها يظهر «السعر عند المحل».
 * لإضافة منتجات جديدة: حدّث الكتالوج وأعد التوليد، أو أضفها من إدارة التطبيق.
 */
object SeedCatalog {
    data class SeedItem(
        val id: String,
        val name: String,
        val category: String,
        val unit: String,
        val asset: String?,
        val price: Double? = null,
    )

    val real = listOf(
'''
        + "\n".join(items)
        + '''
    )

    // لا منتجات تجريبية: الكتالوج الحقيقي يكفي. الآلية باقية إن احتيجت لاحقاً.
    val demo = emptyList<SeedItem>()

    fun toProduct(item: SeedItem, imageData: ByteArray?, isDemo: Boolean, now: Long) = Product(
        id = item.id,
        name = item.name,
        price = item.price,
        category = item.category,
        unit = item.unit,
        available = true,
        imageUrl = null,
        imageData = imageData,
        updatedAt = now,
        dirty = !isDemo, // الحقيقية تُرفع للخادم عند أول مزامنة إدارة
        deleted = false,
        isDemo = isDemo,
    )
}
''',
        encoding="utf-8",
    )
    print(f"{len(rows)} منتجاً، مجموع الصور المضغوطة {total/1024:.0f}KB")
    print(f"-> {SEED_KT}")
    print(f"-> {ASSETS} ({len(list(ASSETS.glob('*.b64')))} صورة .b64)")


if __name__ == "__main__":
    main()
