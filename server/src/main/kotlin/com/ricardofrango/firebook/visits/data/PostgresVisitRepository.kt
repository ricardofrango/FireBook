package com.ricardofrango.firebook.visits.data

import com.ricardofrango.firebook.auth.data.UsersTable
import com.ricardofrango.firebook.customers.data.InstallationsTable
import com.ricardofrango.firebook.database.toUtc
import com.ricardofrango.firebook.extinguishers.data.ExtinguishersTable
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.domain.DuplicateKeyException
import com.ricardofrango.firebook.visits.domain.PreviousRecord
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.RejectionReason
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitCorrection
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitInProgressException
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitRepository
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.visits.domain.Workshop
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Exposed mappings of V8__maintenance_visits.sql, V9__visit_validation.sql and V10__offline_visits.sql. */
object WorkshopsTable : Table("workshops") {
    val id = javaUUID("id")
    val kind = text("kind")
    val name = text("name")
    val address = text("address").nullable()
    val licensePlate = text("license_plate").nullable()
    val active = bool("active")
    val sortOrder = integer("sort_order")
    override val primaryKey = PrimaryKey(id)
}

object RejectionReasonsTable : Table("rejection_reasons") {
    val code = text("code")
    val name = text("name")
    val component = text("component").nullable()
    val blocking = bool("blocking")
    val active = bool("active")
    val sortOrder = integer("sort_order")
    override val primaryKey = PrimaryKey(code)
}

object VisitsTable : Table("maintenance_visits") {
    val id = javaUUID("id")
    val installationId = javaUUID("installation_id").references(InstallationsTable.id)
    val status = text("status")
    val workshopId = javaUUID("workshop_id").references(WorkshopsTable.id)
    val technicianId = javaUUID("technician_id").references(UsersTable.id)
    val openedAt = timestampWithTimeZone("opened_at")
    val visitDate = date("visit_date")
    val contactsConfirmed = bool("contacts_confirmed")
    val submittedAt = timestampWithTimeZone("submitted_at").nullable()
    val submittedBy = javaUUID("submitted_by").references(UsersTable.id).nullable()
    val technicianSignature = text("technician_signature").nullable()
    val coordinatorSignature = text("coordinator_signature").nullable()
    val coordinatorName = text("coordinator_name").nullable()
    val customerSignature = text("customer_signature").nullable()
    val customerName = text("customer_name").nullable()
    val technicianInChargeId = javaUUID("technician_in_charge_id").references(UsersTable.id).nullable()
    val coordinatorId = javaUUID("coordinator_id").references(UsersTable.id).nullable()
    val validatedAt = timestampWithTimeZone("validated_at").nullable()
    val validatedBy = javaUUID("validated_by").references(UsersTable.id).nullable()
    val updatedAt = timestampWithTimeZone("updated_at")
    val updatedBy = javaUUID("updated_by").references(UsersTable.id)
    override val primaryKey = PrimaryKey(id)
}

object VisitCorrectionsTable : Table("visit_corrections") {
    val id = javaUUID("id")
    val visitId = javaUUID("visit_id").references(VisitsTable.id)
    val extinguisherId = javaUUID("extinguisher_id").references(ExtinguishersTable.id)
    val reason = text("reason")
    val correctedAt = timestampWithTimeZone("corrected_at")
    val correctedBy = javaUUID("corrected_by").references(UsersTable.id)
    val previousRecord = text("previous_record")
    override val primaryKey = PrimaryKey(id)
}

object VisitExtinguishersTable : Table("visit_extinguishers") {
    val visitId = javaUUID("visit_id").references(VisitsTable.id)
    val extinguisherId = javaUUID("extinguisher_id").references(ExtinguishersTable.id)
    val sortOrder = integer("sort_order")
    val addedOnSite = bool("added_on_site")
    val plannedOperations = text("planned_operations")
    val pressureBar = decimal("pressure_bar", 6, 2).nullable()
    val finalWeightKg = decimal("final_weight_kg", 8, 2).nullable()
    val powderBatch = text("powder_batch").nullable()
    val lastHydraulicTestOn = date("last_hydraulic_test_on").nullable()
    val lastChargeOn = date("last_charge_on").nullable()
    val checks = text("checks")
    val conditions = text("conditions")
    val conditionsNote = text("conditions_note").nullable()
    val operations = text("operations")
    val replacedParts = text("replaced_parts").nullable()
    val observations = text("observations").nullable()
    val result = text("result").nullable()
    val rejections = text("rejections")
    val operationalOnSite = bool("operational_on_site").nullable()
    val outcome = text("outcome").nullable()
    val replacedBy = javaUUID("replaced_by").references(ExtinguishersTable.id).nullable()
    val updatedAt = timestampWithTimeZone("updated_at").nullable()
    val updatedBy = javaUUID("updated_by").references(UsersTable.id).nullable()
    val version = integer("version")
    override val primaryKey = PrimaryKey(visitId, extinguisherId)
}

