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

    suspend fun submit(visitId: String, signatures: VisitSignatures): VisitChangeResult
}
