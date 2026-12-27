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

    /**
     * لا بذرة ولا بطاقات افتراضية (قرار محمود 2026-12-27):
     * المنتجات والصور تُجلب من الخادم، وRoom كاش فقط بعد أول جلب.
     * هنا نمسح التجريبي القديم وأي صورة محلية قديمة مرة واحدة.
     */
    suspend fun seedIfNeeded() {
        db.products().deleteDemo()
        if (settings.seedImageVersion() < 3) {
            for (entity in db.products().all()) {
                if (entity.imageData != null && entity.id.startsWith("seed-")) {
                    db.products().upsert(entity.copy(imageData = null, dirty = false))
                }
            }
            settings.setSeedImageVersion(3)
        }
        if (db.shop().get() == null) {
            db.shop().upsert(ShopEntity.from(ShopState(updatedAt = 0L)))
        }
        settings.setSeeded()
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
                    // الصورة صارت على الخادم: نمسح المحلية ونعتمد رابط الخادم وكاش Coil
                    db.products().upsert(
                        ProductEntity.from(
                            product.copy(
                                imageUrl = confirmed.imageUrl ?: product.imageUrl,
                                imageData = if (confirmed.imageUrl != null) null else product.imageData,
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