/** How a rejection is kept in the `rejections` JSON column. */
@Serializable
private data class StoredRejection(val reasonCode: String, val component: String? = null, val description: String? = null, val action: RecommendedAction? = null)

/** How the record before a correction is kept in `visit_corrections.previous_record`. */
@Serializable
private data class StoredRecord(
    val pressureBar: Double? = null,
    val finalWeightKg: Double? = null,
    val powderBatch: String? = null,
    val lastHydraulicTestOn: String? = null,
    val lastChargeOn: String? = null,
    val checks: Map<CheckCode, CheckValue> = emptyMap(),
    val conditions: Map<ConditionCode, CheckValue> = emptyMap(),
    val conditionsNote: String? = null,
    val operations: Set<VisitOperation> = emptySet(),
    val replacedParts: String? = null,
    val observations: String? = null,
    val result: VisitResult? = null,
    val rejections: List<StoredRejection> = emptyList(),
    val operationalOnSite: Boolean? = null,
    val outcome: QuickOutcome? = null,
    val replacedById: String? = null,
)

private fun VisitRecord.stored() = StoredRecord(
    pressureBar, finalWeightKg, powderBatch, lastHydraulicTestOn?.toString(), lastChargeOn?.toString(), checks, conditions, conditionsNote,
    operations, replacedParts, observations, result, rejections.map { StoredRejection(it.reasonCode, it.component, it.description, it.action) },
    operationalOnSite, outcome, replacedById?.toString(),
)

private fun StoredRecord.toRecord() = VisitRecord(
    pressureBar, finalWeightKg, powderBatch, lastHydraulicTestOn?.let(LocalDate::parse), lastChargeOn?.let(LocalDate::parse), checks, conditions,
    conditionsNote, operations, replacedParts, observations, result, rejections.map { Rejection(it.reasonCode, it.component, it.description, it.action) },
    operationalOnSite, outcome, replacedById?.let(UUID::fromString),
)

private val json = Json { ignoreUnknownKeys = true }

class PostgresVisitRepository(private val database: Database) : VisitRepository {

    override fun workshops(): List<Workshop> = transaction(database) {
        WorkshopsTable.selectAll().where { WorkshopsTable.active eq true }.orderBy(WorkshopsTable.sortOrder).map {
            Workshop(
                it[WorkshopsTable.id], if (it[WorkshopsTable.kind] == "mobile") WorkshopKind.MOBILE else WorkshopKind.FIXED,
                it[WorkshopsTable.name], it[WorkshopsTable.address], it[WorkshopsTable.licensePlate],
            )
        }
    }

    override fun rejectionReasons(): List<RejectionReason> = transaction(database) {
        RejectionReasonsTable.selectAll().where { RejectionReasonsTable.active eq true }.orderBy(RejectionReasonsTable.sortOrder).map {
            RejectionReason(it[RejectionReasonsTable.code], it[RejectionReasonsTable.name], it[RejectionReasonsTable.component], it[RejectionReasonsTable.blocking])
        }
    }

    override fun findById(id: UUID): Visit? = transaction(database) {
        VisitsTable.selectAll().where { VisitsTable.id eq id }.singleOrNull()?.toVisit()
    }

    override fun findInProgress(installationId: UUID): Visit? = transaction(database) {
        VisitsTable.selectAll().where { (VisitsTable.installationId eq installationId) and (VisitsTable.status eq STATUS_IN_PROGRESS) }
            .singleOrNull()?.toVisit()
    }

    override fun findSubmitted(): List<Visit> = transaction(database) {
        VisitsTable.selectAll().where { VisitsTable.status eq STATUS_SUBMITTED }.orderBy(VisitsTable.submittedAt).map { it.toVisit() }
    }

    override fun countSubmitted(): Int = transaction(database) {
        VisitsTable.selectAll().where { VisitsTable.status eq STATUS_SUBMITTED }.count().toInt()
    }

    override fun extinguishers(visitId: UUID): List<VisitExtinguisher> = transaction(database) {
        VisitExtinguishersTable.selectAll().where { VisitExtinguishersTable.visitId eq visitId }
            .orderBy(VisitExtinguishersTable.sortOrder).map { it.toVisitExtinguisher() }
    }

