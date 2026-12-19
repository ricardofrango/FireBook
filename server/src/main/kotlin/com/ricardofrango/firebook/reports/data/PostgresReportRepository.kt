package com.ricardofrango.firebook.reports.data

import com.ricardofrango.firebook.auth.data.UsersTable
import com.ricardofrango.firebook.config.ReportSeriesConfig
import com.ricardofrango.firebook.database.toUtc
import com.ricardofrango.firebook.reports.domain.ReportNumber
import com.ricardofrango.firebook.reports.domain.ReportRepository
import com.ricardofrango.firebook.reports.domain.VisitReport
import com.ricardofrango.firebook.visits.data.VisitsTable
import org.jetbrains.exposed.v1.core.IntegerColumnType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.VarCharColumnType
import org.jetbrains.exposed.v1.core.castTo
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.statements.StatementType
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID

/** Exposed mappings of V11__visit_reports.sql. */
object ReportSeriesTable : Table("report_series") {
    val code = text("code")
    val prefix = text("prefix")
    val yearly = bool("yearly")
    val official = bool("official")
    override val primaryKey = PrimaryKey(code)
}

object VisitReportsTable : Table("visit_reports") {
    val id = javaUUID("id")
    val visitId = javaUUID("visit_id").references(VisitsTable.id)
    val version = integer("version")
    val series = text("series").references(ReportSeriesTable.code)
    val year = integer("year")
    val number = integer("number")
    val displayNumber = text("display_number")
    val issuedAt = timestampWithTimeZone("issued_at")
    val issuedBy = javaUUID("issued_by").references(UsersTable.id)
    // Read as text; written with a cast to JSONB, which PostgreSQL does not accept from a plain string parameter
    val snapshot = text("snapshot")
    val rendererVersion = integer("renderer_version")
    val fileKey = text("file_key").nullable()
    val fileSize = long("file_size").nullable()
    val fileSha256 = text("file_sha256").nullable()
    override val primaryKey = PrimaryKey(id)
}

private object JsonbColumnType : TextColumnType() {
    override fun sqlType() = "JSONB"
}

class PostgresReportRepository(private val database: Database) : ReportRepository {

    /** Makes sure [series] exists, as the counters and the reports refer to it. Called when the server starts. */
    fun seed(series: ReportSeriesConfig) = transaction(database) {
        ReportSeriesTable.insertIgnore {
            it[code] = series.code
            it[prefix] = series.prefix
            it[yearly] = series.yearly
            it[official] = series.official
        }
        Unit
    }

    override fun nextNumber(series: ReportSeriesConfig, year: Int): ReportNumber = transaction(database) {
        val countedYear = if (series.yearly) year else 0
        val number = exec(
            "INSERT INTO report_counters (series, year, last_number) VALUES (?, ?, 1) " +
                "ON CONFLICT (series, year) DO UPDATE SET last_number = report_counters.last_number + 1 " +
                "RETURNING last_number",
            listOf(VarCharColumnType() to series.code, IntegerColumnType() to countedYear),
            explicitStatementType = StatementType.SELECT, // an INSERT ... RETURNING answers with a result set
        ) { resultSet ->
            check(resultSet.next()) { "The report counter returned no number" }
            resultSet.getInt(1)
        } ?: error("The report counter returned no number")
        val padded = number.toString().padStart(NUMBER_DIGITS, '0')
        val display = if (series.yearly) "${series.prefix} $year/$padded" else "${series.prefix} $padded"
        ReportNumber(series.code, countedYear, number, display)
    }

    override fun insert(report: VisitReport) = transaction(database) {
        VisitReportsTable.insert {
            it[id] = report.id
            it[visitId] = report.visitId
            it[version] = report.version
            it[series] = report.number.series
            it[year] = report.number.year
            it[number] = report.number.number
            it[displayNumber] = report.number.display
            it[issuedAt] = report.issuedAt.toUtc()
            it[issuedBy] = report.issuedBy
            it[snapshot] = stringParam(report.snapshotJson).castTo(JsonbColumnType)
            it[rendererVersion] = report.rendererVersion
            it[fileKey] = report.fileKey
            it[fileSize] = report.fileSize
            it[fileSha256] = report.fileSha256
        }
        Unit
    }

    override fun findByVisit(visitId: UUID): VisitReport? = transaction(database) {
        VisitReportsTable.selectAll()
            .where { VisitReportsTable.visitId eq visitId }
            .orderBy(VisitReportsTable.version, SortOrder.DESC)
            .limit(1)
            .singleOrNull()
            ?.toReport()
    }

    override fun findByInstallation(installationId: UUID): List<VisitReport> = transaction(database) {
        (VisitReportsTable innerJoin VisitsTable).selectAll()
            .where { VisitsTable.installationId eq installationId }
            .orderBy(
                VisitReportsTable.issuedAt to SortOrder.DESC,
                VisitReportsTable.version to SortOrder.DESC,
                VisitReportsTable.id to SortOrder.DESC,
            )
            .map { it.toReport() }
    }

    override fun recordFile(id: UUID, key: String, size: Long, sha256: String) {
        transaction(database) {
            VisitReportsTable.update({ VisitReportsTable.id eq id }) {
                it[fileKey] = key
                it[fileSize] = size
                it[fileSha256] = sha256
            }
        }
    }

    private fun ResultRow.toReport() = VisitReport(
        id = this[VisitReportsTable.id],
        visitId = this[VisitReportsTable.visitId],
        version = this[VisitReportsTable.version],
        number = ReportNumber(
            series = this[VisitReportsTable.series],
            year = this[VisitReportsTable.year],
            number = this[VisitReportsTable.number],
            display = this[VisitReportsTable.displayNumber],
        ),
        issuedAt = this[VisitReportsTable.issuedAt].toInstant(),
        issuedBy = this[VisitReportsTable.issuedBy],
        snapshotJson = this[VisitReportsTable.snapshot],
        rendererVersion = this[VisitReportsTable.rendererVersion],
        fileKey = this[VisitReportsTable.fileKey],
        fileSize = this[VisitReportsTable.fileSize],
        fileSha256 = this[VisitReportsTable.fileSha256],
    )

    private companion object {
        const val NUMBER_DIGITS = 4
    }
}
