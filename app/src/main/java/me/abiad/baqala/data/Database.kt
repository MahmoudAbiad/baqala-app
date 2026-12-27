package me.abiad.baqala.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ShopState

/**
 * Room هو مصدر الحقيقة للواجهة (offline-first):
 * الشاشة تقرأ منه دائماً، والشبكة تزامنه في الخلفية فقط.
 */
@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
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
    fun toDomain() = Product(
        id, name, price, category, unit, available, imageUrl, imageData,
        updatedAt, dirty, deleted, isDemo,
    )

    override fun equals(other: Any?): Boolean =
        other is ProductEntity && toDomain() == other.toDomain()

    override fun hashCode(): Int = toDomain().hashCode()

    companion object {
        fun from(p: Product) = ProductEntity(
            p.id, p.name, p.price, p.category, p.unit, p.available,
            p.imageUrl, p.imageData, p.updatedAt, p.dirty, p.deleted, p.isDemo,
        )
    }
}

@Entity(tableName = "shop")
data class ShopEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val isOpen: Boolean,
    val message: String,
    val updatedAt: Long,
    val dirty: Boolean,
) {
    fun toDomain() = ShopState(name, isOpen, message, updatedAt, dirty)

    companion object {
        fun from(s: ShopState) = ShopEntity(1, s.name, s.isOpen, s.message, s.updatedAt, s.dirty)
    }
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE deleted = 0 ORDER BY category, name")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun all(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE dirty = 1 AND isDemo = 0")
    suspend fun dirty(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM products WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("SELECT COUNT(*) FROM products")
    suspend fun count(): Int

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: String): ProductEntity?
}

@Dao
interface ShopDao {
    @Query("SELECT * FROM shop WHERE id = 1")
    fun observe(): Flow<ShopEntity?>

    @Query("SELECT * FROM shop WHERE id = 1")
    suspend fun get(): ShopEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shop: ShopEntity)
}

@Database(entities = [ProductEntity::class, ShopEntity::class], version = 1, exportSchema = false)
abstract class BaqalaDatabase : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun shop(): ShopDao

    companion object {
        @Volatile private var instance: BaqalaDatabase? = null

        fun get(context: Context): BaqalaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                BaqalaDatabase::class.java,
                "baqala.db",
            ).build().also { instance = it }
        }
    }
}
