package com.ricardofrango.firebook.extinguishers

/** What a photo may be, checked by the apps before sending and by the server on receipt. */
object PhotoRules {
    /** 10 MB: a phone photo, without letting uploads fill the bucket. */
    const val MAX_BYTES = 10 * 1024 * 1024
}

/** Image formats accepted for photos, recognised by their first bytes rather than by a file name or a declared type. */
enum class ImageType(val contentType: String, val extension: String) {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    companion object {
        fun of(bytes: ByteArray): ImageType? = when {
            bytes.startsWith(0xFF, 0xD8, 0xFF) -> JPEG
            bytes.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> PNG
            // "RIFF", 4 bytes of size, "WEBP"
            bytes.size >= 12 && bytes.startsWith(0x52, 0x49, 0x46, 0x46) && bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> WEBP
            else -> null
        }

        private fun ByteArray.startsWith(vararg prefix: Int) = size >= prefix.size && prefix.indices.all { this[it] == prefix[it].toByte() }
    }
}
