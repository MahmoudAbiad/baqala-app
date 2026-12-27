package me.abiad.baqala.domain

import kotlin.math.round

/**
 * تنسيق السعر بالليرة السورية الجديدة: أرقام صغيرة (٢٥، ٥٠، ٧٥)
 * بلا فواصل آلاف مضللة، وكسور بسيطة عند الحاجة (١٢٫٥).
 * دالة نقية قابلة للاختبار، بلا اعتماد على Locale الجهاز حتى النتيجة ثابتة.
 */
object PriceFormat {
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun format(price: Double?): String {
        if (price == null) return "السعر عند المحل"
        return "${toArabic(editable(price)).replace('.', '٫')} ل.س"
    }

    /** صيغة قابلة للتحرير في حقل السعر: بلا أصفار زائدة (25 لا 25.0). */
    fun editable(price: Double): String {
        val rounded = round(price * 100) / 100
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString()
        else rounded.toString().trimEnd('0').trimEnd('.')
    }

    /**
     * يقبل أرقاماً عربية أو إنجليزية وكسراً بسيطاً (25 أو 12.5 أو ١٢٫٥).
     * يرجع null إن كان الإدخال فارغاً أو غير صالح.
     */
    fun parse(input: String): Double? {
        val normalized = input.trim().map { c ->
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                '٫', ',' -> '.'
                else -> c
            }
        }.joinToString("").replace(" ", "")
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        if (value < 0 || value > 1_000_000) return null
        return round(value * 100) / 100
    }

    /** «منذ ٥ دقائق» / «منذ ساعة» لوقت آخر تحديث لحالة المحل. */
    fun timeAgo(updatedAt: Long, now: Long): String {
        if (updatedAt <= 0L) return ""
        val minutes = ((now - updatedAt) / 60_000L).coerceAtLeast(0)
        return when {
            minutes < 1 -> "الآن"
            minutes == 1L -> "منذ دقيقة"
            minutes == 2L -> "منذ دقيقتين"
            minutes < 60 -> "منذ ${toArabic(minutes.toString())} دقيقة"
            minutes < 120 -> "منذ ساعة"
            minutes < 60 * 24 -> "منذ ${toArabic((minutes / 60).toString())} ساعة"
            else -> "منذ ${toArabic((minutes / (60 * 24)).toString())} يوم"
        }
    }

    private fun toArabic(s: String): String =
        s.map { if (it in '0'..'9') arabicDigits[it - '0'] else it }.joinToString("")
}
