package com.ricardofrango.firebook.storage

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Files in a folder, for local runs (`local-storage/` at the project root, ignored by git). The content type is kept
 * next to each file, in `<file>.type`.
 */
class LocalFileStorage(private val root: Path) : FileStorage {
    private val base = root.toAbsolutePath().normalize()

    override fun put(key: String, bytes: ByteArray, contentType: String) {
        val file = resolve(key)
        try {
            Files.createDirectories(file.parent)
            // Written next to the target and moved, so a reader never sees half a file
            val temp = Files.createTempFile(file.parent, ".upload", null)
            Files.write(temp, bytes)
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            Files.writeString(typeFile(file), contentType)
        } catch (e: IOException) {
            throw StorageException("Could not write $key", e)
        }
    }

    override fun get(key: String): StoredFile? {
        val file = resolve(key)
        if (!Files.exists(file)) return null
        return try {
            StoredFile(Files.readAllBytes(file), Files.readString(typeFile(file)).trim())
        } catch (e: IOException) {
            throw StorageException("Could not read $key", e)
        }
    }

    override fun delete(key: String) {
        val file = resolve(key)
        try {
            Files.deleteIfExists(file)
            Files.deleteIfExists(typeFile(file))
        } catch (e: IOException) {
            throw StorageException("Could not delete $key", e)
        }
    }

    /** The file of [key], refusing keys that would leave the folder ("../"). */
    private fun resolve(key: String): Path {
        val file = base.resolve(key).normalize()
        require(file.startsWith(base) && file != base) { "Invalid storage key" }
        return file
    }

    private fun typeFile(file: Path): Path = file.resolveSibling(file.fileName.toString() + ".type")
}
