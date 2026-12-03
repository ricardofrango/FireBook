package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ImageType
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.PhotoRules
import com.ricardofrango.firebook.photos.ImageCompressor
import com.ricardofrango.firebook.photos.NoImageCompression
import com.ricardofrango.firebook.photos.PhotoCompression

/** An installation's extinguishers whose number, serial number, or brand contains [query], with [filter]. */
class ListExtinguishersUseCase(private val repository: ExtinguishersRepository) {
    suspend operator fun invoke(installationId: String, query: String = "", filter: ExtinguisherFilter = ExtinguisherFilter.ALL): LoadResult<List<ExtinguisherSummary>> =
        repository.list(installationId, query.trim(), filter)
}

class GetExtinguisherUseCase(private val repository: ExtinguishersRepository) {
    suspend operator fun invoke(id: String): LoadResult<Extinguisher> = repository.extinguisher(id)
}

/** Destinations of a transfer: active installations matching [query]. Nothing until something is typed. */
class SearchInstallationsUseCase(private val repository: ExtinguishersRepository) {
    suspend operator fun invoke(query: String): LoadResult<List<InstallationOption>> {
        val text = query.trim()
        return if (text.isEmpty()) LoadResult.Loaded(emptyList()) else repository.searchInstallations(text)
    }
}

/**
 * Checks the extinguisher form like the server does (REQUIREMENTS sections 4.4 and 13), reporting every wrong
 * field at once, then registers ([id] null) or saves the extinguisher. [today] is the day in Portugal.
 */
class SaveExtinguisherUseCase(
    private val repository: ExtinguishersRepository,
    private val today: () -> CalendarDate = { CalendarDate.today() },
) {
    suspend operator fun invoke(installationId: String, id: String?, draft: ExtinguisherDraft): ExtinguisherSaveResult {
        val errors = mutableMapOf<ExtinguisherField, FieldError>()
        if (draft.number.isBlank()) errors[ExtinguisherField.NUMBER] = FieldError.REQUIRED
        if (draft.agent == ExtinguisherAgent.OTHER && draft.agentDescription.isBlank()) errors[ExtinguisherField.AGENT_DESCRIPTION] = FieldError.REQUIRED

        fun measure(text: String, field: ExtinguisherField, max: Double): Double? {
            if (text.isBlank()) return null
            val value = parseDecimal(text)
            if (value == null || value <= 0.0 || value > max) errors[field] = FieldError.INVALID_NUMBER
            return value
        }
        val capacity = measure(draft.capacity, ExtinguisherField.CAPACITY, MAX_WEIGHT)
        val pressure = measure(draft.pressureBar, ExtinguisherField.PRESSURE, MAX_PRESSURE_BAR)
        val tare = measure(draft.tareKg, ExtinguisherField.TARE, MAX_WEIGHT)
        val nominal = measure(draft.nominalChargeKg, ExtinguisherField.NOMINAL_CHARGE, MAX_WEIGHT)
        val expected = measure(draft.expectedWeightKg, ExtinguisherField.EXPECTED_WEIGHT, MAX_WEIGHT)

        val now = today()
        fun date(text: String, field: ExtinguisherField): CalendarDate? {
            if (text.isBlank()) return null
            val date = CalendarDate.parse(text)
            when {
                date == null -> errors[field] = FieldError.INVALID_DATE
                date > now -> errors[field] = FieldError.FUTURE_DATE
            }
            return date
        }
        val manufactured = date(draft.manufacturedOn, ExtinguisherField.MANUFACTURED_ON)
        val inService = date(draft.inServiceOn, ExtinguisherField.IN_SERVICE_ON)
        val lastTest = date(draft.lastHydraulicTestOn, ExtinguisherField.LAST_HYDRAULIC_TEST_ON)
        val lastCharge = date(draft.lastChargeOn, ExtinguisherField.LAST_CHARGE_ON)
        // Against a manufacturing date that is itself wrong, the other dates would only add noise
        if (manufactured != null && ExtinguisherField.MANUFACTURED_ON !in errors) {
            if (lastTest != null && lastTest < manufactured) errors.getOrPut(ExtinguisherField.LAST_HYDRAULIC_TEST_ON) { FieldError.BEFORE_MANUFACTURE }
            if (lastCharge != null && lastCharge < manufactured) errors.getOrPut(ExtinguisherField.LAST_CHARGE_ON) { FieldError.BEFORE_MANUFACTURE }
        }
        if (errors.isNotEmpty()) return ExtinguisherSaveResult.Invalid(errors)

        val values = ExtinguisherValues(draft, capacity, pressure, tare, nominal, expected, manufactured, inService, lastTest, lastCharge)
        return repository.save(installationId, id, values)
    }

    private companion object {
        const val MAX_WEIGHT = 1000.0
        const val MAX_PRESSURE_BAR = 500.0
    }
}

