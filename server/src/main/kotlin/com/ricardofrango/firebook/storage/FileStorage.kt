package com.ricardofrango.firebook.storage

import com.ricardofrango.firebook.config.StorageConfig

/** A stored file's content and type. */
class StoredFile(val bytes: ByteArray, val contentType: String)

/** The storage could not be reached or refused the operation. */
class StorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Where photos and files are kept: an S3-compatible bucket in stg and prod (a Railway bucket), a folder locally.
 * Keys are paths such as `extinguishers/<id>/equipment/<photo id>.jpg`. Files are never public: the server reads
 * them and sends them to signed-in users.
 */
interface FileStorage {
    /** @throws StorageException */
    fun put(key: String, bytes: ByteArray, contentType: String)

    /** The file, or null if there is none with [key]. @throws StorageException */
    fun get(key: String): StoredFile?

    /** Removes the file; nothing happens if there is none. @throws StorageException */
    fun delete(key: String)

    companion object {
        fun from(config: StorageConfig): FileStorage = when (config) {
            is StorageConfig.Local -> LocalFileStorage(java.nio.file.Path.of(config.dir))
            is StorageConfig.S3 -> S3FileStorage(config)
        }
    }
}
