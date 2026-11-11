package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.extinguishers.ImageType
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class InMemoryFileStorage : FileStorage {
    val files = mutableMapOf<String, StoredFile>()
    var failing = false

    override fun put(key: String, bytes: ByteArray, contentType: String) {
        if (failing) throw StorageException("down")
        files[key] = StoredFile(bytes, contentType)
    }

    override fun get(key: String) = files[key]
    override fun delete(key: String) {
        files.remove(key)
    }
}

class InMemoryPhotoRepository : PhotoRepository {
    val all = mutableListOf<Pair<Photo, Instant?>>()
    override fun current(extinguisherId: UUID) = all.filter { it.first.extinguisherId == extinguisherId && it.second == null }.map { it.first }
    override fun add(photo: Photo, at: Instant, by: UUID) {
        remove(photo.extinguisherId, photo.kind, at, by)
        all += photo to null
    }
    override fun remove(extinguisherId: UUID, kind: PhotoKind, at: Instant, by: UUID): Boolean {
        val index = all.indexOfFirst { it.first.extinguisherId == extinguisherId && it.first.kind == kind && it.second == null }
        if (index < 0) return false
        all[index] = all[index].first to at
        return true
    }
}

val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0)

class PhotoUseCasesTest {
    private val clock = MutableClock()
    private val extinguishers = InMemoryExtinguisherRepository()
    private val photos = InMemoryPhotoRepository()
    private val storage = InMemoryFileStorage()
    private val upload = UploadPhotoUseCase(extinguishers, photos, storage, clock)
    private val actor = UUID.randomUUID()
    private val extinguisher = testExtinguisherIn(extinguishers)

    @Test
    fun imageTypes_areRecognisedByTheirFirstBytes() {
        assertEquals(ImageType.JPEG, ImageType.of(JPEG))
        assertEquals(ImageType.PNG, ImageType.of(PNG))
        assertEquals(ImageType.WEBP, ImageType.of("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".encodeToByteArray()))
        assertNull(ImageType.of("GIF89a".encodeToByteArray()))
        assertNull(ImageType.of(byteArrayOf()))
    }

    @Test
    fun upload_storesTheImage_andReplacesTheCurrentOne() {
        val first = assertIs<PhotoResult.Saved>(upload(actor, extinguisher, PhotoKind.EQUIPMENT, JPEG)).photo
        assertEquals("image/jpeg", first.contentType)
        assertEquals("extinguishers/$extinguisher/equipment/${first.id}.jpg", first.storageKey)
        assertContentEquals(JPEG, storage.files.getValue(first.storageKey).bytes)

        val second = assertIs<PhotoResult.Saved>(upload(actor, extinguisher, PhotoKind.EQUIPMENT, PNG)).photo
        assertEquals(listOf(second), photos.current(extinguisher))
        // The replaced photo stays: history and image
        assertEquals(2, photos.all.size)
        assertTrue(first.storageKey in storage.files)

        val (photo, file) = assertNotNull(GetPhotoUseCase(photos, storage)(extinguisher, PhotoKind.EQUIPMENT))
        assertEquals(second, photo)
        assertContentEquals(PNG, file.bytes)
        assertNull(GetPhotoUseCase(photos, storage)(extinguisher, PhotoKind.LOCATION))
    }

    @Test
    fun upload_refusesWhatIsNotAPhoto() {
        assertEquals(PhotoResult.UnsupportedType, upload(actor, extinguisher, PhotoKind.EQUIPMENT, "%PDF-1.7".encodeToByteArray()))
        assertEquals(PhotoResult.TooLarge, upload(actor, extinguisher, PhotoKind.EQUIPMENT, JPEG + ByteArray(UploadPhotoUseCase.MAX_BYTES)))
        assertEquals(PhotoResult.NotFound, upload(actor, UUID.randomUUID(), PhotoKind.EQUIPMENT, JPEG))
        storage.failing = true
        assertEquals(PhotoResult.StorageUnavailable, upload(actor, extinguisher, PhotoKind.EQUIPMENT, JPEG))
        assertTrue(photos.all.isEmpty())
    }

    @Test
    fun delete_keepsItInTheHistory() {
        upload(actor, extinguisher, PhotoKind.LOCATION, JPEG)
        val delete = DeletePhotoUseCase(photos, clock)

        assertTrue(delete(actor, extinguisher, PhotoKind.LOCATION))
        assertTrue(photos.current(extinguisher).isEmpty())
        assertEquals(1, photos.all.size)
        assertFalse(delete(actor, extinguisher, PhotoKind.LOCATION))
    }
}

/** Registers an extinguisher straight in [repository] and returns its ID. */
fun testExtinguisherIn(repository: InMemoryExtinguisherRepository): UUID {
    val now = Instant.parse("2026-11-10T10:00:00Z")
    val user = UUID.randomUUID()
    val e = Extinguisher(
        id = UUID.randomUUID(), installationId = UUID.randomUUID(), number = "07", registryNumber = null, serialNumber = null, brand = null,
        agent = com.ricardofrango.firebook.extinguishers.ExtinguisherAgent.CO2, agentDescription = null, capacity = null, capacityUnit = null,
        pressureBar = null, tareKg = null, nominalChargeKg = null, expectedWeightKg = null,
        manufacturedOn = null, inServiceOn = null, lastHydraulicTestOn = null, lastChargeOn = null,
        building = null, block = null, floor = null, zone = null, locationDetail = null, notes = null,
        status = RegistryStatus.ACTIVE, replacesId = null, replacedById = null,
        audit = com.ricardofrango.firebook.customers.domain.AuditInfo(now, user, now, user),
    )
    repository.create(e)
    return e.id
}