    override fun validatedVisitsOf(extinguisherId: UUID): List<Pair<Visit, VisitExtinguisher>> = transaction(database) {
        (VisitExtinguishersTable innerJoin VisitsTable).selectAll()
            .where { (VisitExtinguishersTable.extinguisherId eq extinguisherId) and (VisitsTable.status eq STATUS_VALIDATED) }
            .orderBy(VisitsTable.visitDate to SortOrder.DESC, VisitsTable.validatedAt to SortOrder.DESC)
            .map { it.toVisit() to it.toVisitExtinguisher() }
    }

    override fun previousRecords(extinguisherIds: Collection<UUID>): Map<UUID, PreviousRecord> = transaction(database) {
        if (extinguisherIds.isEmpty()) return@transaction emptyMap()
        (VisitExtinguishersTable innerJoin VisitsTable).selectAll()
            .where { (VisitExtinguishersTable.extinguisherId inList extinguisherIds) and (VisitsTable.status eq STATUS_VALIDATED) }
            .orderBy(VisitsTable.visitDate to SortOrder.DESC, VisitsTable.validatedAt to SortOrder.DESC)
            .map { it[VisitExtinguishersTable.extinguisherId] to PreviousRecord(it[VisitsTable.visitDate], it.toRecord()) }
            // The first row of each extinguisher is its latest visit
            .distinctBy { it.first }
            .toMap()
    }

    override fun create(visit: Visit, extinguishers: List<VisitExtinguisher>) {
        try {
            transaction(database) {
                VisitsTable.insert { it.fill(visit) }
                VisitExtinguishersTable.batchInsert(extinguishers) { row -> fill(row) }
            }
        } catch (e: ExposedSQLException) {
            // The unique index on visits in progress: another visit was opened at the same time
            if (e.sqlState == UNIQUE_VIOLATION) throw VisitInProgressException()
            throw e
        }
    }

    override fun addExtinguisher(extinguisher: VisitExtinguisher) {
        transaction(database) { VisitExtinguishersTable.insert { it.fill(extinguisher) } }
    }

    override fun saveRecord(visitId: UUID, extinguisherId: UUID, record: VisitRecord, at: Instant, by: UUID, expectedVersion: Int?): Boolean =
        transaction(database) {
            val row = (VisitExtinguishersTable.visitId eq visitId) and (VisitExtinguishersTable.extinguisherId eq extinguisherId)
            // The version check and the write are one statement, so two saves over the same version cannot both win
            val where = if (expectedVersion == null) row else row and (VisitExtinguishersTable.version eq expectedVersion)
            VisitExtinguishersTable.update({ where }) {
                it.fillRecord(record)
                it[updatedAt] = at.toUtc()
                it[updatedBy] = by
                it[version] = version + 1
            } > 0
        }

    override fun correctRecord(correction: VisitCorrection, record: VisitRecord) {
        transaction(database) {
            VisitCorrectionsTable.insert {
                it[id] = correction.id
                it[visitId] = correction.visitId
                it[extinguisherId] = correction.extinguisherId
                it[reason] = correction.reason
                it[correctedAt] = correction.correctedAt.toUtc()
                it[correctedBy] = correction.correctedBy
                it[previousRecord] = json.encodeToString(correction.previous.stored())
            }
            VisitExtinguishersTable.update({ (VisitExtinguishersTable.visitId eq correction.visitId) and (VisitExtinguishersTable.extinguisherId eq correction.extinguisherId) }) {
                it.fillRecord(record)
                it[updatedAt] = correction.correctedAt.toUtc()
                it[updatedBy] = correction.correctedBy
                it[version] = version + 1
            }
        }
    }

    override fun corrections(visitId: UUID): List<VisitCorrection> = transaction(database) {
        VisitCorrectionsTable.selectAll().where { VisitCorrectionsTable.visitId eq visitId }.orderBy(VisitCorrectionsTable.correctedAt).map {
            VisitCorrection(
                id = it[VisitCorrectionsTable.id], visitId = it[VisitCorrectionsTable.visitId], extinguisherId = it[VisitCorrectionsTable.extinguisherId],
                reason = it[VisitCorrectionsTable.reason], correctedAt = it[VisitCorrectionsTable.correctedAt].toInstant(),
                correctedBy = it[VisitCorrectionsTable.correctedBy], previous = json.decodeFromString<StoredRecord>(it[VisitCorrectionsTable.previousRecord]).toRecord(),
            )
        }
    }

    override fun update(visit: Visit) {
        transaction(database) { VisitsTable.update({ VisitsTable.id eq visit.id }) { it.fill(visit) } }
    }

