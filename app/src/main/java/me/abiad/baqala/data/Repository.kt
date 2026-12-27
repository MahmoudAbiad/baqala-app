package me.abiad.baqala.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import me.abiad.baqala.domain.Categories
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ShopState
import me.abiad.baqala.domain.SyncMerge
import java.util.UUID

/**
 * المستودع: نقطة واحدة بين الواجهة والتخزين/الشبكة.
 * كل تعديل يُحفظ محلياً فوراً (dirty) ثم تُحاول المزامنة؛
 * فشل الشبكة صامت والتعديل ينتظر المزامنة القادمة.
 */
class Repository(
    private val context: Context,
    private val db: BaqalaDatabase,
    private val api: ApiClient,
    private val settings: Settings,
) {
    // الترتيب: قسم «مشروبات وأكل جاهز» أولاً ثم بقية التصنيفات بترتيب Categories
    val products: Flow<List<Product>> =
        db.products().observeAll().map { list ->
            list.map { it.toDomain() }.sortedWith(
                compareBy({ Categories.ALL.indexOf(it.category).let { i -> if (i < 0) 999 else i } }, { it.name }),
            )
        }

    val shop: Flow<ShopState> =
        db.shop().observe().map { it?.toDomain() ?: ShopState() }

    /** أول تشغيل: منتجات حقيقية بصورها + تجريبية موسومة. */
    suspend fun seedIfNeeded() {
        if (db.products().count() > 0) {
            repairSeedImages()
            return
        }
        val now = System.currentTimeMillis()
        val items = mutableListOf<Product>()
        for (item in SeedCatalog.real) {
            val bytes = item.asset?.let {
                runCatching { context.assets.open(it).use { s -> s.readBytes() } }.getOrNull()
            }
            items += SeedCatalog.toProduct(item, bytes, isDemo = false, now = now)
        }
        for (item in SeedCatalog.demo) {
            items += SeedCatalog.toProduct(item, null, isDemo = true, now = now)
        }
        db.products().upsertAll(items.map { ProductEntity.from(it) })
        if (db.shop().get() == null) {
            db.shop().upsert(ShopEntity.from(ShopState(updatedAt = now)))
        }
        settings.setSeeded()
    }

    /**
     * إصلاح ذاتي: نسخة سابقة حذفت الصورة المحلية بعد رفعها للخادم،
     * وتبيّن أن صور الخادم خُزنت تالفة. نسترجع صور الكتالوج من أصول
     * التطبيق ونوسمها dirty لتُرفع من جديد بصيغة سليمة عند مزامنة الإدارة.
     */
    private suspend fun repairSeedImages() {
        // نسخة صور الكتالوج: 1 = صورة إندومي بالكاسة بدل الصحن
        val imageVersion = settings.seedImageVersion()
        for (item in SeedCatalog.real) {
            val asset = item.asset ?: continue
            val entity = db.products().getById(item.id) ?: continue
            val forceRefresh = imageVersion < 1 && item.id == "seed-indomie-ready"
            if ((entity.imageData != null && !forceRefresh) || entity.deleted) continue
            val bytes = runCatching {
                context.assets.open(asset).use { it.readBytes() }
            }.getOrNull() ?: continue
            db.products().upsert(
                entity.copy(
                    imageData = bytes,
                    dirty = true,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
        if (imageVersion < 1) settings.setSeedImageVersion(1)
    }

    suspend fun saveProduct(product: Product) {
        val toSave = product.copy(
            id = product.id.ifEmpty { UUID.randomUUID().toString() },
            updatedAt = System.currentTimeMillis(),
            dirty = true,
            deleted = false,
        )
        db.products().upsert(ProductEntity.from(toSave))
    }

    /** حذف ناعم: tombstone حتى تؤكده المزامنة (أو يُحذف فوراً إن كان تجريبياً). */
    suspend fun deleteProduct(product: Product) {
        if (product.isDemo) {
            db.products().deleteById(product.id)
        } else {
            db.products().upsert(
                ProductEntity.from(
                    product.copy(deleted = true, dirty = true, updatedAt = System.currentTimeMillis()),
                ),
            )
        }
    }

    suspend fun deleteDemoProducts() = db.products().deleteDemo()

    suspend fun saveShop(shop: ShopState) {
        db.shop().upsert(
            ShopEntity.from(shop.copy(updatedAt = System.currentTimeMillis(), dirty = true)),
        )
    }

    /**
     * مزامنة كاملة: رفع التعديلات المحلية أولاً (إن توفر PIN الإدارة)،
     * ثم سحب ودمج. ترجع true إن وصلنا للخادم أصلاً.
     */
    suspend fun sync(): Boolean {
        val pin = settings.storedPin()
        if (pin != null) pushDirty(pin)

        val remoteProducts = api.fetchProducts()
        val remoteShop = api.fetchShop()
        if (remoteProducts == null && remoteShop == null) return false

        if (remoteProducts != null) {
            val local = db.products().all().map { it.toDomain() }
            val merged = SyncMerge.merge(local, remoteProducts)
            val mergedIds = merged.map { it.id }.toSet()
            // ما اختفى من الدمج = حُذف بعيداً وهو نظيف محلياً
            for (l in local) if (l.id !in mergedIds) db.products().deleteById(l.id)
            db.products().upsertAll(merged.map { ProductEntity.from(it) })
        }
        if (remoteShop != null) {
            val localShop = db.shop().get()?.toDomain() ?: ShopState()
            db.shop().upsert(ShopEntity.from(SyncMerge.mergeShop(localShop, remoteShop)))
        }
        settings.setLastSync(System.currentTimeMillis())
        return true
    }

    private suspend fun pushDirty(pin: String) {
        for (entity in db.products().dirty()) {
            val product = entity.toDomain()
            if (product.deleted) {
                if (api.deleteProduct(product.id, pin)) db.products().deleteById(product.id)
            } else {
                api.pushProduct(product, pin)?.let { confirmed ->
                    // نحتفظ بالصورة المحلية دائماً: عرض فوري بلا نت، واحتياط إن فشل رابط الخادم
                    db.products().upsert(
                        ProductEntity.from(
                            product.copy(
                                imageUrl = confirmed.imageUrl ?: product.imageUrl,
                                dirty = false,
                            ),
                        ),
                    )
                }
            }
        }
        val shop = db.shop().get()?.toDomain()
        if (shop != null && shop.dirty && api.pushShop(shop, pin)) {
            db.shop().upsert(ShopEntity.from(shop.copy(dirty = false)))
        }
    }
}
