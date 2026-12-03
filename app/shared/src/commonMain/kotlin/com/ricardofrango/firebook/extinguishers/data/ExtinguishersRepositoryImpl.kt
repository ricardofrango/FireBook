package com.ricardofrango.firebook.extinguishers.data

import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.api.InstallationOptionResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherEventDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRefDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherSummaryResponse
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.extinguishers.api.ReplaceRequest
import com.ricardofrango.firebook.extinguishers.api.StatusReasonRequest
import com.ricardofrango.firebook.extinguishers.api.TransferRequest
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.ImageType
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.domain.PhotoChangeResult
import com.ricardofrango.firebook.extinguishers.domain.PhotoError
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherEvent
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherField
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRef
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSaveResult
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherValues
import com.ricardofrango.firebook.extinguishers.domain.ExtinguishersRepository
import com.ricardofrango.firebook.extinguishers.domain.FieldError
import com.ricardofrango.firebook.extinguishers.domain.InstallationOption
import com.ricardofrango.firebook.extinguishers.domain.InstallationRef
import com.ricardofrango.firebook.extinguishers.domain.SaveFailure
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.plugins.onUpload
import io.ktor.client.plugins.timeout
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.time.Instant

/** [ExtinguishersRepository] backed by the server's extinguisher endpoints and `GET /installations?query=`. */
class ExtinguishersRepositoryImpl(private val client: HttpClient) : ExtinguishersRepository {

    override suspend fun list(installationId: String, query: String, filter: ExtinguisherFilter): LoadResult<List<ExtinguisherSummary>> =
        load<List<ExtinguisherSummaryResponse>, List<ExtinguisherSummary>>({
            client.get("installations/$installationId/extinguishers") {
                if (query.isNotEmpty()) parameter("query", query)
                if (filter != ExtinguisherFilter.ALL) parameter("filter", filter.id)
            }
        }) { list -> list.map { it.toDomain() } }

    override suspend fun extinguisher(id: String): LoadResult<Extinguisher> =
        load<ExtinguisherResponse, Extinguisher>({ client.get("extinguishers/$id") }) { it.toDomain() }

    override suspend fun save(installationId: String, id: String?, values: ExtinguisherValues): ExtinguisherSaveResult {
        val request = values.toRequest()
        val response = sendOrNull {
            if (id == null) client.post("installations/$installationId/extinguishers") { json(request) } else client.put("extinguishers/$id") { json(request) }
        } ?: return ExtinguisherSaveResult.Failed(SaveFailure.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK || response.status == HttpStatusCode.Created) {
            return response.bodyOrNull<ExtinguisherResponse>()?.let { ExtinguisherSaveResult.Saved(it.toDomain()) }
                ?: ExtinguisherSaveResult.Failed(SaveFailure.UNEXPECTED)
        }
        fun invalid(field: ExtinguisherField, error: FieldError) = ExtinguisherSaveResult.Invalid(mapOf(field to error))
        return when (response.bodyOrNull<ErrorResponse>()?.code) {
            ErrorCodes.INVALID_EXTINGUISHER_NUMBER -> invalid(ExtinguisherField.NUMBER, FieldError.REQUIRED)
            ErrorCodes.EXTINGUISHER_NUMBER_IN_USE -> invalid(ExtinguisherField.NUMBER, FieldError.IN_USE)
            ErrorCodes.SERIAL_NUMBER_IN_USE -> invalid(ExtinguisherField.SERIAL_NUMBER, FieldError.IN_USE)
            ErrorCodes.MISSING_AGENT_DESCRIPTION -> invalid(ExtinguisherField.AGENT_DESCRIPTION, FieldError.REQUIRED)
            ErrorCodes.TEXT_TOO_LONG -> ExtinguisherSaveResult.Failed(SaveFailure.TEXT_TOO_LONG)
            ErrorCodes.NOT_FOUND -> ExtinguisherSaveResult.Failed(SaveFailure.NOT_FOUND)
            // The form checks measures and dates first; the server refusing them means the app and server disagree
            else -> ExtinguisherSaveResult.Failed(SaveFailure.UNEXPECTED)
        }
    }

    override suspend fun remove(id: String, reason: String?) = change { client.post("extinguishers/$id/remove") { json(StatusReasonRequest(reason)) } }

    override suspend fun reactivate(id: String) = change { client.post("extinguishers/$id/reactivate") }

    override suspend fun scrap(id: String, reason: String) = change { client.post("extinguishers/$id/scrap") { json(StatusReasonRequest(reason)) } }