    override fun <T> withVisitLocked(visitId: UUID, block: () -> T): T = try {
        transaction(database) {
            // SELECT … FOR UPDATE: a second write to this visit waits here until the first one commits
            VisitsTable.select(VisitsTable.id).where { VisitsTable.id eq visitId }.forUpdate().toList()
            block()
        }
    } catch (e: ExposedSQLException) {
        if (e.sqlState == UNIQUE_VIOLATION) throw DuplicateKeyException(e)
        throw e
    }

    private fun UpdateBuilder<*>.fill(visit: Visit) {
        this[VisitsTable.id] = visit.id
        this[VisitsTable.installationId] = visit.installationId
        this[VisitsTable.status] = STATUSES.getValue(visit.status)
        this[VisitsTable.workshopId] = visit.workshopId
        this[VisitsTable.technicianId] = visit.technicianId
        this[VisitsTable.openedAt] = visit.openedAt.toUtc()
        this[VisitsTable.visitDate] = visit.visitDate
        this[VisitsTable.contactsConfirmed] = visit.contactsConfirmed
        this[VisitsTable.submittedAt] = visit.submittedAt?.toUtc()
        this[VisitsTable.submittedBy] = visit.submittedBy
        this[VisitsTable.technicianSignature] = visit.signatures?.technician
        this[VisitsTable.coordinatorSignature] = visit.signatures?.coordinator
        this[VisitsTable.coordinatorName] = visit.signatures?.coordinatorName
        this[VisitsTable.customerSignature] = visit.signatures?.customer
        this[VisitsTable.customerName] = visit.signatures?.customerName
        this[VisitsTable.technicianInChargeId] = visit.technicianInChargeId
        this[VisitsTable.coordinatorId] = visit.coordinatorId
        this[VisitsTable.validatedAt] = visit.validatedAt?.toUtc()
        this[VisitsTable.validatedBy] = visit.validatedBy
        this[VisitsTable.updatedAt] = visit.updatedAt.toUtc()
        this[VisitsTable.updatedBy] = visit.updatedBy
    }

    private fun UpdateBuilder<*>.fill(row: VisitExtinguisher) {
        this[VisitExtinguishersTable.visitId] = row.visitId
        this[VisitExtinguishersTable.extinguisherId] = row.extinguisherId
        this[VisitExtinguishersTable.sortOrder] = row.sortOrder
        this[VisitExtinguishersTable.addedOnSite] = row.addedOnSite
        this[VisitExtinguishersTable.plannedOperations] = json.encodeToString(row.plannedOperations)
        this[VisitExtinguishersTable.updatedAt] = row.updatedAt?.toUtc()
        this[VisitExtinguishersTable.updatedBy] = row.updatedBy
        this[VisitExtinguishersTable.version] = row.version
        fillRecord(row.record)
    }

    private fun UpdateBuilder<*>.fillRecord(record: VisitRecord) {
        this[VisitExtinguishersTable.pressureBar] = record.pressureBar?.let(BigDecimal::valueOf)
        this[VisitExtinguishersTable.finalWeightKg] = record.finalWeightKg?.let(BigDecimal::valueOf)
        this[VisitExtinguishersTable.powderBatch] = record.powderBatch
        this[VisitExtinguishersTable.lastHydraulicTestOn] = record.lastHydraulicTestOn
        this[VisitExtinguishersTable.lastChargeOn] = record.lastChargeOn
        this[VisitExtinguishersTable.checks] = json.encodeToString(record.checks)
        this[VisitExtinguishersTable.conditions] = json.encodeToString(record.conditions)
        this[VisitExtinguishersTable.conditionsNote] = record.conditionsNote
        this[VisitExtinguishersTable.operations] = json.encodeToString(record.operations)
        this[VisitExtinguishersTable.replacedParts] = record.replacedParts
        this[VisitExtinguishersTable.observations] = record.observations
        this[VisitExtinguishersTable.result] = record.result?.let { if (it == VisitResult.APPROVED) "approved" else "rejected" }
        this[VisitExtinguishersTable.rejections] = json.encodeToString(record.rejections.map { StoredRejection(it.reasonCode, it.component, it.description, it.action) })
        this[VisitExtinguishersTable.operationalOnSite] = record.operationalOnSite
        this[VisitExtinguishersTable.outcome] = record.outcome?.let { OUTCOMES.getValue(it) }
        this[VisitExtinguishersTable.replacedBy] = record.replacedById
    }

