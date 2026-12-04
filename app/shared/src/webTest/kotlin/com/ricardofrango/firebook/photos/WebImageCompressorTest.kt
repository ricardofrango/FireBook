package com.ricardofrango.firebook.photos

import js.array.jsArrayOf
import js.typedarrays.Int8Array
import js.typedarrays.toByteArray
import js.typedarrays.toUint8Array
import kotlinx.coroutines.test.runTest
import kotlin.js.JsAny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import web.blob.Blob
import web.blob.arrayBuffer
import web.canvas.ImageEncodeOptions
import web.canvas.OffscreenCanvas
import web.canvas.convertToBlob
import web.images.createImageBitmap

/** Runs in a real browser (Karma with headless Chrome): decoding and encoding images needs the browser's own APIs. */
class WebImageCompressorTest {

    @Test
    fun compress_shrinksALargePhoto_toFitTheLimitAndTheLongestEdge() = runTest {
        val photo = jpegWithNoise(width = 3000, height = 2000)
        assertTrue(photo.size > PhotoCompression.TARGET_BYTES, "the test photo must be over the limit, was ${photo.size}")

        val compressed = assertNotNull(WebImageCompressor.compress(photo, PhotoCompression.TARGET_BYTES))

        assertTrue(compressed.size <= PhotoCompression.TARGET_BYTES, "still ${compressed.size} bytes")
        assertTrue(compressed[0] == 0xFF.toByte() && compressed[1] == 0xD8.toByte(), "not a JPEG")
        val (width, height) = decodedSize(compressed)
        assertEquals(PhotoCompression.MAX_EDGE_PX, width)
        // 3:2 proportions kept (1365.33 rounds to 1365)
        assertEquals(1365, height)
    }

    @Test
    fun compress_returnsNull_forBytesThatAreNotAnImage() = runTest {
        assertNull(WebImageCompressor.compress(ByteArray(100) { 1 }, PhotoCompression.TARGET_BYTES))
    }

    @Test
    fun compress_returnsNull_whenNoQualityFits() = runTest {
        val photo = jpegWithNoise(width = 1200, height = 800)

        assertNull(WebImageCompressor.compress(photo, maxBytes = 1000))
    }

    /**
     * A JPEG of a gradient with a band of random pixels across the middle. The noise makes it large (several MB at full
     * quality) and the gradient keeps it compressible, so a 2 MB version exists.
     */
    private suspend fun jpegWithNoise(width: Int, height: Int): ByteArray {
        val canvas = OffscreenCanvas(width.toDouble(), height.toDouble())
        paintGradientWithNoise(canvas)
        val blob = canvas.convertToBlob(jpegOptions(1.0))
        return Int8Array(blob.arrayBuffer()).toByteArray()
    }

    private suspend fun decodedSize(jpeg: ByteArray): Pair<Int, Int> {
        val bitmap = createImageBitmap(Blob(jsArrayOf<JsAny>(jpeg.toUint8Array())))
        try {
            return bitmap.width to bitmap.height
        } finally {
            bitmap.close()
        }
    }
}

// One JavaScript call, because painting that many pixels one call at a time from Kotlin is far too slow
private fun paintGradientWithNoise(canvas: OffscreenCanvas): JsAny? = js(
    """(() => {
        const c = canvas.getContext('2d');
        const w = canvas.width, h = canvas.height;
        const g = c.createLinearGradient(0, 0, w, h);
        g.addColorStop(0, '#335'); g.addColorStop(1, '#ec8');
        c.fillStyle = g; c.fillRect(0, 0, w, h);
        const top = Math.floor(h * 0.35);
        const band = c.getImageData(0, top, w, Math.floor(h * 0.3));
        const d = band.data; let s = 12345;
        for (let i = 0; i < d.length; i += 4) {
            s = (s * 1103515245 + 12345) & 0x7fffffff;
            d[i] = s & 255; d[i + 1] = (s >> 8) & 255; d[i + 2] = (s >> 16) & 255; d[i + 3] = 255;
        }
        c.putImageData(band, 0, top);
        return null;
    })()""",
)

private fun jpegOptions(quality: Double): ImageEncodeOptions = js("({ type: 'image/jpeg', quality: quality })")
