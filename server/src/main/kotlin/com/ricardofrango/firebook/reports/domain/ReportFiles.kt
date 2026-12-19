package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.reports.pdf.ReportRenderer
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.util.UUID

/** A report's PDF, named as it is offered for download. */
class ReportPdf(val fileName: String, val bytes: ByteArray)

/**
 * Keeps each report's PDF in the bucket. The PDF is drawn from the frozen snapshot only, so one that is missing
 * (the upload failed, the bucket lost it) is rebuilt identical to the original.
 */
class ReportFiles(
    private val reports: ReportRepository,
    private val renderer: ReportRenderer,
    private val storage: FileStorage,
) {
    /** Draws [report], puts it in the bucket and records where it is. @throws StorageException if it cannot be put */
    fun store(report: VisitReport): StoredFile {
        val snapshot = Json.decodeFromString<ReportSnapshot>(report.snapshotJson)
        val bytes = renderer.render(snapshot, leadSignature(report, snapshot))
        val key = "reports/${report.visitId}/v${report.version}/${snapshot.fileName()}"
        storage.put(key, bytes, PDF)
        reports.recordFile(report.id, key, bytes.size.toLong(), sha256Hex(bytes))
        return StoredFile(bytes, PDF)
    }

    /** The visit's report file, rebuilt if the bucket has none; null if the visit has no report. @throws StorageException */
    fun pdf(visitId: UUID): ReportPdf? {
        val report = reports.findByVisit(visitId) ?: return null
        val key = report.fileKey
        val stored = key?.let(storage::get)
        if (key != null && stored != null) return ReportPdf(key.substringAfterLast('/'), stored.bytes)
        val rebuilt = store(report)
        val fileName = Json.decodeFromString<ReportSnapshot>(report.snapshotJson).fileName()
        return ReportPdf(fileName, rebuilt.bytes)
    }

    /**
     * The signature frozen at issue: the report's own copy, or the company file if it is still the one that was in
     * force (then copied beside the report). Null, with a warning if one was expected, when there is none to be sure of.
     */
    private fun leadSignature(report: VisitReport, snapshot: ReportSnapshot): ByteArray? {
        val expected = snapshot.technicalLead.signatureSha256 ?: return null
        val copyKey = "reports/${report.visitId}/v${report.version}/lead-signature.png"
        return try {
            storage.get(copyKey)?.bytes ?: companySignatureMatching(expected)?.also { storage.put(copyKey, it, "image/png") }
                ?: run {
                    log.warn("The technical lead's signature of report {} is no longer available; it is drawn without it", report.id)
                    null
                }
        } catch (e: StorageException) {
            log.warn("The technical lead's signature of report {} could not be read; it is drawn without it", report.id, e)
            null
        }
    }

    private fun companySignatureMatching(sha256: String): ByteArray? =
        storage.get(LEAD_SIGNATURE_KEY)?.bytes?.takeIf { sha256Hex(it) == sha256 }

    private companion object {
        const val PDF = "application/pdf"
        val log = LoggerFactory.getLogger(ReportFiles::class.java)
    }
}
