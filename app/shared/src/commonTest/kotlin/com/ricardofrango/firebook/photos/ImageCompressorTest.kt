package com.ricardofrango.firebook.photos

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageCompressorTest {

    private val qualities = listOf(90, 80, 70, 60, 50)

    @Test
    fun fitQuality_picksTheHighestQualityThatFits() {
        val tried = mutableListOf<Int>()
        // Size grows with quality (180 bytes at 90 down to 100 at 50); only quality 50 fits in 100
        val result = fitQuality(100, qualities) { quality ->
            tried += quality
            ByteArray(quality * 2)
        }

        assertEquals(listOf(90, 80, 70, 60, 50), tried)
        assertEquals(100, result?.size)
    }

    @Test
    fun fitQuality_stopsAtTheFirstQualityThatFits() {
        val tried = mutableListOf<Int>()
        val result = fitQuality(300, qualities) { quality ->
            tried += quality
            ByteArray(if (quality >= 80) 400 else 300)
        }

        assertEquals(listOf(90, 80, 70), tried)
        assertEquals(300, result?.size)
    }

    @Test
    fun fitQuality_returnsNull_whenNoQualityFits() {
        assertNull(fitQuality(10, qualities) { ByteArray(11) })
    }

    @Test
    fun noImageCompression_compressesNothing() {
        assertNull(NoImageCompression.compress(ByteArray(3), 2))
    }
}
