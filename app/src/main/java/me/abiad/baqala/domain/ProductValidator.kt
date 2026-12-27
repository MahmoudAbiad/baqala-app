package me.abiad.baqala.domain

/** تحقق مدخلات المنتج — نفس القواعد في الـ Worker (worker/src/validate.js). */
object ProductValidator {
    const val MAX_NAME = 80
    const val MAX_UNIT = 30
    const val MAX_IMAGE_BYTES = 90_000

    /** يرجع رسالة خطأ عربية، أو null إن كان المنتج صالحاً. */
    fun validate(name: String, price: Double?, category: String, unit: String, imageBytes: Int): String? {
        if (name.trim().length < 2) return "اكتب اسم المنتج"
        if (name.trim().length > MAX_NAME) return "اسم المنتج طويل جداً"
        if (price != null && (price < 0 || price > 1_000_000)) return "السعر غير صحيح"
        if (category !in Categories.ALL) return "اختر تصنيفاً صحيحاً"
        if (unit.trim().length > MAX_UNIT) return "الوحدة طويلة جداً"
        if (imageBytes > MAX_IMAGE_BYTES) return "الصورة كبيرة جداً، جرّب صورة أصغر"
        return null
    }
}
