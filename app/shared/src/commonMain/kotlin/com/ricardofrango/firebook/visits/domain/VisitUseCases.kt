package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.VisitResult

class PrepareVisitUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(installationId: String): LoadResult<VisitPreparation> = repository.preparation(installationId)
}

/** Opens a visit with the charges and hydraulic tests the technician confirmed. */
class OpenVisitUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(installationId: String, workshopId: String, contactsConfirmed: Boolean, charges: Set<String>, hydraulicTests: Set<String>) =
        repository.open(installationId, workshopId, contactsConfirmed, charges, hydraulicTests)
}

class GetVisitUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(id: String): LoadResult<Visit> = repository.visit(id)
}

class GetVisitInProgressUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(installationId: String): LoadResult<Visit> = repository.visitInProgress(installationId)
}

/**
 * Saves one extinguisher's record. Checks what the server would refuse (APV with a blocking rejection reason) so the
 * technician learns it at once, even before sending.
 */
class SaveVisitRecordUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visit: Visit, extinguisherId: String, record: VisitRecord): VisitChangeResult {
        val blocking = visit.rejectionReasons.filter { it.blocking }.map { it.code }.toSet()
        if (record.result == VisitResult.APPROVED && record.rejections.any { it.reasonCode in blocking }) {
            return VisitChangeResult.Failed(VisitError.INVALID_RECORD)
        }
        return repository.saveRecord(visit.id, extinguisherId, record)
    }
}

/** Registers on site an extinguisher missing from the registry; the number is required. */
class AddVisitExtinguisherUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visitId: String, extinguisher: NewVisitExtinguisher): AddToVisitResult {
        if (extinguisher.number.isBlank()) return AddToVisitResult.Failed(VisitError.MISSING_NUMBER)
        return repository.addExtinguisher(
            visitId,
            extinguisher.copy(
                number = extinguisher.number.trim(),
                serialNumber = extinguisher.serialNumber?.trim()?.takeIf { it.isNotEmpty() },
                floor = extinguisher.floor?.trim()?.takeIf { it.isNotEmpty() },
                locationDetail = extinguisher.locationDetail?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    suspend fun move(visitId: String, extinguisherId: String): AddToVisitResult = repository.moveExtinguisher(visitId, extinguisherId)
}

/** Submits the visit for validation. The maintenance technician's and the customer's signatures and name are required. */
class SubmitVisitUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visitId: String, submission: VisitSubmission): VisitChangeResult {
        if (submission.technicianSignature.isBlank() || submission.customerSignature.isBlank() || submission.customerName.isBlank()) {
            return VisitChangeResult.Failed(VisitError.MISSING_SIGNATURE)
        }
        return repository.submit(visitId, submission)
    }
}

/** Who can be chosen to sign a visit as technician in charge and as coordinator. */
class GetSignersUseCase(private val repository: VisitsRepository) {
    /** As the server has them, or, when it does not answer, as kept on the device. */
    suspend operator fun invoke(): LoadResult<Signers> = repository.signers()

    /** As kept on the device, without the network; null when none are. */
    suspend fun onDevice(): Signers? = repository.signersOnDevice()
}

/** "Tudo S": answers yes to every verification still unanswered, keeping the ones already answered. */
fun VisitRecord.allChecksYes(): VisitRecord = copy(checks = CheckCode.entries.associateWith { checks[it] ?: CheckValue.YES })

class ListVisitsAwaitingValidationUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(): LoadResult<List<VisitSummary>> = repository.awaitingValidation()
}

/**
 * A coordinator's or an administrator's correction of one extinguisher in a submitted visit. The reason is required,
 * and, as on site, APV cannot go with a blocking rejection reason.
 */
class CorrectVisitRecordUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visit: Visit, extinguisherId: String, record: VisitRecord, reason: String): VisitChangeResult {
        if (reason.isBlank()) return VisitChangeResult.Failed(VisitError.MISSING_REASON)
        val blocking = visit.rejectionReasons.filter { it.blocking }.map { it.code }.toSet()
        if (record.result == VisitResult.APPROVED && record.rejections.any { it.reasonCode in blocking }) {
            return VisitChangeResult.Failed(VisitError.INVALID_RECORD)
        }
        return repository.correctRecord(visit.id, extinguisherId, record, reason.trim())
    }
}

/** Validates a submitted visit: the registry follows it, and nothing in it can change afterwards. */
class ValidateVisitUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visitId: String): VisitChangeResult = repository.validate(visitId)
}

/** The validated visits of an extinguisher, for its details screen. */
class GetExtinguisherHistoryUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(extinguisherId: String): LoadResult<List<ExtinguisherHistoryItem>> = repository.extinguisherHistory(extinguisherId)
}

/** The reports of an installation's validated visits, newest first. */
class ListInstallationReportsUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(installationId: String): LoadResult<List<Report>> = repository.installationReports(installationId)
}

/** The PDF of a visit's report. */
class GetReportPdfUseCase(private val repository: VisitsRepository) {
    suspend operator fun invoke(visitId: String): LoadResult<ByteArray> = repository.reportPdf(visitId)
}