/**
 * Registry changes (REQUIREMENTS section 4.4): remove temporarily, reactivate, scrap (reason required), replace by
 * another extinguisher of the installation, and transfer to another installation.
 */
class ChangeExtinguisherStatusUseCase(private val repository: ExtinguishersRepository) {
    suspend fun remove(id: String, reason: String): StatusChangeResult = repository.remove(id, reason.trim().ifEmpty { null })

    suspend fun reactivate(id: String): StatusChangeResult = repository.reactivate(id)

    suspend fun scrap(id: String, reason: String): StatusChangeResult {
        val text = reason.trim()
        return if (text.isEmpty()) StatusChangeResult.Failed(StatusChangeError.MISSING_REASON) else repository.scrap(id, text)
    }

    suspend fun replace(id: String, replacementId: String): StatusChangeResult = repository.replace(id, replacementId)

    suspend fun transfer(id: String, installationId: String): StatusChangeResult = repository.transfer(id, installationId)
}

/** "9,8" or "9.8" as a number; null when it is not one. */
fun parseDecimal(text: String): Double? {
    val normalized = text.trim().replace(',', '.')
    if (!DECIMAL.matches(normalized)) return null
    return normalized.toDoubleOrNull()
}

private val DECIMAL = Regex("^\\d{1,6}(\\.\\d{1,2})?$")

class GetPhotoUseCase(private val repository: ExtinguishersRepository) {
    suspend operator fun invoke(extinguisherId: String, kind: PhotoKind): LoadResult<ByteArray> = repository.photo(extinguisherId, kind)
}

/**
 * Adds or replaces a photo. Checks the type like the server, so a wrong file is not sent at all. A photo over
 * [PhotoCompression.TARGET_BYTES] is made smaller first when the platform can, so it uploads on a slow connection;
 * it is refused only when it is still over the server's [PhotoRules.MAX_BYTES] after that.
 */
class UploadPhotoUseCase(
    private val repository: ExtinguishersRepository,
    private val compressor: ImageCompressor = NoImageCompression,
) {
    suspend operator fun invoke(extinguisherId: String, kind: PhotoKind, image: ByteArray, onProgress: (Float) -> Unit = {}): PhotoChangeResult {
        if (ImageType.of(image) == null) return PhotoChangeResult.Failed(PhotoError.UNSUPPORTED_TYPE)
        val prepared = if (image.size > PhotoCompression.TARGET_BYTES) compressor.compress(image, PhotoCompression.TARGET_BYTES) ?: image else image
        if (prepared.size > PhotoRules.MAX_BYTES) return PhotoChangeResult.Failed(PhotoError.TOO_LARGE)
        return repository.uploadPhoto(extinguisherId, kind, prepared, onProgress)
    }
}

class DeletePhotoUseCase(private val repository: ExtinguishersRepository) {
    suspend operator fun invoke(extinguisherId: String, kind: PhotoKind): PhotoChangeResult = repository.deletePhoto(extinguisherId, kind)
}
