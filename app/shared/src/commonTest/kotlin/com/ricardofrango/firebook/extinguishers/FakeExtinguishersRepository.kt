package com.ricardofrango.firebook.extinguishers

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.testAudit
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.domain.PhotoChangeResult
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRef
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSaveResult
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherValues
import com.ricardofrango.firebook.extinguishers.domain.ExtinguishersRepository
import com.ricardofrango.firebook.extinguishers.domain.InstallationOption
import com.ricardofrango.firebook.extinguishers.domain.InstallationRef
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import kotlin.time.Instant

val testInstallationRef = InstallationRef("i1", "Armazém A", "c1", "Armazéns Silva")

fun testExtinguisher(id: String = "e1", number: String = "07", status: ExtinguisherStatus = ExtinguisherStatus.ACTIVE) = Extinguisher(
    id = id, installation = testInstallationRef, number = number, registryNumber = null, serialNumber = "SN-$id", brand = "Sintex",
    agent = ExtinguisherAgent.POWDER_ABC, agentDescription = null, capacity = 6.0, capacityUnit = CapacityUnit.KG,
    pressureBar = null, tareKg = 9.8, nominalChargeKg = null, expectedWeightKg = null,
    manufacturedOn = CalendarDate(2019, 3, 14), inServiceOn = null, lastHydraulicTestOn = CalendarDate(2022, 1, 12), lastChargeOn = null,
    building = "A", block = null, floor = "0", zone = null, locationDetail = "Porta", notes = null,
    status = status, replaces = null, replacedBy = null, lastEvent = null,
    nextHydraulicTest = Due(CalendarDate(2032, 1, 12), DueStatus.OK), nextCharge = Due(null, DueStatus.UNKNOWN), audit = testAudit,
)

fun testSummary(id: String, number: String = id, status: ExtinguisherStatus = ExtinguisherStatus.ACTIVE) = ExtinguisherSummary(
    id = id, number = number, serialNumber = "SN-$id", brand = "Sintex", agent = ExtinguisherAgent.POWDER_ABC, agentDescription = null,
    capacity = 6.0, capacityUnit = CapacityUnit.KG, building = null, block = null, floor = "0", zone = null, locationDetail = null,
    status = status, nextHydraulicTest = Due(null, DueStatus.UNKNOWN), nextCharge = Due(null, DueStatus.UNKNOWN),
)

fun testOption(id: String, name: String) = InstallationOption(id, name, "Padaria Sol Nascente", Address("Avenida Almirante Reis, 45", null, "Lisboa"))

class FakeExtinguishersRepository : ExtinguishersRepository {
    var listResult: LoadResult<List<ExtinguisherSummary>> = LoadResult.Loaded(emptyList())
    var extinguisherResult: LoadResult<Extinguisher> = LoadResult.Loaded(testExtinguisher())
    var saveResult: ExtinguisherSaveResult? = null
    var changeResult: StatusChangeResult? = null
    var installationsResult: LoadResult<List<InstallationOption>> = LoadResult.Loaded(emptyList())
    val lists = mutableListOf<Triple<String, String, ExtinguisherFilter>>()
    val saved = mutableListOf<Pair<String?, ExtinguisherValues>>()
    val changes = mutableListOf<String>()
    val installationSearches = mutableListOf<String>()

    override suspend fun list(installationId: String, query: String, filter: ExtinguisherFilter): LoadResult<List<ExtinguisherSummary>> {
        lists += Triple(installationId, query, filter)
        return listResult
    }

    override suspend fun extinguisher(id: String) = extinguisherResult

    override suspend fun save(installationId: String, id: String?, values: ExtinguisherValues): ExtinguisherSaveResult {
        saved += id to values
        return saveResult ?: ExtinguisherSaveResult.Saved(testExtinguisher(id ?: "new", values.draft.number))
    }

    private fun change(description: String, status: ExtinguisherStatus = ExtinguisherStatus.ACTIVE): StatusChangeResult {
        changes += description
        return changeResult ?: StatusChangeResult.Changed(testExtinguisher(status = status))
    }

    override suspend fun remove(id: String, reason: String?) = change("remove $id $reason", ExtinguisherStatus.REMOVED)
    override suspend fun reactivate(id: String) = change("reactivate $id")
    override suspend fun scrap(id: String, reason: String) = change("scrap $id $reason", ExtinguisherStatus.SCRAPPED)
    override suspend fun replace(id: String, replacementId: String) = change("replace $id $replacementId", ExtinguisherStatus.REPLACED)
        .let { if (it is StatusChangeResult.Changed) StatusChangeResult.Changed(it.extinguisher.copy(replacedBy = ExtinguisherRef(replacementId, "09"))) else it }
    override suspend fun transfer(id: String, installationId: String) = change("transfer $id $installationId")

    override suspend fun searchInstallations(query: String): LoadResult<List<InstallationOption>> {
        installationSearches += query
        return installationsResult
    }

    /** Images by kind; a kind missing here fails to load. */
    val images = mutableMapOf<PhotoKind, ByteArray>()
    var photoChangeResult: PhotoChangeResult? = null
    val photoChanges = mutableListOf<String>()

    override suspend fun photo(extinguisherId: String, kind: PhotoKind): LoadResult<ByteArray> =
        images[kind]?.let { LoadResult.Loaded(it) } ?: LoadResult.NoConnection

    override suspend fun uploadPhoto(extinguisherId: String, kind: PhotoKind, image: ByteArray, onProgress: (Float) -> Unit): PhotoChangeResult {
        photoChanges += "upload $extinguisherId ${kind.id} ${image.size}"
        onProgress(0.5f)
        return photoChangeResult ?: PhotoChangeResult.Changed(testExtinguisher(id = extinguisherId).copy(photos = listOf(testPhoto(kind, "p-new"))))
    }

    override suspend fun deletePhoto(extinguisherId: String, kind: PhotoKind): PhotoChangeResult {
        photoChanges += "delete $extinguisherId ${kind.id}"
        return photoChangeResult ?: PhotoChangeResult.Changed(testExtinguisher(id = extinguisherId))
    }
}

fun testPhoto(kind: PhotoKind, id: String) = ExtinguisherPhoto(kind, id, Instant.parse("2026-09-14T10:00:00Z"), UserRef("u1", "Ana Mendes"))

/** The first bytes of a JPEG, which is all the checks look at. */
val testJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
