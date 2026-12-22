package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.config.ReportSeriesConfig
import com.ricardofrango.firebook.visits.domain.VisitDetails
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Clock
import java.time.ZoneId
import java.util.UUID

fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/**
 * Version of the drawing code that produced a report's PDF; recorded with the report, for information: a report stored
 * with an earlier version is still read and drawn. Version 2 draws the technician in charge's signature on the Termo.
 */
const val RENDERER_VERSION = 2

private val LISBON = ZoneId.of("Europe/Lisbon")

/**
 * Numbers a validated visit's report and freezes what it prints (no PDF is drawn here). It must run inside the
 * validation's transaction: the number is taken and the report saved there, so a failure gives the number back and
 * leaves the visit as it was.
 */
class IssueReportUseCase(
    private val reports: ReportRepository,
    private val series: ReportSeriesConfig,
    private val users: UserRepository,
    private val clock: Clock,
) {
    /** [actorId] is the person validating. */
    operator fun invoke(details: VisitDetails, actorId: UUID): VisitReport {
        val issuedAt = clock.instant()
        val number = reports.nextNumber(series, issuedAt.atZone(LISBON).year)
        val snapshot = reportSnapshot(
            details = details,
            number = number,
            // From the configuration, never from the stored series row
            official = series.official,
            issuedAt = issuedAt,
            // Whoever submitted the visit signed it; it can be someone other than who opened it
            technicianName = users.findById(details.visit.submittedBy ?: details.visit.technicianId)?.name.orEmpty(),
            // As they are now, even if no longer able to sign: they were when the visit was submitted
            technicianInCharge = details.visit.technicianInChargeId?.let(users::findById),
            coordinator = details.visit.coordinatorId?.let(users::findById),
        )
        val report = VisitReport(
            id = UUID.randomUUID(),
            visitId = details.visit.id,
            version = 1,
            number = number,
            issuedAt = issuedAt,
            issuedBy = actorId,
            snapshotJson = Json.encodeToString(snapshot),
            rendererVersion = RENDERER_VERSION,
            fileKey = null,
            fileSize = null,
            fileSha256 = null,
        )
        reports.insert(report)
        return report
    }
}
