package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.config.ReportSeriesConfig
import java.time.Instant
import java.util.UUID

/**
 * A report number such as `PROV 2026/0001`. [year] is 0 for a series that does not restart each year, which prints
 * as `PROV 0001`.
 */
data class ReportNumber(val series: String, val year: Int, val number: Int, val display: String)

/** The report of a validated visit; [snapshotJson] holds every value printed on it. The file fields are null until the PDF is stored. */
data class VisitReport(
    val id: UUID,
    val visitId: UUID,
    val version: Int,
    val number: ReportNumber,
    val issuedAt: Instant,
    val issuedBy: UUID,
    val snapshotJson: String,
    val rendererVersion: Int,
    val fileKey: String?,
    val fileSize: Long?,
    val fileSha256: String?,
)

interface ReportRepository {
    /**
     * Takes the next number of [series] for [year] (ignored when the series is not yearly). Joins the caller's
     * transaction, so a number taken in a transaction that rolls back is given again; two callers never get the same one.
     */
    fun nextNumber(series: ReportSeriesConfig, year: Int): ReportNumber

    /** Fails (unique violation) if the visit already has this version or the number is already used. */
    fun insert(report: VisitReport)

    /** The visit's latest report, or null if it has none. */
    fun findByVisit(visitId: UUID): VisitReport?

    /** The installation's reports, newest first. */
    fun findByInstallation(installationId: UUID): List<VisitReport>

    /** Records where the PDF was stored. */
    fun recordFile(id: UUID, key: String, size: Long, sha256: String)
}
