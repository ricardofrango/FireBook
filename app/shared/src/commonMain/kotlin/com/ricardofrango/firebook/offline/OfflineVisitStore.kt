package com.ricardofrango.firebook.offline

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.offline.db.Outbox
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

/** What a pending change does on the server. */
enum class ChangeKind { OPEN, SAVE_RECORD, ADD_EXTINGUISHER, SUBMIT }

/** A write waiting to be sent: the request to repeat, with the visit version it was made against ([ifMatch]). */
data class OutboxChange(
    val kind: ChangeKind,
    val visitId: String,
    val method: String,
    val path: String,
    val body: String?,
    val ifMatch: Int?,
)

/** An [OutboxChange] in the queue, with how the last attempts went. */
data class OutboxEntry(
    val seq: Long,
    val change: OutboxChange,
    val attempts: Int,
    val lastError: String?,
    val conflict: Boolean,
    /** Refused by the server for good: background passes skip its visit until the user retries. */
    val refused: Boolean = false,
    /** The server's message for that refusal, shown on the "Sincronização" screen. */
    val refusedMessage: String? = null,
)

/** When the offline package was downloaded and the installations it holds. */
data class PackageInfo(val downloadedAt: Instant, val installationIds: Set<String>)

/**
 * The offline package, the visits worked on the device and the queue of changes to send, over [database].
 * Payloads are stored as JSON text, encoded with [json].
 */
