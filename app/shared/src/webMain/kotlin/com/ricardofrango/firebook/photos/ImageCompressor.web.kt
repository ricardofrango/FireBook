package com.ricardofrango.firebook.photos

import js.array.jsArrayOf
import js.typedarrays.Int8Array
import js.typedarrays.toByteArray
import js.typedarrays.toUint8Array
import kotlinx.coroutines.CancellationException
import kotlin.js.JsAny
import web.blob.Blob
import web.blob.arrayBuffer
import web.canvas.ImageEncodeOptions
import web.canvas.ID
import web.canvas.ImageSmoothingQuality
import web.canvas.OffscreenCanvas
import web.canvas.OffscreenCanvasRenderingContext2D
import web.canvas.convertToBlob
import web.canvas.high
import web.images.ImageBitmapOptions
import web.images.createImageBitmap

actual fun createImageCompressor(): ImageCompressor = WebImageCompressor

/**
 * Makes a photo smaller in the browser: it is decoded (turned upright by its EXIF orientation), drawn at most
 * [PhotoCompression.MAX_EDGE_PX] pixels on its longer side over a white background (a PNG or WebP with transparency
 * would otherwise turn black), and encoded as JPEG from the highest of [PhotoCompression.QUALITIES] that fits.
 *
 * Returns null when it cannot (an unreadable image, no `OffscreenCanvas` in an old browser, or nothing fits), so the
 * photo is uploaded as it is, as before. It runs where the app runs, so it adds no work for the server.
 */
internal object WebImageCompressor : ImageCompressor {

    override suspend fun compress(image: ByteArray, maxBytes: Int): ByteArray? {
        return try {
            val bitmap = createImageBitmap(Blob(jsArrayOf<JsAny>(image.toUint8Array())), uprightOptions())
            try {
                val (width, height) = fitInside(bitmap.width, bitmap.height, PhotoCompression.MAX_EDGE_PX)
                val canvas = OffscreenCanvas(width.toDouble(), height.toDouble())
                val context = canvas.getContext(OffscreenCanvasRenderingContext2D.ID) ?: return null
                context.fillStyle = WHITE
                context.fillRect(0.0, 0.0, width.toDouble(), height.toDouble())
                context.imageSmoothingQuality = ImageSmoothingQuality.high
                context.drawImage(bitmap, 0.0, 0.0, width.toDouble(), height.toDouble())

                fitQuality(maxBytes, PhotoCompression.QUALITIES) { quality ->
                    val encoded = canvas.convertToBlob(jpegOptions(quality / 100.0))
                    // Some browsers ignore a type they cannot encode and return PNG, which is far larger: not a JPEG
                    if (encoded.type != JPEG) null else Int8Array(encoded.arrayBuffer()).toByteArray()
                }
            } finally {
                bitmap.close()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private const val JPEG = "image/jpeg"
    private val WHITE = "#ffffff".toJsString()
}

// The options objects have no generated constructors here, so they are made in JavaScript (one expression each)
private fun uprightOptions(): ImageBitmapOptions = js("({ imageOrientation: 'from-image' })")

private fun jpegOptions(quality: Double): ImageEncodeOptions = js("({ type: 'image/jpeg', quality: quality })")
