package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.common.LoadResult

/** Maintenance visits on the server. */
interface VisitsRepository {
    suspend fun preparation(installationId: String): LoadResult<VisitPreparation>

    suspend fun open(installationId: String, workshopId: String, contactsConfirmed: Boolean, charges: Set<String>, hydraulicTests: Set<String>): VisitChangeResult

    suspend fun visit(id: String): LoadResult<Visit>

    /** The installation's visit in progress; [LoadResult.NotFound] when there is none. */
    suspend fun visitInProgress(installationId: String): LoadResult<Visit>

    suspend fun saveRecord(visitId: String, extinguisherId: String, record: VisitRecord): VisitChangeResult

    suspend fun addExtinguisher(visitId: String, extinguisher: NewVisitExtinguisher): AddToVisitResult

    /** Moves [extinguisherId] from its installation into the visit's ("Mover para aqui"). */
    suspend fun moveExtinguisher(visitId: String, extinguisherId: String): AddToVisitResult

    suspend fun submit(visitId: String, submission: VisitSubmission): VisitChangeResult

    /** Who can be chosen to sign a visit as technician in charge and as coordinator. */
    suspend fun signers(): LoadResult<Signers>

    /** The signers kept on the device (the offline package's), read without the network; null when none are. */
    suspend fun signersOnDevice(): Signers?

    /** The visits submitted and not yet validated, oldest submission first. */
    suspend fun awaitingValidation(): LoadResult<List<VisitSummary>>

    /** A coordinator's change to one extinguisher of a submitted visit, with its [reason]. */
    suspend fun correctRecord(visitId: String, extinguisherId: String, record: VisitRecord, reason: String): VisitChangeResult

    suspend fun validate(visitId: String): VisitChangeResult

    /** The validated visits of an extinguisher, newest first. */
    suspend fun extinguisherHistory(extinguisherId: String): LoadResult<List<ExtinguisherHistoryItem>>

    /** The reports of the installation's validated visits, newest first. */
    suspend fun installationReports(installationId: String): LoadResult<List<Report>>

    /** The PDF of the visit's report; the server rebuilds it if its file was lost. */
    suspend fun reportPdf(visitId: String): LoadResult<ByteArray>
}
