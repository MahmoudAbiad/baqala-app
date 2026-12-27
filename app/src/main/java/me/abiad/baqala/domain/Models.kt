package me.abiad.baqala.domain

/** تصنيفات المحل الثابتة — قائمة واحدة يستعملها التطبيق والـ Worker معاً. */
object Categories {
    val ALL = listOf(
        "مشروبات وأكل جاهز",
        "مشروبات ساخنة",
        "شاي وأعشاب",
        "مشروبات باردة",
        "بسكويت وكيك",
        "شوكولا وحلويات",
        "علكة وسكاكر",
        "موالح",
        "مواد غذائية",
        "ألبان وأجبان",
        "منظفات",
        "عناية شخصية",
        "أخرى",
    )
}

/**
 * منتج كما تراه الواجهة والمزامنة.
 * [price] بالليرة السورية الجديدة (أرقام صغيرة مثل 25 و50، وكسور بسيطة مسموحة)،
 * وغيابه (null) يعني «السعر عند المحل» —
 * لا نخترع سعراً لمنتج لا نعرف سعره.
 */
data class Product(
    val id: String,
    val name: String,
    val price: Double?,
    val category: String,
    val unit: String,
    val available: Boolean,
    val imageUrl: String?,
    val imageData: ByteArray?,
    val updatedAt: Long,
    val dirty: Boolean,
    val deleted: Boolean,
    val isDemo: Boolean,
) {
    // ByteArray يحتاج مقارنة محتوى لا مرجع
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Product) return false
        return id == other.id && name == other.name && price == other.price &&
            category == other.category && unit == other.unit &&
            available == other.available && imageUrl == other.imageUrl &&
            imageData.contentEquals(other.imageData) &&
            updatedAt == other.updatedAt && dirty == other.dirty &&
            deleted == other.deleted && isDemo == other.isDemo
    }

    override fun hashCode(): Int {
        var r = id.hashCode()
        r = 31 * r + name.hashCode()
        r = 31 * r + (price?.hashCode() ?: 0)
        r = 31 * r + updatedAt.hashCode()
        r = 31 * r + imageData.contentHashCode()
        return r
    }
}

/** حالة المحل: الاسم + فاتح/مسكّر + رسالة اختيارية للزباين. */
data class ShopState(
    val name: String = "إسبريسو أبو محمود",
    val isOpen: Boolean = true,
    val message: String = "",
    val updatedAt: Long = 0L,
    val dirty: Boolean = false,
)
