package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** A photo of an extinguisher; its image is in the file storage under [storageKey]. */
data class Photo(
    val id: UUID,
    val extinguisherId: UUID,
    val kind: PhotoKind,
    val storageKey: String,
    val contentType: String,
    val sizeBytes: Long,
    val uploadedAt: Instant,
    val uploadedBy: UUID,
)

interface PhotoRepository {
    /** The current photos of [extinguisherId] (not replaced or deleted). */
    fun current(extinguisherId: UUID): List<Photo>

    /** Saves [photo] as the current one of its kind; the previous one, if any, becomes history. */
    fun add(photo: Photo, at: Instant, by: UUID)

    /** Makes the current photo of [kind] history. Returns false if there was none. */
    fun remove(extinguisherId: UUID, kind: PhotoKind, at: Instant, by: UUID): Boolean
}

/** Image formats accepted for photos, recognised by their first bytes rather than by what the client says. */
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

sealed interface PhotoResult {
    data class Saved(val photo: Photo) : PhotoResult
    data object NotFound : PhotoResult
    data object TooLarge : PhotoResult
    data object UnsupportedType : PhotoResult
    data object StorageUnavailable : PhotoResult
}

/**
 * Adds or replaces the [PhotoKind] photo of an extinguisher. The image goes to the file storage first; if saving its
 * record then fails, the image is removed again so no orphan files are left.
 */
class UploadPhotoUseCase(
    private val extinguishers: ExtinguisherRepository,
    private val photos: PhotoRepository,
    private val storage: FileStorage,
    private val clock: Clock,
) {
    operator fun invoke(actorId: UUID, extinguisherId: UUID, kind: PhotoKind, bytes: ByteArray): PhotoResult {
        extinguishers.findById(extinguisherId) ?: return PhotoResult.NotFound
        if (bytes.size > MAX_BYTES) return PhotoResult.TooLarge
        val type = ImageType.of(bytes) ?: return PhotoResult.UnsupportedType
        val id = UUID.randomUUID()
        val now = clock.instant()
        val photo = Photo(id, extinguisherId, kind, "extinguishers/$extinguisherId/${kind.id}/$id.${type.extension}", type.contentType, bytes.size.toLong(), now, actorId)
        try {
            storage.put(photo.storageKey, bytes, photo.contentType)
        } catch (e: StorageException) {
            return PhotoResult.StorageUnavailable
        }
        try {
            photos.add(photo, now, actorId)
        } catch (e: Exception) {
            runCatching { storage.delete(photo.storageKey) }
            throw e
        }
        return PhotoResult.Saved(photo)
    }

    companion object {
        /** 10 MB: a phone photo, without letting uploads fill the bucket. */
        const val MAX_BYTES = 10 * 1024 * 1024
    }
}

/** The current [PhotoKind] photo's image; null when there is none. @throws StorageException */
class GetPhotoUseCase(private val photos: PhotoRepository, private val storage: FileStorage) {
    operator fun invoke(extinguisherId: UUID, kind: PhotoKind): Pair<Photo, StoredFile>? {
        val photo = photos.current(extinguisherId).firstOrNull { it.kind == kind } ?: return null
        val file = storage.get(photo.storageKey) ?: return null
        return photo to file
    }
}

/** Deletes the current [PhotoKind] photo. It stays in the history, and its image in the storage. */
class DeletePhotoUseCase(private val photos: PhotoRepository, private val clock: Clock) {
    operator fun invoke(actorId: UUID, extinguisherId: UUID, kind: PhotoKind): Boolean = photos.remove(extinguisherId, kind, clock.instant(), actorId)
}
