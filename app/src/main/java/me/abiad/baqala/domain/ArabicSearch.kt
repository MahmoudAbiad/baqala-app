package me.abiad.baqala.domain

/**
 * بحث عربي مرن: أ/إ/آ/ا نفس الشيء، وكذلك ة/ه وي/ى وؤ/ئ،
 * بلا تشكيل ولا تطويل، والأرقام العربية والإنجليزية متكافئة.
 */
object ArabicSearch {

    fun normalize(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
                'ة' -> out.append('ه')
                'ى' -> out.append('ي')
                'ؤ' -> out.append('و')
                'ئ' -> out.append('ي')
                'ـ' -> Unit // تطويل
                in 'ً'..'ٟ', 'ٰ' -> Unit // تشكيل
                in '٠'..'٩' -> out.append('0' + (ch - '٠'))
                in '۰'..'۹' -> out.append('0' + (ch - '۰'))
                else -> out.append(ch)
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    /** كل كلمة بالبحث لازم تظهر بالاسم أو التصنيف، بأي ترتيب. */
    fun matches(query: String, name: String, category: String = ""): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        val haystack = normalize("$name $category")
        return q.split(' ').all { token -> token.isEmpty() || haystack.contains(token) }
    }
}