    override suspend fun replace(id: String, replacementId: String) =
        change { client.post("extinguishers/$id/replace") { json(ReplaceRequest(replacementId)) } }

    override suspend fun transfer(id: String, installationId: String) =
        change { client.post("extinguishers/$id/transfer") { json(TransferRequest(installationId)) } }

    override suspend fun searchInstallations(query: String): LoadResult<List<InstallationOption>> =
        load<List<InstallationOptionResponse>, List<InstallationOption>>({ client.get("installations") { parameter("query", query) } }) { list ->
            list.map { InstallationOption(it.id, it.name, it.customerName, Address(it.address.street, it.address.postalCode, it.address.city, it.address.municipality, it.address.district)) }
        }

    override suspend fun photo(extinguisherId: String, kind: PhotoKind): LoadResult<ByteArray> {
        val response = sendOrNull { client.get("extinguishers/$extinguisherId/photos/${kind.id}") } ?: return LoadResult.NoConnection
        return when (response.status) {
            // Reading the image can still fail with the connection (see sendOrNull)
            HttpStatusCode.OK -> response.bodyOrNull<ByteArray>()?.let { LoadResult.Loaded(it) } ?: LoadResult.NoConnection
            HttpStatusCode.NotFound -> LoadResult.NotFound
            else -> LoadResult.UnexpectedError
        }
    }

    override suspend fun uploadPhoto(extinguisherId: String, kind: PhotoKind, image: ByteArray, onProgress: (Float) -> Unit) = photoChange {
        client.put("extinguishers/$extinguisherId/photos/${kind.id}") {
            contentType(ImageType.of(image)?.let { ContentType.parse(it.contentType) } ?: ContentType.Application.OctetStream)
            // A photo takes longer than a small request to send on a slow mobile connection; no total time limit
            timeout { socketTimeoutMillis = PHOTO_UPLOAD_IDLE_TIMEOUT_MS }
            setBody(image)
            onUpload { sent, total -> if (total != null && total > 0) onProgress((sent.toFloat() / total).coerceIn(0f, 1f)) }
        }
    }

    override suspend fun deletePhoto(extinguisherId: String, kind: PhotoKind) = photoChange { client.delete("extinguishers/$extinguisherId/photos/${kind.id}") }

    private suspend fun photoChange(request: suspend () -> HttpResponse): PhotoChangeResult {
        val response = sendOrNull(request) ?: return PhotoChangeResult.Failed(PhotoError.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK) {
            return response.bodyOrNull<ExtinguisherResponse>()?.let { PhotoChangeResult.Changed(it.toDomain()) }
                ?: PhotoChangeResult.Failed(PhotoError.UNEXPECTED)
        }
        val error = when (response.bodyOrNull<ErrorResponse>()?.code) {
            ErrorCodes.UNSUPPORTED_FILE_TYPE -> PhotoError.UNSUPPORTED_TYPE
            ErrorCodes.FILE_TOO_LARGE -> PhotoError.TOO_LARGE
            // The server's file storage was unreachable: to the user, the same as a lost connection, try again
            ErrorCodes.STORAGE_UNAVAILABLE -> PhotoError.NO_CONNECTION
            ErrorCodes.NOT_FOUND -> PhotoError.NOT_FOUND
            else -> PhotoError.UNEXPECTED
        }
        return PhotoChangeResult.Failed(error)
    }

    private suspend fun change(request: suspend () -> HttpResponse): StatusChangeResult {
        val response = sendOrNull(request) ?: return StatusChangeResult.Failed(StatusChangeError.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK) {
            return response.bodyOrNull<ExtinguisherResponse>()?.let { StatusChangeResult.Changed(it.toDomain()) }
                ?: StatusChangeResult.Failed(StatusChangeError.UNEXPECTED)
        }
        val error = when (response.bodyOrNull<ErrorResponse>()?.code) {
            ErrorCodes.MISSING_REASON -> StatusChangeError.MISSING_REASON
            ErrorCodes.INVALID_STATUS_CHANGE -> StatusChangeError.INVALID_STATUS_CHANGE
            ErrorCodes.INVALID_REPLACEMENT -> StatusChangeError.INVALID_REPLACEMENT
            ErrorCodes.INVALID_DESTINATION -> StatusChangeError.INVALID_DESTINATION
            ErrorCodes.EXTINGUISHER_NUMBER_IN_USE -> StatusChangeError.NUMBER_IN_USE
            ErrorCodes.TEXT_TOO_LONG -> StatusChangeError.TEXT_TOO_LONG
            ErrorCodes.NOT_FOUND -> StatusChangeError.NOT_FOUND
            else -> StatusChangeError.UNEXPECTED
        }
        return StatusChangeResult.Failed(error)
    }

