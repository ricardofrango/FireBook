package com.ricardofrango.firebook.reports.routes

import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.extinguishers.routes.respondStorageUnavailable
import com.ricardofrango.firebook.reports.domain.ReportFiles
import com.ricardofrango.firebook.reports.domain.ReportRepository
import com.ricardofrango.firebook.reports.domain.ReportSnapshot
import com.ricardofrango.firebook.reports.domain.ReportSnapshotJson
import com.ricardofrango.firebook.reports.domain.VisitReport
import com.ricardofrango.firebook.reports.domain.fileName
import com.ricardofrango.firebook.storage.StorageException
import com.ricardofrango.firebook.visits.api.InstallationReportsResponse
import com.ricardofrango.firebook.visits.api.ReportDto
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

class ReportUseCases(
    val reports: ReportRepository,
    val files: ReportFiles,
    val getInstallation: GetInstallationUseCase,
)

/**
 * Maintenance reports (MVP-012), readable by every signed-in profile:
 * - `GET /visits/{id}/report`: the report issued when the visit was validated, or 404;
 * - `GET /visits/{id}/report/pdf`: its PDF, rebuilt if the bucket has lost it (`503` while the bucket is down);
 * - `GET /installations/{id}/reports`: the installation's reports, newest first.
 */
fun Route.reportsRoutes(useCases: ReportUseCases, users: UserRepository) {
    authenticate {
        withRoles(*Role.entries.toTypedArray()) {
            get("/visits/{id}/report") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val report = withContext(Dispatchers.IO) { useCases.reports.findByVisit(id)?.toDto(users) } ?: return@get call.respondNotFound()
                call.respond(report)
            }
            get("/visits/{id}/report/pdf") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val pdf = try {
                    withContext(Dispatchers.IO) { useCases.files.pdf(id) }
                } catch (e: StorageException) {
                    return@get call.respondStorageUnavailable()
                } ?: return@get call.respondNotFound()
                call.response.header(HttpHeaders.CacheControl, "private, no-store")
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Inline.withParameter(ContentDisposition.Parameters.FileName, pdf.fileName).toString(),
                )
                call.respondBytes(pdf.bytes, ContentType.Application.Pdf)
            }
            get("/installations/{id}/reports") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val items = withContext(Dispatchers.IO) {
                    useCases.getInstallation(id)?.let { useCases.reports.findByInstallation(id).map { it.toDto(users) } }
                } ?: return@get call.respondNotFound()
                call.respond(InstallationReportsResponse(items))
            }
        }
    }
}

private val DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** The report as the apps list it. Reads the snapshot (never compares its text) and resolves who issued it. */
fun VisitReport.toDto(users: UserRepository): ReportDto {
    val snapshot = ReportSnapshotJson.decodeFromString<ReportSnapshot>(snapshotJson)
    return ReportDto(
        visitId = visitId.toString(),
        number = number.display,
        provisional = !snapshot.official,
        issuedAt = issuedAt.toString(),
        issuedBy = UserRefDto(issuedBy.toString(), users.findById(issuedBy)?.name.orEmpty()),
        visitDate = LocalDate.parse(snapshot.visitDate, DISPLAY_DATE).toString(),
        fileName = snapshot.fileName(),
        approved = snapshot.rows.count { it.result == "APV" },
        rejected = snapshot.rows.count { it.result == "REJ" },
    )
}

private suspend fun ApplicationCall.respondNotFound() = respond(HttpStatusCode.NotFound, ErrorResponse(ErrorCodes.NOT_FOUND, "Not found"))

private fun ApplicationCall.idParameter(): UUID? = parameters["id"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