    private fun ResultRow.toVisit() = Visit(
        id = this[VisitsTable.id],
        installationId = this[VisitsTable.installationId],
        status = STATUSES.entries.first { it.value == this[VisitsTable.status] }.key,
        workshopId = this[VisitsTable.workshopId],
        technicianId = this[VisitsTable.technicianId],
        openedAt = this[VisitsTable.openedAt].toInstant(),
        visitDate = this[VisitsTable.visitDate],
        contactsConfirmed = this[VisitsTable.contactsConfirmed],
        submittedAt = this[VisitsTable.submittedAt]?.toInstant(),
        submittedBy = this[VisitsTable.submittedBy],
        signatures = this[VisitsTable.technicianSignature]?.let { technician ->
            VisitSignatures(
                technician, this[VisitsTable.coordinatorSignature], this[VisitsTable.coordinatorName],
                this[VisitsTable.customerSignature].orEmpty(), this[VisitsTable.customerName].orEmpty(),
            )
        },
        technicianInChargeId = this[VisitsTable.technicianInChargeId],
        coordinatorId = this[VisitsTable.coordinatorId],
        validatedAt = this[VisitsTable.validatedAt]?.toInstant(),
        validatedBy = this[VisitsTable.validatedBy],
        updatedAt = this[VisitsTable.updatedAt].toInstant(),
        updatedBy = this[VisitsTable.updatedBy],
    )

    private fun ResultRow.toVisitExtinguisher() = VisitExtinguisher(
        visitId = this[VisitExtinguishersTable.visitId],
        extinguisherId = this[VisitExtinguishersTable.extinguisherId],
        sortOrder = this[VisitExtinguishersTable.sortOrder],
        addedOnSite = this[VisitExtinguishersTable.addedOnSite],
        plannedOperations = json.decodeFromString<Set<VisitOperation>>(this[VisitExtinguishersTable.plannedOperations]),
        record = toRecord(),
        updatedAt = this[VisitExtinguishersTable.updatedAt]?.toInstant(),
        updatedBy = this[VisitExtinguishersTable.updatedBy],
        version = this[VisitExtinguishersTable.version],
    )

    private fun ResultRow.toRecord() = VisitRecord(
        pressureBar = this[VisitExtinguishersTable.pressureBar]?.toDouble(),
        finalWeightKg = this[VisitExtinguishersTable.finalWeightKg]?.toDouble(),
        powderBatch = this[VisitExtinguishersTable.powderBatch],
        lastHydraulicTestOn = this[VisitExtinguishersTable.lastHydraulicTestOn],
        lastChargeOn = this[VisitExtinguishersTable.lastChargeOn],
        checks = json.decodeFromString<Map<CheckCode, CheckValue>>(this[VisitExtinguishersTable.checks]),
        conditions = json.decodeFromString<Map<ConditionCode, CheckValue>>(this[VisitExtinguishersTable.conditions]),
        conditionsNote = this[VisitExtinguishersTable.conditionsNote],
        operations = json.decodeFromString<Set<VisitOperation>>(this[VisitExtinguishersTable.operations]),
        replacedParts = this[VisitExtinguishersTable.replacedParts],
        observations = this[VisitExtinguishersTable.observations],
        result = this[VisitExtinguishersTable.result]?.let { if (it == "approved") VisitResult.APPROVED else VisitResult.REJECTED },
        rejections = json.decodeFromString<List<StoredRejection>>(this[VisitExtinguishersTable.rejections])
            .map { Rejection(it.reasonCode, it.component, it.description, it.action) },
        operationalOnSite = this[VisitExtinguishersTable.operationalOnSite],
        outcome = this[VisitExtinguishersTable.outcome]?.let { id -> OUTCOMES.entries.first { it.value == id }.key },
        replacedById = this[VisitExtinguishersTable.replacedBy],
    )

    private companion object {
        const val UNIQUE_VIOLATION = "23505"
        const val STATUS_IN_PROGRESS = "in_progress"
        const val STATUS_SUBMITTED = "submitted"
        const val STATUS_VALIDATED = "validated"
        val STATUSES = mapOf(VisitStatus.IN_PROGRESS to STATUS_IN_PROGRESS, VisitStatus.SUBMITTED to STATUS_SUBMITTED, VisitStatus.VALIDATED to STATUS_VALIDATED)
        val OUTCOMES = mapOf(
            QuickOutcome.NOT_FOUND to "not_found",
            QuickOutcome.INACCESSIBLE to "inaccessible",
            QuickOutcome.REMOVED_TO_WORKSHOP to "removed_to_workshop",
            QuickOutcome.REPLACED to "replaced",
        )
    }
}
