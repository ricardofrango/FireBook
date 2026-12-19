package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.reports.pdf.ReportRenderer
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.storage.StoredFile
import kotlinx.serialization.json.Json
import java.security.MessageDigest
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
        val bytes = renderer.render(snapshot, leadSignature())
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

    // A signature that cannot be read leaves the line blank rather than stopping the report
    private fun leadSignature(): ByteArray? = try {
        storage.get(SIGNATURE_KEY)?.bytes
    } catch (_: StorageException) {
        null
    }

    private fun sha256Hex(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val PDF = "application/pdf"
        const val SIGNATURE_KEY = "company/technical-lead-signature.png"
    }
}
