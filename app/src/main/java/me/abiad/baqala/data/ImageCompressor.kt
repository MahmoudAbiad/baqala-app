package me.abiad.baqala.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * ضغط صور المنتجات على الجهاز قبل الحفظ/الرفع:
 * أقصى بعد 800px وJPEG بجودة تنازلية حتى نصل لهدف <60KB تقريباً.
 * هذا ما يجعل تخزين الصور BLOB في D1 عملياً ومجانياً.
 */
object ImageCompressor {
    private const val MAX_DIMENSION = 800
    private const val TARGET_BYTES = 60_000

    fun fromUri(context: Context, uri: Uri): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val sample = sampleSize(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        compress(bitmap)
    }.getOrNull()

    fun fromBitmap(bitmap: Bitmap): ByteArray? = runCatching { compress(bitmap) }.getOrNull()

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) > MAX_DIMENSION * 2) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }

    private fun compress(source: Bitmap): ByteArray {
        val scale = MAX_DIMENSION.toFloat() / max(source.width, source.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else source

        var quality = 80
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 12
        } while (bytes.size > TARGET_BYTES && quality >= 32)
        return bytes
    }
}