    private suspend inline fun <reified B, T> load(noinline request: suspend () -> HttpResponse, map: (B) -> T): LoadResult<T> {
        val response = sendOrNull(request) ?: return LoadResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<B>()?.let { LoadResult.Loaded(map(it)) } ?: LoadResult.UnexpectedError
            HttpStatusCode.NotFound -> LoadResult.NotFound
            else -> LoadResult.UnexpectedError
        }
    }

    private fun HttpRequestBuilder.json(body: Any) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }
}

/**
 * How long a photo upload may stay idle before it fails. Only idle time counts: a slow upload that keeps sending data
 * is not cut off, so a 10 MB photo on a slow connection still finishes.
 */
private const val PHOTO_UPLOAD_IDLE_TIMEOUT_MS = 120_000L

private fun String.orNull() = trim().takeIf { it.isNotEmpty() }

private fun ExtinguisherValues.toRequest() = ExtinguisherRequest(
    number = draft.number.trim(),
    registryNumber = draft.registryNumber.orNull(),
    serialNumber = draft.serialNumber.orNull(),
    brand = draft.brand.orNull(),
    agent = draft.agent,
    agentDescription = draft.agentDescription.orNull(),
    capacity = capacity,
    capacityUnit = if (capacity != null) draft.capacityUnit else null,
    pressureBar = pressureBar,
    tareKg = tareKg,
    nominalChargeKg = nominalChargeKg,
    expectedWeightKg = expectedWeightKg,
    manufacturedOn = manufacturedOn?.toIso(),
    inServiceOn = inServiceOn?.toIso(),
    lastHydraulicTestOn = lastHydraulicTestOn?.toIso(),
    lastChargeOn = lastChargeOn?.toIso(),
    building = draft.building.orNull(),
    block = draft.block.orNull(),
    floor = draft.floor.orNull(),
    zone = draft.zone.orNull(),
    locationDetail = draft.locationDetail.orNull(),
    notes = draft.notes.orNull(),
)

private fun String?.toDate() = this?.let(CalendarDate::parseIso)

private fun DueDto.toDomain() = Due(date.toDate(), status)

private fun InstallationRefDto.toDomain() = InstallationRef(id, name, customerId, customerName)

private fun ExtinguisherRefDto.toDomain() = ExtinguisherRef(id, number)

private fun UserRefDto.toDomain() = UserRef(id, name)

private fun ExtinguisherEventDto.toDomain() =
    ExtinguisherEvent(type, reason, Instant.parse(occurredAt), occurredBy.toDomain(), toInstallation?.toDomain(), relatedExtinguisher?.toDomain())

private fun ExtinguisherSummaryResponse.toDomain() = ExtinguisherSummary(
    id = id, number = number, serialNumber = serialNumber, brand = brand, agent = agent, agentDescription = agentDescription,
    capacity = capacity, capacityUnit = capacityUnit, building = building, block = block, floor = floor, zone = zone,
    locationDetail = locationDetail, status = status, nextHydraulicTest = nextHydraulicTest.toDomain(), nextCharge = nextCharge.toDomain(),
    transferredTo = transferredTo?.toDomain(),
)

private fun ExtinguisherResponse.toDomain() = Extinguisher(
    id = id,
    installation = installation.toDomain(),
    number = number, registryNumber = registryNumber, serialNumber = serialNumber, brand = brand,
    agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
    pressureBar = pressureBar, tareKg = tareKg, nominalChargeKg = nominalChargeKg, expectedWeightKg = expectedWeightKg,
    manufacturedOn = manufacturedOn.toDate(), inServiceOn = inServiceOn.toDate(),
    lastHydraulicTestOn = lastHydraulicTestOn.toDate(), lastChargeOn = lastChargeOn.toDate(),
    building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail, notes = notes,
    status = status,
    replaces = replaces?.toDomain(),
    replacedBy = replacedBy?.toDomain(),
    lastEvent = lastEvent?.toDomain(),
    statusEvent = statusEvent?.toDomain(),
    nextHydraulicTest = nextHydraulicTest.toDomain(),
    nextCharge = nextCharge.toDomain(),
    audit = AuditInfo(Instant.parse(createdAt), createdBy.toDomain(), Instant.parse(updatedAt), updatedBy.toDomain()),
    photos = photos.map { ExtinguisherPhoto(it.kind, it.id, Instant.parse(it.uploadedAt), it.uploadedBy.toDomain()) },
)
