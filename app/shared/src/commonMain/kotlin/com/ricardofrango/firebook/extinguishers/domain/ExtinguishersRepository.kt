package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.PhotoKind

/** The values of a form after the use case checked and converted them. */
data class ExtinguisherValues(
    val draft: ExtinguisherDraft,
    val capacity: Double?,
    val pressureBar: Double?,
    val tareKg: Double?,
    val nominalChargeKg: Double?,
    val expectedWeightKg: Double?,
    val manufacturedOn: CalendarDate?,
    val inServiceOn: CalendarDate?,
    val lastHydraulicTestOn: CalendarDate?,
    val lastChargeOn: CalendarDate?,
)

/** Extinguishers on the server. Values are already checked by the use cases. */
interface ExtinguishersRepository {
    suspend fun list(installationId: String, query: String, filter: ExtinguisherFilter): LoadResult<List<ExtinguisherSummary>>

    suspend fun extinguisher(id: String): LoadResult<Extinguisher>

    /** Registers an extinguisher in [installationId] when [id] is null, otherwise replaces extinguisher [id]. */
    suspend fun save(installationId: String, id: String?, values: ExtinguisherValues): ExtinguisherSaveResult

    suspend fun remove(id: String, reason: String?): StatusChangeResult

    suspend fun reactivate(id: String): StatusChangeResult

    suspend fun scrap(id: String, reason: String): StatusChangeResult

    suspend fun replace(id: String, replacementId: String): StatusChangeResult

    suspend fun transfer(id: String, installationId: String): StatusChangeResult

    /** Active installations whose name, or customer's name or number, contains [query]. */
    suspend fun searchInstallations(query: String): LoadResult<List<InstallationOption>>

    /** The image of the current [kind] photo. */
    suspend fun photo(extinguisherId: String, kind: PhotoKind): LoadResult<ByteArray>

    /** Adds or replaces the [kind] photo; [onProgress] gets the share sent, from 0 to 1. */
    suspend fun uploadPhoto(extinguisherId: String, kind: PhotoKind, image: ByteArray, onProgress: (Float) -> Unit): PhotoChangeResult

    /** Deletes the current [kind] photo; the server keeps it in the history. */
    suspend fun deletePhoto(extinguisherId: String, kind: PhotoKind): PhotoChangeResult
}
