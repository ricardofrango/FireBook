package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.network.sendOrNull
import com.ricardofrango.firebook.visits.api.VisitResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Why a visit stopped with [SyncState.Failed]. */
enum class FailureReason {
    /** The server once had the visit and no longer does: the user may discard what is on the device. */
    VISIT_GONE,

    /**
     * An extinguisher added on the device was refused because the installation already has one with its number: the
     * user may remove that add ("Remover este extintor"), which drops only it and its records.
     */
    DUPLICATE_NUMBER,

    /** As [DUPLICATE_NUMBER], for its serial number. */
    DUPLICATE_SERIAL,

    /**
     * The submission was refused for its signatures: a chosen technician in charge or coordinator can no longer sign
     * (deactivated, or their signature removed since it was chosen), or no technician signature. A retry is refused
     * the same way: the user concludes the visit again ([SyncEngine.concludeAgain]) and chooses again.
     */
    SIGNERS_REFUSED,

    /** Any other refusal or error: only a retry is offered. */
    OTHER,
}

/** What the server's visit did that the device's changes conflict with; each has its own message. */
enum class ConflictKind {
    /** The visit was changed on the server after the version the device's change was made on. */
    VISIT_CHANGED,

    /** The visit is no longer in progress on the server (concluded or validated). */
    VISIT_NOT_IN_PROGRESS,

    /** Opening the visit: the server already has another visit in progress for the installation. */
    VISIT_IN_PROGRESS,

    /** An extinguisher added on the device is registered in another installation. */
    IN_OTHER_INSTALLATION;

    companion object {
        /** The kind for a 409 [code]; null when the code is not a conflict. */
        fun fromCode(code: String?): ConflictKind? = when (code) {
            ErrorCodes.VISIT_CHANGED -> VISIT_CHANGED
            ErrorCodes.VISIT_NOT_IN_PROGRESS -> VISIT_NOT_IN_PROGRESS
            ErrorCodes.VISIT_IN_PROGRESS -> VISIT_IN_PROGRESS
            ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION -> IN_OTHER_INSTALLATION
            else -> null
        }
    }
}

/** What [SyncEngine.removeAddedExtinguisher] did. */
enum class RemoveAddedResult {
    REMOVED,

    /** Another extinguisher of the visit names it as its replacement: nothing was removed. */
    REPLACES_ANOTHER,

    /** Not the refused extinguisher of the current failure, or not the signed-in user's visit: nothing was removed. */
    NOT_ALLOWED,
}

/** Where the sending of the outbox stands, for the "Sincronização" screens. */
sealed interface SyncState {
    /** Nothing waiting, or the last pass sent everything it could. */
    data object Idle : SyncState

    /** A pass is sending: [done] of [total] changes so far. */
    data class Sending(val done: Int, val total: Int) : SyncState

    /** The server could not be reached; [pending] changes stay on the device until the next try. */
    data class Waiting(val pending: Int) : SyncState

    /**
     * Nothing else to send, and [pending] changes belong to visits of another technician: they stay on the device and
     * are sent when that technician signs in again on it.
     */
    data class HeldForTechnician(val pending: Int) : SyncState

    /**
     * The server refused a change of [visitId]; its later changes wait. For [FailureReason.DUPLICATE_NUMBER] and
     * [FailureReason.DUPLICATE_SERIAL], [extinguisherId] is the extinguisher added on the device that was refused.
     */
    data class Failed(
        val visitId: String,
        val message: String,
        val reason: FailureReason = FailureReason.OTHER,
        val extinguisherId: String? = null,
    ) : SyncState

    /**
     * The server's visit [visitId] changed or moved on ([kind]); the user chooses "Manter a minha versão" or "Ver a
     * versão do servidor".
     */
    data class Conflict(val visitId: String, val kind: ConflictKind = ConflictKind.VISIT_CHANGED) : SyncState
}

