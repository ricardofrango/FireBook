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

/** Where the sending of the outbox stands, for the "Sincronização" screens. */
sealed interface SyncState {
    /** Nothing waiting, or the last pass sent everything it could. */
    data object Idle : SyncState

    /** A pass is sending: [done] of [total] changes so far. */
    data class Sending(val done: Int, val total: Int) : SyncState

    /** The server could not be reached; [pending] changes stay on the device until the next try. */
    data class Waiting(val pending: Int) : SyncState

    /** The server refused a change of [visitId]; its later changes wait. */
    data class Failed(val visitId: String, val message: String) : SyncState

    /** The server's visit [visitId] changed or moved on; the user chooses "Manter a minha versão" or "Ver a versão do servidor". */
    data class Conflict(val visitId: String) : SyncState
}

/**
 * Sends the outbox of [store] through [client] (base URL and auth already configured).
 *
 * Each visit's changes go in `seq` order, one visit at a time. A visit stops at its first refusal or conflict and the
 * other visits go on; a network failure stops the pass and keeps every row. The server treats each change as safe to
 * repeat (same visit ID, same record, same extinguisher ID, same submission), so a change sent again after a lost reply
 * is accepted without being applied twice.
 *
 * Passes, [keepMine] and [useServer] run one at a time.
 */
class SyncEngine(
    private val store: OfflineVisitStore,
    private val client: HttpClient,
    private val json: Json,
) {
    private val _state = MutableStateFlow<SyncState>(SyncState.Idle)
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private val running = Mutex()

    /** How many changes wait in the outbox; the Android scheduler keeps its periodic job while this is above zero. */
    fun pendingCount(): Flow<Int> = store.pendingCount()

    /** Sends every visit whose changes are not waiting on a conflict. */
    suspend fun syncOnce() = running.withLock {
        val byVisit = db { store.pending() }.groupBy { it.change.visitId }
        val conflicts = byVisit.filterValues { rows -> rows.any { it.conflict } }.keys
        val toSend = byVisit.filterKeys { it !in conflicts }
        val progress = Progress(total = toSend.values.sumOf { it.size })
        val problems = mutableListOf<SyncState>()
        problems += byVisit.keys.filter { it in conflicts }.map { SyncState.Conflict(it) }

        for ((visitId, rows) in toSend) {
            when (val outcome = send(visitId, rows, progress)) {
                VisitOutcome.Sent -> Unit
                is VisitOutcome.Stopped -> problems += outcome.state
                VisitOutcome.Offline -> break
            }
        }
        _state.value = finalState(problems, progress.offline)
    }

    /**
     * Keeps the device's changes to [visitId] after a conflict: reads the server's visit, rewrites the `If-Match` of
     * the visit's queued saves on the server's extinguisher versions, clears the conflict and sends that visit only.
     * If the server cannot be reached, nothing changes.
     */
    suspend fun keepMine(visitId: String) = running.withLock {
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
        val fresh = db { store.pendingFor(visitId) }
        val progress = Progress(total = fresh.size)
        _state.value = when (val outcome = send(visitId, fresh, progress)) {
            VisitOutcome.Sent -> finalState(otherConflicts(), offline = false)
            is VisitOutcome.Stopped -> outcome.state
            VisitOutcome.Offline -> waitingState()
        }
    }

    /**
     * Takes the server's side of [visitId]: drops its queued changes and replaces the local visit with the server's
     * (or removes it, when the server has no such visit). If the server cannot be reached, nothing changes.
     */
    suspend fun useServer(visitId: String) = running.withLock {
        val server = when (val read = readServerVisit(visitId)) {
            is ServerRead.Found -> read.visit
            ServerRead.Missing -> null
            ServerRead.Offline -> return@withLock waiting()
            is ServerRead.Refused -> return@withLock run { _state.value = SyncState.Failed(visitId, read.message) }
        }
        db { store.replaceWithServerVisit(visitId, server) }
        settle()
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
        for (row in rows) {
            _state.value = SyncState.Sending(progress.done, progress.total)
            val response = sendOrNull { request(row.change) }
            if (response == null || response.status.value >= 500) {
                // Not refused: the server was not reached or could not answer. Keep the row and stop the pass.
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
                continue
            }
            val error = readError(response)
            val conflict = response.status == HttpStatusCode.Conflict && error.code in CONFLICT_CODES
            db {
                store.markFailed(row.seq, error.code ?: "http_${response.status.value}", conflict)
                store.log(visitId, row.change.kind, if (conflict) OUTCOME_CONFLICT else OUTCOME_FAILED, error.code ?: error.message)
            }
            return VisitOutcome.Stopped(if (conflict) SyncState.Conflict(visitId) else SyncState.Failed(visitId, error.message))
        }
        return VisitOutcome.Sent
    }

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
            response.status.value >= 500 -> ServerRead.Offline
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

    /** The first conflict or refusal; otherwise [SyncState.Waiting] if the pass went offline, else [SyncState.Idle]. */
    private suspend fun finalState(problems: List<SyncState>, offline: Boolean): SyncState =
        problems.firstOrNull() ?: if (offline) waitingState() else SyncState.Idle

    private suspend fun waitingState(): SyncState = SyncState.Waiting(db { store.pending().size })

    private suspend fun waiting() {
        _state.value = waitingState()
    }

    private suspend fun otherConflicts(): List<SyncState> =
        db { store.pending() }.filter { it.conflict }.map { it.change.visitId }.distinct().map { SyncState.Conflict(it) }

    /** After a user choice: a conflict still left elsewhere, or [SyncState.Idle]. */
    private suspend fun settle() {
        _state.value = finalState(otherConflicts(), offline = false)
    }

    /** The store blocks; keep it off the caller's thread. */
    private suspend fun <T> db(block: () -> T): T = withContext(Dispatchers.Default) { block() }

    private companion object {
        const val OUTCOME_SENT = "sent"
        const val OUTCOME_CONFLICT = "conflict"
        const val OUTCOME_FAILED = "failed"

        /** The 409 codes that need the user's choice; any other refusal is a failure. */
        val CONFLICT_CODES = setOf(
            ErrorCodes.VISIT_CHANGED,
            ErrorCodes.VISIT_IN_PROGRESS,
            ErrorCodes.VISIT_NOT_IN_PROGRESS,
            ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION,
        )
    }
}
