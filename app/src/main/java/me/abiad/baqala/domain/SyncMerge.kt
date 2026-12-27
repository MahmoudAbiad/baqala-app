package me.abiad.baqala.domain

/**
 * دمج المزامنة: آخر كتابة تفوز حسب updated_at.
 * قواعد تحمي تعديلات الأب المحلية من الضياع:
 * - منتج محلي dirty (لم يُرفع بعد) لا يُستبدل بنسخة أقدم من الخادم.
 * - منتج تجريبي (demo) محلي فقط، لا يأتي من الخادم ولا يذهب إليه.
 * - منتج نظيف غائب عن الخادم = حُذف من جهاز آخر، فيُحذف محلياً.
 */
object SyncMerge {
    fun merge(local: List<Product>, remote: List<Product>): List<Product> {
        val remoteById = remote.associateBy { it.id }
        val result = mutableListOf<Product>()
        val seen = mutableSetOf<String>()

        for (l in local) {
            seen += l.id
            val r = remoteById[l.id]
            when {
                l.isDemo -> result += l
                r == null -> {
                    // غائب عن الخادم: نبقيه إن كان تعديلاً محلياً لم يُرفع، وإلا حُذف بعيداً
                    if (l.dirty) result += l
                }
                l.dirty && l.updatedAt >= r.updatedAt -> result += l
                // الخادم مصدر الحقيقة: النسخة المحلية النظيفة تُستبدل بنسخته دائماً
                // (بذرة قديمة بتوقيت أحدث كانت تحجب روابط صور الخادم)
                else -> result += r.copy(
                    dirty = false, deleted = false, isDemo = false,
                    imageData = if (r.imageUrl != null) null else l.imageData,
                )
            }
        }
        for (r in remote) {
            if (r.id !in seen) result += r.copy(dirty = false, deleted = false, isDemo = false)
        }
        return result
    }

    /** حالة المحل: الأحدث تفوز، والتعديل المحلي غير المرفوع لا يضيع. */
    fun mergeShop(local: ShopState, remote: ShopState): ShopState =
        if (local.dirty && local.updatedAt >= remote.updatedAt) local
        else if (remote.updatedAt > local.updatedAt) remote.copy(dirty = false)
        else local.copy(dirty = false)
}