class OfflineVisitStore(
    private val database: FireBookDatabase,
    private val json: Json,
    private val clock: Clock = Clock.System,
) {
    private val queries = database.offlineQueries
    private val workshopsSerializer = ListSerializer(WorkshopDto.serializer())
    private val reasonsSerializer = ListSerializer(RejectionReasonDto.serializer())

    /** Replaces the package (meta and installations) with [pkg]. Visits made on the device stay. */
    fun replacePackage(pkg: OfflinePackageResponse) {
        database.transaction {
            queries.deletePackageMeta()
            queries.deleteInstallations()
            queries.upsertPackageMeta(
                downloaded_at = pkg.downloadedAt,
                workshops = json.encodeToString(workshopsSerializer, pkg.workshops),
                rejection_reasons = json.encodeToString(reasonsSerializer, pkg.rejectionReasons),
                signers = json.encodeToString(SignersResponse.serializer(), pkg.signers),
            )
            pkg.installations.forEach { installation ->
                queries.upsertInstallation(
                    installation_id = installation.preparation.installation.id,
                    payload = json.encodeToString(OfflineInstallationDto.serializer(), installation),
                )
            }
        }
    }

    /** The package on the device, or null if none was downloaded. */
    fun packageInfo(): PackageInfo? {
        val meta = queries.selectPackageMeta().executeAsOneOrNull() ?: return null
        val ids = queries.selectInstallations().executeAsList().map { it.installation_id }.toSet()
        return PackageInfo(Instant.parse(meta.downloaded_at), ids)
    }

    fun packageInstallation(installationId: String): OfflineInstallationDto? =
        queries.selectInstallation(installationId).executeAsOneOrNull()
            ?.let { json.decodeFromString(OfflineInstallationDto.serializer(), it.payload) }

    fun workshops(): List<WorkshopDto> =
        queries.selectPackageMeta().executeAsOneOrNull()
            ?.let { json.decodeFromString(workshopsSerializer, it.workshops) }
            .orEmpty()

    fun rejectionReasons(): List<RejectionReasonDto> =
        queries.selectPackageMeta().executeAsOneOrNull()
            ?.let { json.decodeFromString(reasonsSerializer, it.rejection_reasons) }
            .orEmpty()

    /**
     * Who can sign a visit as technician in charge and as coordinator, as the package returned them. Null with no
     * package, or for one downloaded by a build before the signers were kept (until the next download).
     */
    fun signers(): SignersResponse? =
        queries.selectPackageMeta().executeAsOneOrNull()?.signers
            ?.let { json.decodeFromString(SignersResponse.serializer(), it) }

    /** Replaces the package's signers with [signers], fresh from the server; nothing without a package. */
    fun replaceSigners(signers: SignersResponse) {
        queries.updatePackageSigners(json.encodeToString(SignersResponse.serializer(), signers))
    }

    fun visit(id: String): VisitResponse? =
        queries.selectVisit(id).executeAsOneOrNull()?.let { decodeVisit(it.payload) }

    /** Every visit the device holds for [installationId], whatever its status. */
    fun visitsForInstallation(installationId: String): List<VisitResponse> =
        queries.selectVisitsForInstallation(installationId).executeAsList().map { decodeVisit(it.payload) }

    /** The visit of [installationId] still open, if any. */
    fun visitInProgress(installationId: String): VisitResponse? =
        queries.selectVisitsForInstallation(installationId).executeAsList()
            .map { decodeVisit(it.payload) }
            .firstOrNull { it.status == VisitStatus.IN_PROGRESS }

    fun saveVisit(visit: VisitResponse) {
        upsert(visit)
    }

    /**
     * Saves [visit] and queues [change] in one transaction: if either fails, neither is kept.
     *
     * [owner] is the signed-in user making the change. It becomes the visit's owner ([visitOwner]) when the visit has
     * no other change queued; while changes are queued the owner stays the one who made them. Without [owner], the
     * visit keeps its owner, or takes its technician.
     */
    fun saveAndEnqueue(visit: VisitResponse, change: OutboxChange, owner: String? = null) {
        database.transaction {
            val queued = queries.outboxForVisit(visit.id).executeAsList().isNotEmpty()
            val current = queries.selectVisit(visit.id).executeAsOneOrNull()?.opened_by
            upsert(visit, if (queued) current ?: owner else owner ?: current)
            queries.insertOutbox(
                visit_id = change.visitId,
                kind = change.kind.name,
                method = change.method,
                path = change.path,
                body = change.body,
                if_match = change.ifMatch?.toLong(),
                created_at = clock.now().toString(),
            )
        }
    }

    /** The queued changes, oldest first. */
    fun pending(): List<OutboxEntry> = queries.pendingOutbox().executeAsList().map { it.toEntry() }

    fun pendingCount(): Flow<Int> =
        queries.outboxCount().asFlow().mapToOne(Dispatchers.Default).map { it.toInt() }

    fun remove(seq: Long) {
        queries.deleteOutboxEntry(seq)
    }

    /**
     * How many changes a pass can send: those of visits with no change in conflict or refused. The Android scheduler
     * keeps its periodic job only while this is above zero.
     */
    fun sendableCount(): Flow<Int> =
        queries.sendableOutboxCount().asFlow().mapToOne(Dispatchers.Default).map { it.toInt() }

    /** Parks the change: the server refused it for good with [error] (its code) and [message]. */
    fun markRefused(seq: Long, error: String, message: String) {
        queries.markOutboxRefused(error, message, seq)
    }

    /** Lets [visitId]'s refused change be sent again, when the user retries. */
    fun clearRefused(visitId: String) {
        queries.clearOutboxRefused(visitId)
    }

    /** Records a failed attempt, or marks the change as in conflict with the server. */
    fun markFailed(seq: Long, error: String, conflict: Boolean) {
        if (conflict) queries.markOutboxConflict(error, seq) else queries.recordOutboxAttempt(error, seq)
    }

    /**
     * The user whose changes to [visitId] are queued: the sync sends them only while that user is signed in. Null when
     * the device does not hold the visit. '' for a visit saved by a build before the owner was recorded (migration
     * 1.sqm): no user, so its queued changes are sent under nobody.
     */
    fun visitOwner(visitId: String): String? = queries.selectVisit(visitId).executeAsOneOrNull()?.opened_by

    /** The queued changes of [visitId], oldest first. */
    fun pendingFor(visitId: String): List<OutboxEntry> = queries.outboxForVisit(visitId).executeAsList().map { it.toEntry() }

    /**
     * Saves [visit] as the server returned it, unless changes to it are still queued (they were made after what the
     * server holds). Returns whether it was saved. The check and the save are one transaction.
     */
    fun saveSyncedVisit(visit: VisitResponse): Boolean = database.transactionWithResult {
        if (queries.outboxForVisit(visit.id).executeAsList().isNotEmpty()) return@transactionWithResult false
        upsert(visit)
        true
    }

    /**
     * Keeps the device's changes to a visit after a conflict: sets [ifMatchBySeq] on its queued changes, clears their
     * conflict and saves [visit] (the local visit with the versions rebased on the server's) when given, in one
     * transaction.
     */
    fun rebaseVisitChanges(visitId: String, ifMatchBySeq: Map<Long, Int>, visit: VisitResponse?) {
        database.transaction {
            ifMatchBySeq.forEach { (seq, ifMatch) -> queries.updateOutboxIfMatch(ifMatch.toLong(), seq) }
            queries.clearOutboxConflicts(visitId)
            if (visit != null) upsert(visit)
        }
    }

    /** Takes the server's side of a visit: drops its queued changes and replaces the local visit with [serverVisit]. One transaction. */
    fun replaceWithServerVisit(serverVisit: VisitResponse) {
        database.transaction {
            queries.deleteOutboxForVisit(serverVisit.id)
            upsert(serverVisit)
        }
    }

    /** Drops [visitId] from the device: its queued changes and the local visit. One transaction. */
    fun discardVisit(visitId: String) {
        database.transaction {
            queries.deleteOutboxForVisit(visitId)
            queries.deleteVisit(visitId)
        }
    }

    /**
     * Takes back the submission of [visitId] that the server refused for its signatures (a signer who can no longer
     * sign): drops its queued submit and puts the local visit back in progress, without its signers, so the technician
     * concludes it again. What was recorded stays, and so do the signatures: the customer signed on site and is gone;
     * [VisitResponse.submittedBy] stays with them, to tell whose the technician's is.
     * One transaction. Returns whether a submit was dropped.
     */
    fun reopenSubmission(visitId: String): Boolean = database.transactionWithResult {
        val submits = queries.outboxForVisit(visitId).executeAsList().map { it.toEntry() }.filter { it.change.kind == ChangeKind.SUBMIT }
        if (submits.isEmpty()) return@transactionWithResult false
        queries.deleteOutboxEntries(submits.map { it.seq })
        queries.selectVisit(visitId).executeAsOneOrNull()?.let { row ->
            val local = decodeVisit(row.payload)
            upsert(
                local.copy(status = VisitStatus.IN_PROGRESS, submittedAt = null, technicianInChargeId = null, coordinatorId = null, technicianInCharge = null, coordinator = null),
                row.opened_by,
            )
        }
        true
    }

    /**
     * Drops an extinguisher added on the device to [visitId] that the server refused (its number or serial is already
     * used): its queued add, the queued saves of its record, and the extinguisher in the local visit. The visit's other
     * changes stay. One transaction. Returns how many queued changes were dropped.
     */
    fun dropAddedExtinguisher(visitId: String, extinguisherId: String): Int = database.transactionWithResult {
        val rows = queries.outboxForVisit(visitId).executeAsList().map { it.toEntry() }.filter { entry ->
            val change = entry.change
            (change.kind == ChangeKind.ADD_EXTINGUISHER && change.addedExtinguisherId() == extinguisherId) ||
                (change.kind == ChangeKind.SAVE_RECORD && change.path.substringAfterLast('/') == extinguisherId)
        }
        if (rows.isNotEmpty()) queries.deleteOutboxEntries(rows.map { it.seq })
        queries.selectVisit(visitId).executeAsOneOrNull()?.let { row ->
            val local = decodeVisit(row.payload)
            upsert(
                local.copy(
                    extinguishers = local.extinguishers.filterNot { it.id == extinguisherId },
                    blockers = local.blockers.filterNot { it.extinguisherId == extinguisherId },
                ),
                row.opened_by,
            )
        }
        rows.size
    }

    /**
     * True when another extinguisher of [visitId] names [extinguisherId] as the one that replaces it
     * (`replacedById`), in the local visit or in a queued save of its record. Removing [extinguisherId] then would leave
     * that save refused by the server for good (`invalid_replacement`).
     */
    fun namedAsReplacement(visitId: String, extinguisherId: String): Boolean {
        val local = visit(visitId)?.extinguishers.orEmpty()
            .any { it.id != extinguisherId && it.record.replacedById == extinguisherId }
        if (local) return true
        return pendingFor(visitId).any { entry ->
            val change = entry.change
            change.kind == ChangeKind.SAVE_RECORD && change.path.substringAfterLast('/') != extinguisherId &&
                change.body?.let { body ->
                    runCatching { json.decodeFromString(VisitRecordDto.serializer(), body).replacedById }.getOrNull()
                } == extinguisherId
        }
    }

    /**
     * Moves by [delta] the `If-Match` of the queued saves of [extinguisherId] in [visitId] after [afterSeq], and the
     * local version of that extinguisher with them, so the next local save follows. One transaction.
     */
    fun shiftQueuedSaves(visitId: String, extinguisherId: String, afterSeq: Long, delta: Int) {
        database.transaction {
            queries.outboxForVisit(visitId).executeAsList().map { it.toEntry() }
                .filter { it.seq > afterSeq && it.change.kind == ChangeKind.SAVE_RECORD && it.change.path.substringAfterLast('/') == extinguisherId }
                .forEach { entry -> entry.change.ifMatch?.let { queries.updateOutboxIfMatch((it + delta).toLong(), entry.seq) } }
            val local = queries.selectVisit(visitId).executeAsOneOrNull()?.let { decodeVisit(it.payload) } ?: return@transaction
            upsert(local.copy(extinguishers = local.extinguishers.map { if (it.id == extinguisherId) it.copy(version = it.version + delta) else it }))
        }
    }

    /** Adds a line to the sync log, which keeps the latest [SYNC_LOG_KEEP]. */
    fun log(visitId: String, kind: ChangeKind, outcome: String, message: String?) {
        database.transaction {
            queries.insertSyncLog(clock.now().toString(), visitId, kind.name, outcome, message)
            queries.trimSyncLog(SYNC_LOG_KEEP.toLong())
        }
    }

    /** Saves [visit] with [owner], else the owner it has, else its technician. */
    private fun upsert(visit: VisitResponse, owner: String? = null) {
        queries.upsertVisit(
            id = visit.id,
            installation_id = visit.installation.id,
            payload = json.encodeToString(VisitResponse.serializer(), visit),
            opened_by = owner ?: queries.selectVisit(visit.id).executeAsOneOrNull()?.opened_by ?: visit.technician.id,
        )
    }

    private fun decodeVisit(payload: String): VisitResponse = json.decodeFromString(VisitResponse.serializer(), payload)

    private fun Outbox.toEntry() = OutboxEntry(
        seq = seq,
        change = OutboxChange(
            kind = ChangeKind.valueOf(kind),
            visitId = visit_id,
            method = method,
            path = path,
            body = body,
            ifMatch = if_match?.toInt(),
        ),
        attempts = attempts.toInt(),
        lastError = last_error,
        conflict = conflict != 0L,
        refused = refused != 0L,
        refusedMessage = refused_message,
    )

    private companion object {
        const val SYNC_LOG_KEEP = 200
    }
}

/** The client ID of the extinguisher an [ChangeKind.ADD_EXTINGUISHER] change adds, from its `extinguisherId` query. */
internal fun OutboxChange.addedExtinguisherId(): String? =
    if (kind == ChangeKind.ADD_EXTINGUISHER) path.substringAfter("extinguisherId=", "").substringBefore('&').ifEmpty { null } else null
