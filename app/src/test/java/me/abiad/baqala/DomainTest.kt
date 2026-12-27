package me.abiad.baqala

import me.abiad.baqala.domain.PriceFormat
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ProductValidator
import me.abiad.baqala.domain.ShopState
import me.abiad.baqala.domain.SyncMerge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceFormatTest {
    @Test fun `غياب السعر يظهر السعر عند المحل`() {
        assertEquals("السعر عند المحل", PriceFormat.format(null))
    }

    @Test fun `تنسيق ليرة جديدة بأرقام صغيرة بلا فواصل آلاف`() {
        assertEquals("٢٥ ل.س", PriceFormat.format(25.0))
        assertEquals("٥٠ ل.س", PriceFormat.format(50.0))
        assertEquals("٧٥ ل.س", PriceFormat.format(75.0))
        assertEquals("١٢٫٥ ل.س", PriceFormat.format(12.5))
        assertEquals("٢٥ ل.س", PriceFormat.format(25.0))
    }

    @Test fun `قراءة أرقام عربية وإنجليزية وكسور بسيطة`() {
        assertEquals(25.0, PriceFormat.parse("٢٥")!!, 0.0)
        assertEquals(50.0, PriceFormat.parse("50")!!, 0.0)
        assertEquals(12.5, PriceFormat.parse("١٢٫٥")!!, 0.0)
        assertEquals(12.5, PriceFormat.parse("12,5")!!, 0.0)
        assertNull(PriceFormat.parse(""))
        assertNull(PriceFormat.parse("abc"))
        assertNull(PriceFormat.parse("-5"))
    }

    @Test fun `وقت نسبي`() {
        val now = 1_000_000_000L
        assertEquals("الآن", PriceFormat.timeAgo(now - 10_000, now))
        assertEquals("منذ ٥ دقيقة", PriceFormat.timeAgo(now - 5 * 60_000, now))
        assertEquals("منذ ساعة", PriceFormat.timeAgo(now - 90 * 60_000, now))
        assertEquals("", PriceFormat.timeAgo(0, now))
    }
}

class ProductValidatorTest {
    @Test fun `منتج صالح بلا سعر`() {
        assertNull(ProductValidator.validate("سكر", null, "مواد غذائية", "كغ", 0))
    }

    @Test fun `رفض مدخلات خاطئة`() {
        assertTrue(ProductValidator.validate("س", null, "مواد غذائية", "كغ", 0) != null)
        assertTrue(ProductValidator.validate("سكر", -1.0, "مواد غذائية", "كغ", 0) != null)
        assertTrue(ProductValidator.validate("سكر", 25.0, "تصنيف وهمي", "كغ", 0) != null)
        assertTrue(ProductValidator.validate("سكر", 25.0, "مواد غذائية", "كغ", 200_000) != null)
    }
}

class SyncMergeTest {
    private fun product(
        id: String,
        updatedAt: Long,
        dirty: Boolean = false,
        isDemo: Boolean = false,
        name: String = id,
    ) = Product(id, name, null, "أخرى", "قطعة", true, null, null, updatedAt, dirty, false, isDemo)

    @Test fun `الأحدث يفوز`() {
        val merged = SyncMerge.merge(
            local = listOf(product("a", updatedAt = 100, name = "قديم")),
            remote = listOf(product("a", updatedAt = 200, name = "جديد")),
        )
        assertEquals("جديد", merged.single().name)
        assertFalse(merged.single().dirty)
    }

    @Test fun `تعديل محلي غير مرفوع لا يضيع`() {
        val merged = SyncMerge.merge(
            local = listOf(product("a", updatedAt = 300, dirty = true, name = "تعديل الأب")),
            remote = listOf(product("a", updatedAt = 200, name = "نسخة الخادم")),
        )
        assertEquals("تعديل الأب", merged.single().name)
        assertTrue(merged.single().dirty)
    }

    @Test fun `غياب عن الخادم يعني حذفاً بعيداً للنظيف فقط`() {
        val merged = SyncMerge.merge(
            local = listOf(
                product("gone", updatedAt = 100),
                product("pending", updatedAt = 100, dirty = true),
                product("demo", updatedAt = 100, isDemo = true),
            ),
            remote = emptyList(),
        )
        assertEquals(setOf("pending", "demo"), merged.map { it.id }.toSet())
    }

    @Test fun `منتج جديد من الخادم يضاف`() {
        val merged = SyncMerge.merge(emptyList(), listOf(product("x", updatedAt = 50)))
        assertEquals(1, merged.size)
    }

    @Test fun `حالة المحل الأحدث تفوز والمحلي غير المرفوع محمي`() {
        val localDirty = ShopState(isOpen = false, updatedAt = 300, dirty = true)
        val remote = ShopState(isOpen = true, updatedAt = 200)
        assertFalse(SyncMerge.mergeShop(localDirty, remote).isOpen)

        val localClean = ShopState(isOpen = true, updatedAt = 100)
        val remoteNewer = ShopState(isOpen = false, message = "نفتح ٤", updatedAt = 400)
        val merged = SyncMerge.mergeShop(localClean, remoteNewer)
        assertFalse(merged.isOpen)
        assertEquals("نفتح ٤", merged.message)
    }
}

class ArabicSearchTest {
    @Test fun `همزات الألف متكافئة`() {
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("اندومي", "إندومي جاهزة بالكاسة"))
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("إندومي", "اندومي جاهزة"))
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("أعشاب", "شاي وأعشاب"))
    }

    @Test fun `تاء مربوطة وألف مقصورة وتشكيل`() {
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("قهوه", "قهوة مثلجة"))
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("متة", "خارطة متة"))
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("شاي", "شَاي أخضر"))
    }

    @Test fun `كلمات متعددة بأي ترتيب وأرقام`() {
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("كاسة اندومي", "إندومي جاهزة بالكاسة"))
        assertTrue(me.abiad.baqala.domain.ArabicSearch.matches("1 لتر", "مياه دريكيش ١ لتر"))
        assertFalse(me.abiad.baqala.domain.ArabicSearch.matches("بيبسي", "سفن أب 1 لتر"))
    }
}
