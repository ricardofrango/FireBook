package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.domain.MaintenanceSchedule
import com.ricardofrango.firebook.planning.domain.PlanningRepository
import com.ricardofrango.firebook.users.domain.ListSignersUseCase
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** An installation of the offline package: its preparation, the reference values of its extinguishers, and the visit in progress. */
data class OfflineInstallation(
    val preparation: VisitPreparation,
    val previous: Map<UUID, PreviousRecord>,
    val visitInProgress: VisitDetails?,
)

/** What a technician downloads to work with no connection. */
data class OfflinePackage(
    val downloadedAt: Instant,
    val installations: List<OfflineInstallation>,
    val workshops: List<Workshop>,
    val rejectionReasons: List<RejectionReason>,
    /** Who can be chosen to sign as technician in charge and as coordinator. */
    val signers: ListSignersUseCase.Signers,
)

/**
 * The offline package of a technician (REQUIREMENTS section 14): their usual installations whose next maintenance is
 * due this month or overdue, each prepared as for opening a visit, with the values of the last validated visit and the
 * visit already in progress, if any.
 */
class OfflinePackageUseCase(
    private val planning: PlanningRepository,
    private val schedule: MaintenanceSchedule,
    private val prepare: PrepareVisitUseCase,
    private val getVisit: GetVisitUseCase,
    private val visits: VisitRepository,
    private val listSigners: ListSignersUseCase,
    private val clock: Clock,
) {
    operator fun invoke(technicianId: UUID): OfflinePackage {
        val today = clock.today()
        val installations = planning.plannable()
            .filter { it.installation.usualTechnicianId == technicianId }
            .filter { schedule.next(it.installation, today).status in NEEDED }
            .sortedBy { it.installation.name.lowercase() }
            .mapNotNull { prepare(it.installation.id) }
            .map { preparation ->
                OfflineInstallation(
                    preparation = preparation,
                    previous = visits.previousRecords(preparation.extinguishers.map { it.id }),
                    visitInProgress = preparation.visitInProgress?.let { getVisit(it.id) },
                )
            }
        return OfflinePackage(clock.instant(), installations, visits.workshops(), visits.rejectionReasons(), listSigners())
    }

    private companion object {
        val NEEDED = setOf(MaintenanceStatus.DUE, MaintenanceStatus.OVERDUE)
    }
}
