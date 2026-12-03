package com.ricardofrango.firebook.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

actual fun createImageCompressor(): ImageCompressor = AndroidImageCompressor

/**
 * Scales the photo so its longer side is at most [PhotoCompression.MAX_EDGE_PX], then re-encodes it as JPEG at the
 * highest quality that fits. The image is decoded in memory only; nothing is written to storage.
 */
private object AndroidImageCompressor : ImageCompressor {
    override fun compress(image: ByteArray, maxBytes: Int): ByteArray? {
        val decoded = BitmapFactory.decodeByteArray(image, 0, image.size) ?: return null
        val scaled = decoded.scaledToLongEdge(PhotoCompression.MAX_EDGE_PX)
        return try {
            fitQuality(maxBytes, PhotoCompression.QUALITIES) { quality ->
                ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    out.toByteArray()
                }
            }
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    private fun Bitmap.scaledToLongEdge(maxEdge: Int): Bitmap {
        val longEdge = maxOf(width, height)
        if (longEdge <= maxEdge) return this
        val factor = maxEdge.toFloat() / longEdge
        return Bitmap.createScaledBitmap(this, (width * factor).toInt().coerceAtLeast(1), (height * factor).toInt().coerceAtLeast(1), true)
    }
}
