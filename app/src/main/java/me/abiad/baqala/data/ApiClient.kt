package me.abiad.baqala.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.abiad.baqala.BuildConfig
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ShopState
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * عميل API خفيف بـ HttpURLConnection المدمج — بلا مكتبات شبكة إضافية
 * حتى يبقى APK صغيراً. كل فشل يرجع null/false بهدوء: التطبيق offline-first
 * والمزامنة لا تكسر التجربة أبداً (حتى قبل نشر الـ backend).
 */
class ApiClient(private val baseUrl: String = BuildConfig.API_BASE_URL) {

    suspend fun fetchProducts(): List<Product>? = withContext(Dispatchers.IO) {
        runCatching {
            val json = getJson("/api/products") ?: return@runCatching null
            val arr = json.getJSONArray("products")
            List(arr.length()) { i -> parseProduct(arr.getJSONObject(i)) }
        }.getOrNull()
    }

    suspend fun fetchShop(): ShopState? = withContext(Dispatchers.IO) {
        runCatching {
            val json = getJson("/api/shop") ?: return@runCatching null
            ShopState(
                name = json.optString("name", "إسبريسو أبو محمود"),
                isOpen = json.optBoolean("isOpen", true),
                message = json.optString("message", ""),
                updatedAt = json.optLong("updatedAt", 0L),
            )
        }.getOrNull()
    }

    /** رفع/تحديث منتج. يرجع المنتج كما أكّده الخادم (مع رابط الصورة) أو null. */
    suspend fun pushProduct(product: Product, pin: String): Product? = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("id", product.id)
                put("name", product.name)
                if (product.price == null) put("price", JSONObject.NULL) else put("price", product.price)
                put("category", product.category)
                put("unit", product.unit)
                put("available", product.available)
                put("updatedAt", product.updatedAt)
                product.imageData?.let {
                    put("imageBase64", Base64.encodeToString(it, Base64.NO_WRAP))
                }
            }
            val json = sendJson("POST", "/api/products", body, pin) ?: return@runCatching null
            parseProduct(json.getJSONObject("product"))
        }.getOrNull()
    }

    suspend fun deleteProduct(id: String, pin: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { sendJson("DELETE", "/api/products/$id", null, pin) != null }
            .getOrDefault(false)
    }

    suspend fun pushShop(shop: ShopState, pin: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("name", shop.name)
                put("isOpen", shop.isOpen)
                put("message", shop.message)
                put("updatedAt", shop.updatedAt)
            }
            sendJson("PUT", "/api/shop", body, pin) != null
        }.getOrDefault(false)
    }

    private fun parseProduct(json: JSONObject): Product {
        val imagePath = if (json.isNull("imageUrl")) null else json.optString("imageUrl").ifEmpty { null }
        return Product(
            id = json.getString("id"),
            name = json.optString("name"),
            price = if (json.isNull("price")) null else json.optDouble("price"),
            category = json.optString("category", "أخرى"),
            unit = json.optString("unit", "قطعة"),
            available = json.optBoolean("available", true),
            imageUrl = imagePath?.let { if (it.startsWith("http")) it else baseUrl + it },
            imageData = null,
            updatedAt = json.optLong("updatedAt", 0L),
            dirty = false,
            deleted = false,
            isDemo = false,
        )
    }

    private fun getJson(path: String): JSONObject? {
        val conn = open(path, "GET", null)
        return try {
            if (conn.responseCode !in 200..299) return null
            JSONObject(conn.inputStream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }

    private fun sendJson(method: String, path: String, body: JSONObject?, pin: String): JSONObject? {
        val conn = open(path, method, pin)
        return try {
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            }
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().readText()
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun open(path: String, method: String, pin: String?): HttpURLConnection {
        val conn = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.setRequestProperty("Accept", "application/json")
        if (pin != null) conn.setRequestProperty("X-Admin-Pin", pin)
        return conn
    }
}