/**
 * Sends the outbox of [store] through [client] (base URL and auth already configured).
 *
 * Each visit's changes go in `seq` order, one visit at a time. A visit stops at its first refusal, server error or
 * conflict and the other visits go on; a network failure (no response) stops the pass and keeps every row. The server
 * treats each change as safe to repeat (same visit ID, same record, same extinguisher ID, same submission), so a change
 * sent again after a lost reply is accepted without being applied twice.
 *
 * A visit's changes are sent only while the user who made them ([OfflineVisitStore.visitOwner]) is the one signed in
 * ([signedInUserId]); the others stay queued, reported as [SyncState.HeldForTechnician], and are never sent, changed or
 * dropped under another user.
 *
 * Passes, [keepMine], [useServer], [discardLocal] and [removeAddedExtinguisher] run one at a time.
 */
class SyncEngine(
    private val store: OfflineVisitStore,
    private val client: HttpClient,
    private val json: Json,
    /** The signed-in user's ID when the app already holds it, without asking the server; null otherwise. */
    private val knownUserId: () -> String? = { null },
    /** The ID of the user signed in on the device, or null when none is or it cannot be told now. */
    private val signedInUserId: suspend () -> String?,
) {
    private val _state = MutableStateFlow<SyncState>(SyncState.Idle)
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val running = Mutex()

    /**
     * Sends again the refused changes of the user the app holds, in case the cause was fixed meanwhile (the office
     * corrected the registry): run when the app opens and after each package refresh, moments that reach the server
     * anyway. With no such user, or no refused change of theirs, it asks nothing of the server.
     */
    suspend fun retryRefused() {
        val user = knownUserId() ?: return
        val anyOfMine = db {
            store.pending().filter { it.refused }.map { it.change.visitId }.distinct().any { store.visitOwner(it) == user }
        }
        if (anyOfMine) syncOnce(retryRefused = true)
    }

    /** How many changes wait in the outbox, sendable or not; logout is refused while this is above zero. */
    fun pendingCount(): Flow<Int> = store.pendingCount()

    /**
     * How many changes a pass can send: not those of a visit in conflict or refused, which wait on the user. The Android
     * scheduler keeps its periodic job only while this is above zero.
     */
    fun sendableCount(): Flow<Int> = store.sendableCount()

    /**
     * Runs [block] once no pass, [keepMine] or [useServer] is running. The Android scheduler uses it so that cancelling
     * the periodic job never cancels a pass midway.
     */
    suspend fun <T> whenNotSyncing(block: suspend () -> T): T = running.withLock { block() }

    /**
     * Sends every visit of the signed-in user whose changes are not waiting on the user (a conflict or a refusal).
     *
     * With nothing it may send, the pass asks nothing of the server, not even who is signed in: it reports the
     * conflicts and refusals from the outbox alone. [retryRefused] (the user's "Enviar agora" or "Tentar novamente")
     * sends the user's refused visits again.
     */
    suspend fun syncOnce(retryRefused: Boolean = false) = running.withLock {
        if (!retryRefused) {
            val byVisit = db { store.pending() }.groupBy { it.change.visitId }
            if (byVisit.values.all { it.waitsOnUser() }) return@withLock reportFromOutbox(byVisit)
        }
        // Problems met in this pass come first, conflicts and refusals left from earlier passes after them
        val problems = mutableListOf<SyncState>()
        val earlierProblems = mutableListOf<SyncState>()
        var progress = Progress(total = 0)
        var completed = false
        var held = 0
        // With no known user nothing is sent: the changes wait, as when the server cannot be reached
        val user = signedInUserId() ?: return@withLock waiting()
        try {
            if (retryRefused) {
                val mine = queue(user).mine.keys
                db { mine.forEach { store.clearRefused(it) } }
            }
            val queue = queue(user)
            held = queue.held
            val waitingOnUser = queue.mine.filterValues { it.waitsOnUser() }
            val toSend = queue.mine.filterKeys { it !in waitingOnUser }
            progress = Progress(total = toSend.values.sumOf { it.size })
            earlierProblems += waitingOnUser.map { (visitId, rows) -> problemOf(visitId, rows) }

            for ((visitId, rows) in toSend) {
                when (val outcome = send(visitId, rows, progress)) {
                    VisitOutcome.Sent -> Unit
                    is VisitOutcome.Stopped -> problems += outcome.state
                    VisitOutcome.Offline -> break
                }
            }
            completed = true
        } finally {
            // Also when the pass is cancelled: the state never stays at Sending. A cancelled pass that left changes
            // behind reports them as waiting for the next try.
            withContext(NonCancellable) {
                _state.value = finalState(problems + earlierProblems, offline = progress.offline || !completed, held = held)
            }
        }
    }

    /**
     * Keeps the device's changes to [visitId] after a conflict: reads the server's visit, rewrites the `If-Match` of
     * the visit's queued saves on the server's extinguisher versions, clears the conflict and sends that visit only.
     * If the server cannot be reached, nothing changes.
     */
    suspend fun keepMine(visitId: String) = running.withLock {
        if (!ownedBySignedInUser(visitId)) return@withLock settle()
        val server = when (val read = readServerVisit(visitId)) {
            is ServerRead.Found -> read.visit
            ServerRead.Missing -> null
            ServerRead.Offline -> return@withLock waiting()
            is ServerRead.Refused -> return@withLock run { _state.value = SyncState.Failed(visitId, read.message) }
        }
        val rows = db { store.pendingFor(visitId) }
        if (rows.isEmpty()) return@withLock settle()
        val local = db { store.visit(visitId) }
        // The version each extinguisher will have on the server when the device's next save for it arrives
        val next = server?.extinguishers?.associate { it.id to it.version }.orEmpty().toMutableMap()
        val ifMatchBySeq = mutableMapOf<Long, Int>()
        val rebasedExtinguishers = mutableSetOf<String>()
        rows.filter { it.change.kind == ChangeKind.SAVE_RECORD }.forEach { row ->
            val extinguisherId = row.change.path.substringAfterLast('/')
            val version = next[extinguisherId] ?: return@forEach
            ifMatchBySeq[row.seq] = version
            next[extinguisherId] = version + 1
            rebasedExtinguishers += extinguisherId
        }
        // The local record stays; its version follows the server's, so the next local save carries the right If-Match
        val rebased = local?.copy(
            extinguishers = local.extinguishers.map { e ->
                if (e.id in rebasedExtinguishers) e.copy(version = next.getValue(e.id)) else e
            },
        )
        db { store.rebaseVisitChanges(visitId, ifMatchBySeq, rebased) }
        var outcome: VisitOutcome? = null
        try {
            val fresh = db { store.pendingFor(visitId) }
            outcome = send(visitId, fresh, Progress(total = fresh.size))
        } finally {
            withContext(NonCancellable) {
                _state.value = when (val done = outcome) {
                    VisitOutcome.Sent -> settledState()
                    is VisitOutcome.Stopped -> done.state
                    VisitOutcome.Offline, null -> waitingState()
                }
            }
        }
    }

    /**
     * Takes the server's side of [visitId]: drops its queued changes and replaces the local visit with the server's.
     * If the server cannot be reached, or has no such visit, nothing changes: the device's changes are never dropped
     * without a server visit to replace them. Does nothing unless the visit is still in conflict (the engine reports
     * it, or one of its changes is marked), checked under the lock: a [keepMine] or a pass that settled it meanwhile
     * wins.
     */
    suspend fun useServer(visitId: String) = running.withLock {
        val reported = (_state.value as? SyncState.Conflict)?.visitId == visitId
        if (!reported && db { store.pendingFor(visitId) }.none { it.conflict }) return@withLock
        if (!ownedBySignedInUser(visitId)) return@withLock settle()
        val server = when (val read = readServerVisit(visitId)) {
            is ServerRead.Found -> read.visit
            ServerRead.Missing -> return@withLock run {
                // A visit whose OPEN is still queued never reached the server: its 404 does not mean it was deleted
                val neverCreated = db { store.pendingFor(visitId) }.any { it.change.kind == ChangeKind.OPEN }
                _state.value = if (neverCreated) {
                    SyncState.Failed(visitId, NOT_CREATED_ON_SERVER)
                } else {
                    SyncState.Failed(visitId, MISSING_ON_SERVER, FailureReason.VISIT_GONE)
                }
            }
            ServerRead.Offline -> return@withLock waiting()
            is ServerRead.Refused -> return@withLock run { _state.value = SyncState.Failed(visitId, read.message) }
        }
        db { store.replaceWithServerVisit(server) }
        settle()
    }

    /**
     * Drops [visitId] from the device: its queued changes and the local visit, for a visit the server no longer has.
     * This loses records made on the device, so callers ask the user first. Then the state moves to the next conflict or
     * conflict left, or [SyncState.Idle]. Does nothing unless the engine is still in [SyncState.Failed] with
     * [FailureReason.VISIT_GONE] for [visitId].
     */
    suspend fun discardLocal(visitId: String) = running.withLock {
        val current = _state.value
        if (current !is SyncState.Failed || current.visitId != visitId || current.reason != FailureReason.VISIT_GONE) return@withLock
        if (!ownedBySignedInUser(visitId)) return@withLock settle()
        db { store.discardVisit(visitId) }
        settle()
    }

    /**
     * "Remover este extintor": drops the extinguisher [extinguisherId] added on the device to [visitId] that the server
     * refused as a duplicate, with its queued add and saves; the visit's other changes stay queued. This loses what was
     * recorded on that extinguisher, so callers ask the user first. Does nothing ([RemoveAddedResult.NOT_ALLOWED])
     * unless the engine is still in [SyncState.Failed] with [FailureReason.DUPLICATE_NUMBER] or
     * [FailureReason.DUPLICATE_SERIAL] for that extinguisher and the signed-in user made the visit's changes. Refused
     * ([RemoveAddedResult.REPLACES_ANOTHER]) while another extinguisher of the visit names it as its replacement, in the
     * local visit or a queued save: without it the server would refuse that save for good. Once removed, the state
     * moves to the next conflict, or [SyncState.Idle]; the next pass sends the rest.
     */
    suspend fun removeAddedExtinguisher(visitId: String, extinguisherId: String): RemoveAddedResult = running.withLock {
        val current = _state.value
        if (current !is SyncState.Failed || current.visitId != visitId || current.extinguisherId != extinguisherId) {
            return@withLock RemoveAddedResult.NOT_ALLOWED
        }
        if (current.reason != FailureReason.DUPLICATE_NUMBER && current.reason != FailureReason.DUPLICATE_SERIAL) {
            return@withLock RemoveAddedResult.NOT_ALLOWED
        }
        if (!ownedBySignedInUser(visitId)) return@withLock RemoveAddedResult.NOT_ALLOWED.also { settle() }
        if (db { store.namedAsReplacement(visitId, extinguisherId) }) return@withLock RemoveAddedResult.REPLACES_ANOTHER
        db { store.dropAddedExtinguisher(visitId, extinguisherId) }
        settle()
        RemoveAddedResult.REMOVED
    }

    /**
     * "Concluir de novo": takes back the submission of [visitId] the server refused for its signatures, putting the
     * visit back in progress on the device so the technician concludes it again and chooses who signs. What was
     * recorded stays. Does nothing (false) unless the engine is still in [SyncState.Failed] with
     * [FailureReason.SIGNERS_REFUSED] for [visitId] and the signed-in user made the visit's changes. Then the state
     * moves to the next conflict or refusal, or [SyncState.Idle].
     */
    suspend fun concludeAgain(visitId: String): Boolean = running.withLock {
        val current = _state.value
        if (current !is SyncState.Failed || current.visitId != visitId || current.reason != FailureReason.SIGNERS_REFUSED) return@withLock false
        if (!ownedBySignedInUser(visitId)) return@withLock false.also { settle() }
        val reopened = db { store.reopenSubmission(visitId) }
        settle()
        reopened
    }

    /** True while another extinguisher of [visitId] names [extinguisherId] as its replacement: it cannot be removed. */
    suspend fun replacesAnother(visitId: String, extinguisherId: String): Boolean =
        db { store.namedAsReplacement(visitId, extinguisherId) }

    /** The queued changes split by whose they are: [userId]'s visits, and every other ([PendingChanges.others]). */
    suspend fun pendingChanges(userId: String?): PendingChanges = queue(userId).let { queue ->
        PendingChanges(mine = queue.mine.values.sumOf { it.size }, others = queue.held)
    }

    // Sending

    private class Progress(val total: Int) {
        var done = 0
        var offline = false
    }

    private sealed interface VisitOutcome {
        data object Sent : VisitOutcome
        data class Stopped(val state: SyncState) : VisitOutcome
        data object Offline : VisitOutcome
    }

    private suspend fun send(visitId: String, rows: List<OutboxEntry>, progress: Progress): VisitOutcome {
        // If-Match values moved in this pass after a server reply (see shiftLaterSaves); the store already holds them
        val shifted = mutableMapOf<Long, Int>()
        rows.forEachIndexed { index, row ->
            _state.value = SyncState.Sending(progress.done, progress.total)
            val change = shifted[row.seq]?.let { row.change.copy(ifMatch = it) } ?: row.change
            val response = sendOrNull { request(change) }
            if (response == null) {
                // The server was not reached: keep the row and stop the pass
                progress.offline = true
                return VisitOutcome.Offline
            }
            if (response.status.isSuccess()) {
                val visit = decodeVisit(response)
                db {
                    store.remove(row.seq)
                    store.log(visitId, row.change.kind, OUTCOME_SENT, null)
                    if (visit != null) store.saveSyncedVisit(visit)
                }
                progress.done++
                if (visit != null) shiftLaterSaves(change, visit, rows.drop(index + 1), shifted)
                return@forEachIndexed
            }
            // A refusal (4xx) or a server error (5xx): this visit stops, the others go on
            val error = readError(response)
            val conflictKind = if (response.status == HttpStatusCode.Conflict) ConflictKind.fromCode(error.code) else null
            val conflict = conflictKind != null
            // Refused for good: sending it again would be refused the same way, so it waits for the user
            val refused = !conflict && response.status.isPermanentRefusal()
            val code = error.code ?: "http_${response.status.value}"
            db {
                if (refused) store.markRefused(row.seq, code, error.message) else store.markFailed(row.seq, code, conflict)
                val outcome = when {
                    conflict -> OUTCOME_CONFLICT
                    refused -> OUTCOME_REFUSED
                    else -> OUTCOME_FAILED
                }
                store.log(visitId, row.change.kind, outcome, error.code ?: error.message)
            }
            val duplicate = if (response.status == HttpStatusCode.Conflict) duplicateReason(error.code) else null
            val added = row.change.addedExtinguisherId()
            return VisitOutcome.Stopped(
                when {
                    conflictKind != null -> SyncState.Conflict(visitId, conflictKind)
                    duplicate != null && added != null -> SyncState.Failed(visitId, error.message, duplicate, added)
                    refused && row.change.signersRefused(error.code) -> SyncState.Failed(visitId, error.message, FailureReason.SIGNERS_REFUSED)
                    else -> SyncState.Failed(visitId, error.message)
                },
            )
        }
        return VisitOutcome.Sent
    }

    /**
     * After a save of an extinguisher was accepted, its next queued saves follow the version in the server's reply
     * ([visit]), which is the server's state right after that save. The server does not bump the version when the
     * record it receives equals the stored one, so without this the next save would be refused as `visit_changed`.
     */
    private suspend fun shiftLaterSaves(sent: OutboxChange, visit: VisitResponse, later: List<OutboxEntry>, shifted: MutableMap<Long, Int>) {
        val extinguisherId = sent.savedExtinguisher() ?: return
        val serverVersion = visit.extinguishers.firstOrNull { it.id == extinguisherId }?.version ?: return
        val next = later.firstOrNull { it.change.savedExtinguisher() == extinguisherId } ?: return
        val expected = shifted[next.seq] ?: next.change.ifMatch ?: return
        val delta = serverVersion - expected
        if (delta == 0) return
        db { store.shiftQueuedSaves(sent.visitId, extinguisherId, afterSeq = next.seq - 1, delta = delta) }
        later.filter { it.change.savedExtinguisher() == extinguisherId }.forEach { row ->
            val current = shifted[row.seq] ?: row.change.ifMatch ?: return@forEach
            shifted[row.seq] = current + delta
        }
    }

    private fun OutboxChange.savedExtinguisher(): String? =
        if (kind == ChangeKind.SAVE_RECORD) path.substringAfterLast('/') else null

    private suspend fun request(change: OutboxChange): HttpResponse = client.request(change.path) {
        method = HttpMethod.parse(change.method)
        change.ifMatch?.let { header(HttpHeaders.IfMatch, it.toString()) }
        change.body?.let { setBody(TextContent(it, ContentType.Application.Json)) }
    }

    // Reading the server's visit

    private sealed interface ServerRead {
        data class Found(val visit: VisitResponse) : ServerRead
        data object Missing : ServerRead
        data object Offline : ServerRead
        data class Refused(val message: String) : ServerRead
    }

    private suspend fun readServerVisit(visitId: String): ServerRead {
        val response = sendOrNull { client.get("visits/$visitId") } ?: return ServerRead.Offline
        return when {
            response.status == HttpStatusCode.OK -> decodeVisit(response)?.let { ServerRead.Found(it) } ?: ServerRead.Refused("Unreadable visit")
            response.status == HttpStatusCode.NotFound -> ServerRead.Missing
            else -> ServerRead.Refused(readError(response).message)
        }
    }

    // Results

    private class ServerError(val code: String?, val message: String)

    private suspend fun readError(response: HttpResponse): ServerError {
        val body = runCatching { json.parseToJsonElement(response.bodyAsText()) as? JsonObject }.getOrNull()
        val code = body?.get("code")?.jsonPrimitive?.contentOrNull
        val message = body?.get("message")?.jsonPrimitive?.contentOrNull ?: code ?: response.status.toString()
        return ServerError(code, message)
    }

    private suspend fun decodeVisit(response: HttpResponse): VisitResponse? =
        runCatching { json.decodeFromString(VisitResponse.serializer(), response.bodyAsText()) }.getOrNull()

    /**
     * The first problem (this pass's before earlier conflicts); otherwise [SyncState.Waiting] if the pass went offline,
     * [SyncState.HeldForTechnician] if [held] changes belong to another user, else [SyncState.Idle].
     */
    private suspend fun finalState(problems: List<SyncState>, offline: Boolean, held: Int): SyncState =
        problems.firstOrNull() ?: when {
            offline -> waitingState()
            held > 0 -> SyncState.HeldForTechnician(held)
            else -> SyncState.Idle
        }

    /** [SyncState.Waiting] with the changes left, or [SyncState.Idle] when none are. */
    private suspend fun waitingState(): SyncState =
        db { store.pending().size }.let { pending -> if (pending > 0) SyncState.Waiting(pending) else SyncState.Idle }

    private suspend fun waiting() {
        _state.value = waitingState()
    }

    /** The queued changes by visit: those of [user]'s visits, and how many belong to other users' visits. */
    private class Queue(val mine: Map<String, List<OutboxEntry>>, val held: Int)

    private suspend fun queue(user: String?): Queue = db {
        val byVisit = store.pending().groupBy { it.change.visitId }
        val (mine, others) = byVisit.entries.partition { user != null && store.visitOwner(it.key) == user }
        Queue(mine.associate { it.key to it.value }, others.sumOf { it.value.size })
    }

    private suspend fun ownedBySignedInUser(visitId: String): Boolean {
        val user = signedInUserId() ?: return false
        return db { store.visitOwner(visitId) } == user
    }

    /** True when a visit's changes wait on the user: one of them is in conflict or was refused. */
    private fun List<OutboxEntry>.waitsOnUser(): Boolean = any { it.conflict || it.refused }

    /** The conflict or refusal that [visitId]'s changes ([rows]) wait on. */
    private fun problemOf(visitId: String, rows: List<OutboxEntry>): SyncState =
        if (rows.any { it.conflict }) conflictOf(visitId, rows) else refusalOf(visitId, rows)

    /** The conflict of [visitId], of the kind its first marked change recorded. */
    private fun conflictOf(visitId: String, rows: List<OutboxEntry>): SyncState.Conflict =
        SyncState.Conflict(visitId, ConflictKind.fromCode(rows.firstOrNull { it.conflict }?.lastError) ?: ConflictKind.VISIT_CHANGED)

    /** The refusal of [visitId], as the server gave it when its change was parked. */
    private fun refusalOf(visitId: String, rows: List<OutboxEntry>): SyncState.Failed {
        val row = rows.first { it.refused }
        val message = row.refusedMessage ?: row.lastError.orEmpty()
        val duplicate = duplicateReason(row.lastError)
        val added = row.change.addedExtinguisherId()
        return when {
            duplicate != null && added != null -> SyncState.Failed(visitId, message, duplicate, added)
            row.change.signersRefused(row.lastError) -> SyncState.Failed(visitId, message, FailureReason.SIGNERS_REFUSED)
            else -> SyncState.Failed(visitId, message)
        }
    }

    /** A submission refused with [code] for its signatures: concluding the visit again is the way out. */
    private fun OutboxChange.signersRefused(code: String?): Boolean =
        kind == ChangeKind.SUBMIT && (code == ErrorCodes.INVALID_SIGNER || code == ErrorCodes.MISSING_SIGNATURE)

    /**
     * A pass with nothing to send: the state from the outbox alone. With the user the app holds, another user's
     * visits are held for them; without one (a background pass), every conflict and refusal is reported.
     */
    private suspend fun reportFromOutbox(byVisit: Map<String, List<OutboxEntry>>) {
        val user = knownUserId()
        val (mine, others) = if (user == null) {
            byVisit to emptyMap()
        } else {
            db { byVisit.entries.partition { store.visitOwner(it.key) == user } }
                .let { (m, o) -> m.associate { it.key to it.value } to o.associate { it.key to it.value } }
        }
        _state.value = finalState(mine.map { (visitId, rows) -> problemOf(visitId, rows) }, offline = false, held = others.values.sumOf { it.size })
    }

    /**
     * After a user choice: a conflict or refusal of the signed-in user still left, changes held for another, or
     * [SyncState.Idle].
     */
    private suspend fun settledState(): SyncState {
        val queue = queue(signedInUserId())
        val problems = queue.mine.filterValues { it.waitsOnUser() }.map { (visitId, rows) -> problemOf(visitId, rows) }
        return finalState(problems, offline = false, held = queue.held)
    }

    /**
     * A 4xx the same request would get again: not `401` (the session, renewed by the client), `408` or `429` (the
     * server's load).
     */
    private fun HttpStatusCode.isPermanentRefusal(): Boolean =
        value in 400..499 && this != HttpStatusCode.Unauthorized && this != HttpStatusCode.RequestTimeout && this != HttpStatusCode.TooManyRequests

    private suspend fun settle() {
        _state.value = settledState()
    }

    private fun duplicateReason(code: String?): FailureReason? = when (code) {
        ErrorCodes.EXTINGUISHER_NUMBER_IN_USE -> FailureReason.DUPLICATE_NUMBER
        ErrorCodes.SERIAL_NUMBER_IN_USE -> FailureReason.DUPLICATE_SERIAL
        else -> null
    }

    /** The store blocks; keep it off the caller's thread. */
    private suspend fun <T> db(block: () -> T): T = withContext(Dispatchers.Default) { block() }

    private companion object {
        const val OUTCOME_SENT = "sent"
        const val OUTCOME_CONFLICT = "conflict"
        const val OUTCOME_FAILED = "failed"
        const val OUTCOME_REFUSED = "refused"

        /** useServer on a visit the server does not have: the device keeps it and its changes. */
        const val MISSING_ON_SERVER = "A visita já não existe no servidor; as alterações ficam guardadas no dispositivo"

        /** useServer on a visit whose OPEN never reached the server: the device keeps it and its changes. */
        const val NOT_CREATED_ON_SERVER = "A visita ainda não foi criada no servidor; as alterações ficam guardadas no dispositivo"
    }
}
