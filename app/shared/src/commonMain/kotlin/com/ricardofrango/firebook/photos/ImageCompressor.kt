package com.ricardofrango.firebook.photos

/**
 * Makes a photo smaller before it is uploaded. Returns the smaller image, or null when it cannot be made to fit
 * [maxBytes] or the platform cannot compress it.
 */
interface ImageCompressor {
    fun compress(image: ByteArray, maxBytes: Int): ByteArray?
}

/** For platforms without compression: a large photo is sent as it is, or refused by its size. */
object NoImageCompression : ImageCompressor {
    override fun compress(image: ByteArray, maxBytes: Int): ByteArray? = null
}

/** The compressor for this platform. Android re-encodes photos as JPEG; iOS and the web do not compress yet. */
expect fun createImageCompressor(): ImageCompressor

/** The numbers the compressors use. Photos over [TARGET_BYTES] are made smaller; the server still accepts up to 10 MB. */
object PhotoCompression {
    const val TARGET_BYTES = 2 * 1024 * 1024
    const val MAX_EDGE_PX = 2048
    val QUALITIES = listOf(90, 80, 70, 60, 50)
}

/**
 * The first encoding, tried from the highest quality down, that fits [maxBytes]; null when none does, or when the
 * platform cannot encode at some quality. Kept apart from the platform code so the choice can be tested.
 */
fun fitQuality(maxBytes: Int, qualities: List<Int>, encode: (quality: Int) -> ByteArray?): ByteArray? {
    for (quality in qualities) {
        val encoded = encode(quality) ?: return null
        if (encoded.size <= maxBytes) return encoded
    }
    return null
}
