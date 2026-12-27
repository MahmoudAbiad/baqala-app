#!/usr/bin/env python3
"""توليد QR جاهز للطباعة يعلَّق قدام المحل.

الافتراضي يشير لرابط تحميل APK الثابت من GitHub Releases.
بعد نشر الـ backend يفضَّل أن يشير لصفحة الهبوط (اسم المحل + حالته + زر تحميل):
    python3 tools/make_qr.py --url https://baqala-api.abiad.me

يحتاج حزمة segno:  pip install segno
"""
import argparse
import pathlib

DEFAULT_URL = (
    "https://github.com/MahmoudAbiad/baqala-app"
    "/releases/latest/download/baqala.apk"
)


def main() -> None:
    parser = argparse.ArgumentParser(description="توليد QR تحميل تطبيق البقالة")
    parser.add_argument("--url", default=DEFAULT_URL, help="الرابط الذي يشير إليه QR")
    parser.add_argument(
        "--out",
        default=str(pathlib.Path(__file__).parent.parent / "qr" / "baqala-qr.png"),
        help="مسار ملف PNG الناتج",
    )
    args = parser.parse_args()

    import segno  # مستورد هنا حتى --help يعمل بلا الحزمة

    out = pathlib.Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    # تصحيح خطأ عالٍ (h) حتى يُقرأ QR حتى لو اتسخ/تخدش الورق قدام المحل
    qr = segno.make(args.url, error="h")
    qr.save(out, scale=16, border=3, dark="#1B6B3A", light="white")
    print(f"QR -> {out}  ({args.url})")


if __name__ == "__main__":
    main()
