package com.ricardofrango.firebook.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

actual fun createImageCompressor(): ImageCompressor = AndroidImageCompressor

/**
 * Makes the photo upright and no larger than [PhotoCompression.MAX_EDGE_PX] on its longer side, then re-encodes it as
 * JPEG at the highest quality that fits. The photo is decoded already scaled down, so a large camera photo never
 * exists at full size in memory. Nothing is written to storage.
 */
private object AndroidImageCompressor : ImageCompressor {
    override suspend fun compress(image: ByteArray, maxBytes: Int): ByteArray? {
        val decoded = decodeScaledDown(image) ?: return null
        val oriented = decoded.withExifOrientation(image)
        val scaled = oriented.scaledToLongEdge(PhotoCompression.MAX_EDGE_PX)
        return try {
            fitQuality(maxBytes, PhotoCompression.QUALITIES) { quality ->
                ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    out.toByteArray()
                }
            }
        } finally {
            if (scaled !== oriented) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()
        }
    }

    /** Decodes with a sample size that keeps the longer side at least [PhotoCompression.MAX_EDGE_PX]; null when it is not an image. */
    private fun decodeScaledDown(image: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(image, 0, image.size, bounds)
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0) return null
        var sampleSize = 1
        while (longEdge / (sampleSize * 2) >= PhotoCompression.MAX_EDGE_PX) sampleSize *= 2
        return BitmapFactory.decodeByteArray(image, 0, image.size, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    /** Camera photos are stored sideways with an EXIF orientation tag; BitmapFactory ignores it, so it is applied here. */
    private fun Bitmap.withExifOrientation(image: ByteArray): Bitmap {
        val orientation = ExifInterface(ByteArrayInputStream(image))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return this
        }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    private fun Bitmap.scaledToLongEdge(maxEdge: Int): Bitmap {
        val longEdge = maxOf(width, height)
        if (longEdge <= maxEdge) return this
        val factor = maxEdge.toFloat() / longEdge
        return Bitmap.createScaledBitmap(this, (width * factor).toInt().coerceAtLeast(1), (height * factor).toInt().coerceAtLeast(1), true)
    }
}
