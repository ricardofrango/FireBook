package com.ricardofrango.firebook.extinguishers.data

import com.ricardofrango.firebook.auth.data.UsersTable
import com.ricardofrango.firebook.database.toUtc
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.Photo
import com.ricardofrango.firebook.extinguishers.domain.PhotoRepository
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID

/** Exposed mapping of `extinguisher_photos` (V7__extinguisher_photos.sql). */
object ExtinguisherPhotosTable : Table("extinguisher_photos") {
    val id = javaUUID("id")
    val extinguisherId = javaUUID("extinguisher_id").references(ExtinguishersTable.id)
    val kind = text("kind")
    val storageKey = text("storage_key")
    val contentType = text("content_type")
    val sizeBytes = long("size_bytes")
    val uploadedAt = timestampWithTimeZone("uploaded_at")
    val uploadedBy = javaUUID("uploaded_by").references(UsersTable.id)
    val removedAt = timestampWithTimeZone("removed_at").nullable()
    val removedBy = javaUUID("removed_by").references(UsersTable.id).nullable()

    override val primaryKey = PrimaryKey(id)
}

class PostgresPhotoRepository(private val database: Database) : PhotoRepository {

    override fun current(extinguisherId: UUID): List<Photo> = transaction(database) {
        ExtinguisherPhotosTable.selectAll()
            .where { (ExtinguisherPhotosTable.extinguisherId eq extinguisherId) and ExtinguisherPhotosTable.removedAt.isNull() }
            .map { it.toPhoto() }
    }

    override fun add(photo: Photo, at: Instant, by: UUID) {
        transaction(database) {
            markRemoved(photo.extinguisherId, photo.kind, at, by)
            ExtinguisherPhotosTable.insert {
                it[id] = photo.id
                it[extinguisherId] = photo.extinguisherId
                it[kind] = photo.kind.id
                it[storageKey] = photo.storageKey
                it[contentType] = photo.contentType
                it[sizeBytes] = photo.sizeBytes
                it[uploadedAt] = photo.uploadedAt.toUtc()
                it[uploadedBy] = photo.uploadedBy
            }
        }
    }

    override fun remove(extinguisherId: UUID, kind: PhotoKind, at: Instant, by: UUID): Boolean =
        transaction(database) { markRemoved(extinguisherId, kind, at, by) > 0 }

    private fun markRemoved(extinguisherId: UUID, kind: PhotoKind, at: Instant, by: UUID): Int =
        ExtinguisherPhotosTable.update({
            (ExtinguisherPhotosTable.extinguisherId eq extinguisherId) and (ExtinguisherPhotosTable.kind eq kind.id) and ExtinguisherPhotosTable.removedAt.isNull()
        }) {
            it[removedAt] = at.toUtc()
            it[removedBy] = by
        }

    private fun ResultRow.toPhoto() = Photo(
        id = this[ExtinguisherPhotosTable.id],
        extinguisherId = this[ExtinguisherPhotosTable.extinguisherId],
        kind = PhotoKind.fromId(this[ExtinguisherPhotosTable.kind]) ?: error("Unknown photo kind"),
        storageKey = this[ExtinguisherPhotosTable.storageKey],
        contentType = this[ExtinguisherPhotosTable.contentType],
        sizeBytes = this[ExtinguisherPhotosTable.sizeBytes],
        uploadedAt = this[ExtinguisherPhotosTable.uploadedAt].toInstant(),
        uploadedBy = this[ExtinguisherPhotosTable.uploadedBy],
    )
}
