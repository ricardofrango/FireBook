package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.ExtinguisherElsewhereResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitExtinguisherDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.api.WorkshopDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SyncEngineTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val database = FireBookDatabase(driver)
    private val store = OfflineVisitStore(database, ApiJson)

    /** A request the fake server received. */
    private data class Sent(val method: String, val path: String, val query: String, val ifMatch: String?, val body: String?)

    private val sent = mutableListOf<Sent>()

    /** The user signed in on the device; the fixtures' visits are opened by "u1". */
    private var signedIn: String? = "u1"

    /** The user the app already has in memory, without asking the server; null as in a background pass. */
    private var known: String? = null

    /** How many times the engine asked who is signed in: in the app, that can be a request (`GET auth/me`). */
    private var lookups = 0
    private var server: MockRequestHandleScope.(Sent) -> HttpResponseData = { error("no server reply set for $it") }

    private fun engine(): SyncEngine {
        val mock = MockEngine { request -> sent.toSent(request).let { server(it) } }
        val client = HttpClient(mock) {
            expectSuccess = false
            defaultRequest { url("https://api.test/") }
        }
        return SyncEngine(store, client, ApiJson, knownUserId = { known }) { lookups++; signedIn }
    }

    private fun MutableList<Sent>.toSent(request: HttpRequestData): Sent {
        val body = (request.body as? TextContent)?.text ?: (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString()
        return Sent(
            request.method.value,
            request.url.encodedPath.removePrefix("/"),
            request.url.encodedQuery,
            request.headers[HttpHeaders.IfMatch],
            body,
        ).also { add(it) }
    }

    private fun MockRequestHandleScope.visitReply(visit: VisitResponse, status: HttpStatusCode = HttpStatusCode.OK) = respond(
        ApiJson.encodeToString(VisitResponse.serializer(), visit), status,
        headersOf(HttpHeaders.ContentType, "application/json"),
    )

    private fun MockRequestHandleScope.errorReply(status: HttpStatusCode, code: String) = respond(
        ApiJson.encodeToString(ErrorResponse.serializer(), ErrorResponse(code, "refused: $code")), status,
        headersOf(HttpHeaders.ContentType, "application/json"),
    )

    // Fixtures

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")

    private fun extinguisher(id: String, version: Int = 0, pressure: Double? = null) = VisitExtinguisherDto(
        id = id, number = "N-$id", agent = ExtinguisherAgent.entries.first(),
        status = VisitExtinguisherStatus.PLANNED, record = VisitRecordDto(pressureBar = pressure), version = version,
    )

    private fun visit(id: String, status: VisitStatus = VisitStatus.IN_PROGRESS, vararg extinguishers: VisitExtinguisherDto) = VisitResponse(
        id = id,
        installation = VisitInstallationDto("i-$id", "Inst $id", "c1", "Cliente", "100"),
        status = status,
        workshop = workshop,
        technician = UserRefDto("u1", "Tecnico"),
        openedAt = "2026-11-25T10:00:00Z",
        visitDate = "2026-11-25",
        extinguishers = extinguishers.toList().ifEmpty { listOf(extinguisher("e1")) },
        blockers = emptyList(),
        rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
    )

    private fun open(visitId: String) =
        OutboxChange(ChangeKind.OPEN, visitId, "POST", "installations/i-$visitId/visits", """{"open":"$visitId"}""", ifMatch = null)

    private fun save(visitId: String, extinguisherId: String, ifMatch: Int, pressure: Double) = OutboxChange(
        ChangeKind.SAVE_RECORD, visitId, "PUT", "visits/$visitId/extinguishers/$extinguisherId", """{"pressureBar":$pressure}""", ifMatch,
    )

    private fun add(visitId: String, extinguisherId: String) = OutboxChange(
        ChangeKind.ADD_EXTINGUISHER, visitId, "POST", "visits/$visitId/extinguishers?extinguisherId=$extinguisherId", """{"number":"9"}""", null,
    )

    private fun submit(visitId: String) = OutboxChange(ChangeKind.SUBMIT, visitId, "POST", "visits/$visitId/submit", """{"s":1}""", null)

    private fun enqueue(vararg changes: OutboxChange) =
        changes.forEach { store.saveAndEnqueue(store.visit(it.visitId) ?: visit(it.visitId), it) }

    private fun pendingFor(visitId: String) = store.pending().filter { it.change.visitId == visitId }

    @Test
    fun sendsInOrder_andEmptiesTheOutbox() = runTest {
        enqueue(open("v1"), save("v1", "e1", 0, 5.0), open("v2"), save("v1", "e1", 1, 6.0), submit("v1"))
        val serverV1 = visit("v1", VisitStatus.SUBMITTED, extinguisher("e1", version = 2, pressure = 6.0))
        val serverV2 = visit("v2")
        server = { request ->
            when {
                request.path.contains("v2") -> visitReply(serverV2)
                // A save moves e1 to the version after the one it was based on
                request.method == "PUT" -> visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = request.ifMatch!!.toInt() + 1)))
                else -> visitReply(serverV1)
            }
        }

        val engine = engine()
        engine.syncOnce()

        val v1 = sent.filter { it.path.contains("v1") }
        assertEquals(
            listOf(
                Sent("POST", "installations/i-v1/visits", "", null, """{"open":"v1"}"""),
                Sent("PUT", "visits/v1/extinguishers/e1", "", "0", """{"pressureBar":5.0}"""),
                Sent("PUT", "visits/v1/extinguishers/e1", "", "1", """{"pressureBar":6.0}"""),
                Sent("POST", "visits/v1/submit", "", null, """{"s":1}"""),
            ),
            v1,
        )
        assertEquals(listOf(Sent("POST", "installations/i-v2/visits", "", null, """{"open":"v2"}""")), sent.filter { it.path.contains("v2") })
        assertEquals(emptyList(), store.pending())
        assertEquals(serverV1, store.visit("v1"))
        assertEquals(serverV2, store.visit("v2"))
        assertEquals(SyncState.Idle, engine.state.value)
        assertEquals(5, database.offlineQueries.recentSyncLog(50).executeAsList().count { it.outcome == "sent" })
    }

    @Test
    fun resendAfterRestart_isAccepted() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        var applied = 0
        val serverV1 = visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 1, pressure = 5.0))
        // The server applies the first save, but the reply never reaches the device
        server = { request ->
            applied++
            if (applied == 1) throw HttpRequestTimeoutException("https://api.test/${request.path}", 30_000)
            visitReply(serverV1)
        }

        val first = engine()
        first.syncOnce()
        assertEquals(SyncState.Waiting(1), first.state.value)
        assertEquals(1, store.pending().size)

        // The app restarts: a new engine over the same database sends the same request again
        val restarted = engine()
        restarted.syncOnce()

        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
        assertEquals("0", sent[1].ifMatch)
        assertEquals(emptyList(), store.pending())
        assertEquals(serverV1, store.visit("v1"))
        assertEquals(SyncState.Idle, restarted.state.value)
    }

    @Test
    fun networkFailure_keepsTheRows() = runTest {
        enqueue(open("v1"), save("v1", "e1", 0, 5.0), open("v2"))
        val before = store.pending()
        server = { throw IOException("no route to host") }

        val engine = engine()
        engine.syncOnce()

        assertEquals(1, sent.size, "the first network error stops the sync")
        assertEquals(before, store.pending())
        assertEquals(SyncState.Waiting(3), engine.state.value)
    }

    @Test
    fun conflict_stopsOnlyThatVisit() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v2", "e1", 0, 7.0), save("v1", "e1", 1, 6.0))
        server = { request ->
            if (request.path.startsWith("visits/v1")) errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED)
            else visitReply(visit("v2", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 1, pressure = 7.0)))
        }

        val engine = engine()
        engine.syncOnce()

        assertEquals(listOf("0"), sent.filter { it.path.startsWith("visits/v1") }.map { it.ifMatch }, "the later v1 row is never sent")
        assertEquals(1, sent.count { it.path.startsWith("visits/v2") })
        val v1 = pendingFor("v1")
        assertEquals(listOf(true, false), v1.map { it.conflict })
        assertEquals(emptyList(), pendingFor("v2"))
        assertEquals(SyncState.Conflict("v1"), engine.state.value)

        // A visit in conflict waits for the user: the next sync does not send it again
        sent.clear()
        engine.syncOnce()
        assertEquals(emptyList(), sent)
        assertEquals(SyncState.Conflict("v1"), engine.state.value)
    }

    @Test
    fun addedExtinguisherElsewhere_marksConflict_othersContinue() = runTest {
        enqueue(add("v1", "x9"), save("v1", "x9", 0, 5.0), submit("v2"))
        val elsewhere = ExtinguisherElsewhereResponse(
            code = ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION, extinguisherId = "x9", number = "9",
            agent = ExtinguisherAgent.entries.first(), installationName = "Outra", customerName = "Outro",
        )
        server = { request ->
            if (request.path.startsWith("visits/v1")) {
                respond(
                    ApiJson.encodeToString(ExtinguisherElsewhereResponse.serializer(), elsewhere), HttpStatusCode.Conflict,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            } else {
                visitReply(visit("v2", VisitStatus.SUBMITTED))
            }
        }

        val engine = engine()
        engine.syncOnce()

        assertEquals(listOf(Sent("POST", "visits/v1/extinguishers", "extinguisherId=x9", null, """{"number":"9"}""")), sent.filter { it.path.startsWith("visits/v1") })
        assertEquals(listOf(true, false), pendingFor("v1").map { it.conflict })
        assertEquals(ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION, pendingFor("v1").first().lastError)
        assertEquals(emptyList(), pendingFor("v2"))
        assertEquals(VisitStatus.SUBMITTED, store.visit("v2")?.status)
        assertEquals(SyncState.Conflict("v1", ConflictKind.IN_OTHER_INSTALLATION), engine.state.value)
    }

    @Test
    fun otherRefusal_marksFailed_andStopsThatVisit() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v1", "e1", 1, 6.0), open("v2"))
        server = { request ->
            if (request.path.startsWith("visits/v1")) errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_VISIT_RECORD)
            else visitReply(visit("v2"), HttpStatusCode.Created)
        }

        val engine = engine()
        engine.syncOnce()

        assertEquals(1, sent.count { it.path.startsWith("visits/v1") })
        val v1 = pendingFor("v1")
        assertEquals(listOf(false, false), v1.map { it.conflict })
        assertEquals(listOf(1, 0), v1.map { it.attempts })
        assertEquals(ErrorCodes.INVALID_VISIT_RECORD, v1.first().lastError)
        assertEquals(emptyList(), pendingFor("v2"))
        assertEquals(SyncState.Failed("v1", "refused: ${ErrorCodes.INVALID_VISIT_RECORD}"), engine.state.value)
    }

    @Test
    fun keepMine_resendsWithTheServerVersion() = runTest {
        // On the device e1 went from version 0 to 2 through two saves; meanwhile the server moved e1 to version 5
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 2, pressure = 6.0), extinguisher("e2", version = 3)))
        enqueue(save("v1", "e1", 0, 5.0), save("v2", "e1", 0, 7.0), save("v1", "e1", 1, 6.0))
        val serverV1 = visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 5, pressure = 4.0), extinguisher("e2", version = 3))
        server = { request ->
            when {
                request.path.startsWith("visits/v2") -> throw IOException("v2 stays unsent")
                request.method == "GET" -> visitReply(serverV1)
                else -> errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED)
            }
        }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1"), engine.state.value)
        val v2Before = pendingFor("v2")

        // Keep mine, but the network drops before the resend: the rows now carry the server's versions
        sent.clear()
        server = { request ->
            if (request.method == "GET") visitReply(serverV1) else throw IOException("offline again")
        }
        engine.keepMine("v1")

        assertEquals(listOf(5, 6), pendingFor("v1").map { it.change.ifMatch })
        assertEquals(listOf(false, false), pendingFor("v1").map { it.conflict })
        val local = store.visit("v1")!!
        assertEquals(7, local.extinguishers.first { it.id == "e1" }.version, "the next local save is based on the server's version")
        assertEquals(6.0, local.extinguishers.first { it.id == "e1" }.record.pressureBar, "the local record is kept")
        assertEquals(3, local.extinguishers.first { it.id == "e2" }.version)
        assertTrue(sent.none { it.path.startsWith("visits/v2") }, "keepMine sends only that visit")
        assertEquals(v2Before, pendingFor("v2"))

        // Back online: the resend is accepted
        sent.clear()
        val accepted = visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 7, pressure = 6.0), extinguisher("e2", version = 3))
        server = { request ->
            when {
                request.path.startsWith("visits/v2") -> throw IOException("v2 stays unsent")
                request.method == "GET" -> visitReply(serverV1)
                else -> visitReply(accepted.copy(extinguishers = accepted.extinguishers.map { if (it.id == "e1") it.copy(version = request.ifMatch!!.toInt() + 1) else it }))
            }
        }
        engine.keepMine("v1")

        assertEquals(listOf("5", "6"), sent.filter { it.method == "PUT" }.map { it.ifMatch })
        assertEquals(emptyList(), pendingFor("v1"))
        assertEquals(accepted, store.visit("v1"))
        assertEquals(v2Before, pendingFor("v2"))
    }

    @Test
    fun useServer_onA404_keepsTheVisitAndItsRows() = runTest {
        enqueue(open("v1"), save("v1", "e1", 0, 5.0))
        server = { request ->
            if (request.method == "GET") respond("", HttpStatusCode.NotFound) else errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_IN_PROGRESS)
        }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1", ConflictKind.VISIT_IN_PROGRESS), engine.state.value)
        val rowsBefore = pendingFor("v1")
        val visitBefore = store.visit("v1")

        sent.clear()
        engine.useServer("v1")

        assertEquals(listOf(Sent("GET", "visits/v1", "", null, null)), sent)
        assertEquals(rowsBefore, pendingFor("v1"))
        assertEquals(visitBefore, store.visit("v1"))
        assertEquals(
            SyncState.Failed("v1", "A visita ainda não foi criada no servidor; as alterações ficam guardadas no dispositivo"),
            engine.state.value,
        )
    }

    @Test
    fun useServer_onA404_afterTheVisitWasOnTheServer_isVisitGone() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        server = { request ->
            if (request.method == "GET") respond("", HttpStatusCode.NotFound) else errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED)
        }
        val engine = engine()
        engine.syncOnce()
        engine.useServer("v1")

        val state = engine.state.value
        assertIs<SyncState.Failed>(state)
        assertEquals(FailureReason.VISIT_GONE, state.reason)
        assertEquals(1, pendingFor("v1").size)
    }

    @Test
    fun discardLocal_doesNothingUnlessTheVisitIsGone() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1"), engine.state.value)

        engine.discardLocal("v1")

        assertEquals(1, pendingFor("v1").size)
        assertEquals(true, store.visit("v1") != null)
        assertEquals(SyncState.Conflict("v1"), engine.state.value)
    }

    @Test
    fun serverError_stopsOnlyThatVisit() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v1", "e1", 1, 6.0), open("v2"))
        server = { request ->
            if (request.path.startsWith("visits/v1")) respond("", HttpStatusCode.InternalServerError)
            else visitReply(visit("v2"), HttpStatusCode.Created)
        }

        val engine = engine()
        engine.syncOnce()

        assertEquals(1, sent.count { it.path.startsWith("visits/v1") })
        assertEquals(1, sent.count { it.path.contains("v2") }, "the other visit is sent in the same pass")
        val v1 = pendingFor("v1")
        assertEquals(listOf(1, 0), v1.map { it.attempts })
        assertEquals("http_500", v1.first().lastError)
        assertEquals(listOf(false, false), v1.map { it.conflict })
        assertEquals(emptyList(), pendingFor("v2"))
        assertIs<SyncState.Failed>(engine.state.value)
        assertEquals("v1", (engine.state.value as SyncState.Failed).visitId)
    }

    @Test
    fun cancelledPass_doesNotStayInSending() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v1", "e1", 1, 6.0))
        val engine = engine()
        lateinit var pass: Job
        server = { request ->
            // The pass is cancelled while its last row is answered (as when WorkManager stops the worker)
            if (request.ifMatch == "1") pass.cancel()
            visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = request.ifMatch!!.toInt() + 1)))
        }

        pass = launch { engine.syncOnce() }
        pass.join()

        assertTrue(pass.isCancelled)
        assertEquals(2, sent.size)
        val state = engine.state.value
        assertTrue(state !is SyncState.Sending, "state was $state")
        assertEquals(if (store.pending().isEmpty()) SyncState.Idle else SyncState.Waiting(store.pending().size), state)
    }

    @Test
    fun serverNoOp_movesTheNextSaveOfThatExtinguisher() = runTest {
        // On the device e1 went 0 -> 1 -> 2; the server already held the first record, so it stays at version 0
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 2, pressure = 6.0)))
        enqueue(save("v1", "e1", 0, 5.0), save("v1", "e1", 1, 6.0))
        server = { request ->
            if (request.ifMatch == "0" && request.body!!.contains("5.0")) {
                visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 0, pressure = 5.0)))
            } else {
                throw IOException("offline")
            }
        }

        val engine = engine()
        engine.syncOnce()

        assertEquals(listOf("0", "0"), sent.map { it.ifMatch }, "the second save follows the server's version")
        assertEquals(listOf(0), pendingFor("v1").map { it.change.ifMatch })
        assertEquals(1, store.visit("v1")!!.extinguishers.single().version, "the next local save follows too")
        assertEquals(SyncState.Waiting(1), engine.state.value)
    }

    @Test
    fun failureInThisPass_isReportedBeforeAnEarlierConflict() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1"), engine.state.value)

        enqueue(open("v2"))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST) }
        engine.syncOnce()

        assertEquals(SyncState.Failed("v2", "refused: ${ErrorCodes.INVALID_REQUEST}"), engine.state.value)
    }

    @Test
    fun useServer_dropsTheLocalChanges() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v2", "e1", 0, 7.0), save("v1", "e1", 1, 6.0))
        val serverV1 = visit("v1", VisitStatus.SUBMITTED, extinguisher("e1", version = 5, pressure = 4.0))
        server = { request ->
            when {
                request.path.startsWith("visits/v2") -> throw IOException("v2 stays unsent")
                request.method == "GET" -> visitReply(serverV1)
                else -> errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_NOT_IN_PROGRESS)
            }
        }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1", ConflictKind.VISIT_NOT_IN_PROGRESS), engine.state.value)
        val v2Before = pendingFor("v2")
        val v2Local = store.visit("v2")

        sent.clear()
        engine.useServer("v1")

        assertEquals(listOf(Sent("GET", "visits/v1", "", null, null)), sent)
        assertEquals(emptyList(), pendingFor("v1"))
        assertEquals(serverV1, store.visit("v1"))
        assertEquals(v2Before, pendingFor("v2"))
        assertEquals(v2Local, store.visit("v2"))
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun discardLocal_dropsTheVisitAndItsRows_andKeepsTheOthers() = runTest {
        store.saveVisit(visit("v1"))
        enqueue(save("v1", "e1", 0, 5.0), save("v2", "e1", 0, 7.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        val engine = engine()
        engine.syncOnce()
        val v2Before = pendingFor("v2")
        // The server no longer has v1
        server = { respond("", HttpStatusCode.NotFound) }
        engine.useServer("v1")

        engine.discardLocal("v1")

        assertEquals(emptyList(), pendingFor("v1"))
        assertEquals(null, store.visit("v1"))
        assertEquals(v2Before, pendingFor("v2"))
        assertEquals(true, store.visit("v2") != null)
        assertEquals(SyncState.Conflict("v2"), engine.state.value)
    }

    // I-1: a visit's changes go only under the user who made them

    @Test
    fun visitOpenedByA_isNotSentUnderB_andWaitsForA() = runTest {
        enqueue(open("v1"), save("v1", "e1", 0, 5.0))
        store.saveAndEnqueue(visit("v2"), open("v2"), owner = "u2")
        server = { request -> visitReply(visit(request.path.substringAfter("i-").substringBefore('/').ifEmpty { "v2" })) }
        val engine = engine()

        // B is signed in: only B's visit goes; A's stays queued, untouched
        signedIn = "u2"
        engine.syncOnce()
        assertEquals(listOf("installations/i-v2/visits"), sent.map { it.path })
        assertEquals(2, pendingFor("v1").size)
        assertEquals(listOf(0, 0), pendingFor("v1").map { it.attempts })
        assertEquals(SyncState.HeldForTechnician(2), engine.state.value)

        // B cannot settle or drop A's visit either
        engine.useServer("v1")
        engine.keepMine("v1")
        assertEquals(2, pendingFor("v1").size)
        assertEquals(1, sent.size)

        // Nobody known signed in: nothing is sent
        signedIn = null
        engine.syncOnce()
        assertEquals(1, sent.size)
        assertEquals(SyncState.Waiting(2), engine.state.value)

        // A signs in again: A's changes are sent
        signedIn = "u1"
        server = { visitReply(visit("v1")) }
        engine.syncOnce()
        assertEquals(emptyList(), store.pending())
        assertEquals(SyncState.Idle, engine.state.value)
    }

    // I-2: an add refused as a duplicate

    @Test
    fun duplicateAdd_isAFailureWithTheExtinguisher_andRemovingItDropsOnlyThatAdd() = runTest {
        val local = visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1"), extinguisher("x1"))
        store.saveVisit(local)
        enqueue(add("v1", "x1"), save("v1", "x1", 0, 5.0), save("v1", "e1", 0, 6.0), submit("v1"))
        server = { request ->
            if (request.path == "visits/v1/extinguishers") errorReply(HttpStatusCode.Conflict, ErrorCodes.EXTINGUISHER_NUMBER_IN_USE)
            else visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 1)))
        }
        val engine = engine()
        engine.syncOnce()

        val failed = assertIs<SyncState.Failed>(engine.state.value)
        assertEquals(FailureReason.DUPLICATE_NUMBER, failed.reason)
        assertEquals("x1", failed.extinguisherId)
        assertEquals(4, pendingFor("v1").size)

        // Only for that extinguisher
        assertEquals(RemoveAddedResult.NOT_ALLOWED, engine.removeAddedExtinguisher("v1", "e1"))
        assertEquals(4, pendingFor("v1").size)

        assertEquals(RemoveAddedResult.REMOVED, engine.removeAddedExtinguisher("v1", "x1"))
        assertEquals(listOf("visits/v1/extinguishers/e1", "visits/v1/submit"), pendingFor("v1").map { it.change.path })
        assertEquals(listOf("e1"), store.visit("v1")?.extinguishers?.map { it.id })
        assertEquals(SyncState.Idle, engine.state.value)

        sent.clear()
        engine.syncOnce()
        assertEquals(listOf("visits/v1/extinguishers/e1", "visits/v1/submit"), sent.map { it.path })
        assertEquals(emptyList(), store.pending())
    }

    @Test
    fun duplicateSerial_isAFailureWithTheExtinguisher() = runTest {
        enqueue(add("v1", "x1"))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.SERIAL_NUMBER_IN_USE) }
        val engine = engine()
        engine.syncOnce()

        val failed = assertIs<SyncState.Failed>(engine.state.value)
        assertEquals(FailureReason.DUPLICATE_SERIAL, failed.reason)
        assertEquals("x1", failed.extinguisherId)
    }

    // A submission whose technician in charge or coordinator can no longer sign

    private fun submittedLocally(visitId: String) = visit(visitId, VisitStatus.SUBMITTED, extinguisher("e1", pressure = 5.0)).copy(
        submittedAt = "2026-11-25T12:00:00Z",
        signatures = VisitSignaturesDto("M1 1", null, null, "M2 2", "Cliente"),
        technicianInChargeId = "t1",
        coordinatorId = "c1",
    )

    @Test
    fun refusedSigner_onSubmit_asksToConcludeAgain_andConcludingAgainReopensTheVisit() = runTest {
        store.saveVisit(submittedLocally("v1"))
        enqueue(save("v1", "e1", 0, 5.0), submit("v1"))
        server = { request ->
            if (request.path == "visits/v1/submit") errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_SIGNER)
            else visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 1, pressure = 5.0)))
        }
        val engine = engine()
        engine.syncOnce()

        val failed = assertIs<SyncState.Failed>(engine.state.value)
        assertEquals("v1", failed.visitId)
        assertEquals(FailureReason.SIGNERS_REFUSED, failed.reason)
        // A background pass reports it again from the outbox alone, sending nothing
        sent.clear()
        engine.syncOnce()
        assertEquals(emptyList(), sent)
        assertEquals(FailureReason.SIGNERS_REFUSED, assertIs<SyncState.Failed>(engine.state.value).reason)

        // Only for that visit
        assertEquals(false, engine.concludeAgain("v2"))
        assertEquals(true, engine.concludeAgain("v1"))

        assertEquals(emptyList(), pendingFor("v1"))
        val reopened = store.visit("v1")!!
        assertEquals(VisitStatus.IN_PROGRESS, reopened.status)
        assertEquals(null, reopened.submittedAt)
        // The customer signed on site and is gone: what was signed stays, to submit again
        assertEquals(VisitSignaturesDto("M1 1", null, null, "M2 2", "Cliente"), reopened.signatures)
        assertEquals(null, reopened.technicianInChargeId)
        assertEquals(null, reopened.coordinatorId)
        // What was recorded stays
        assertEquals(5.0, reopened.extinguishers.single().record.pressureBar)
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun submitQueuedByAnEarlierBuild_isSentAsItWasQueued() = runTest {
        // Queued before the signers were chosen: the on-site coordinator signature and name, no ids
        val old = """{"signatures":{"technician":"M1 1","coordinator":"M3 3","coordinatorName":"Rui Costa","customer":"M2 2","customerName":"Cliente"}}"""
        enqueue(OutboxChange(ChangeKind.SUBMIT, "v1", "POST", "visits/v1/submit", old, null))
        server = { visitReply(submittedLocally("v1").copy(technicianInChargeId = null, coordinatorId = null)) }
        val engine = engine()
        engine.syncOnce()

        assertEquals(listOf(old), sent.map { it.body })
        assertEquals(emptyList(), store.pending())
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun missingSignature_onSubmit_alsoAsksToConcludeAgain() = runTest {
        store.saveVisit(submittedLocally("v1"))
        enqueue(submit("v1"))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.MISSING_SIGNATURE) }
        val engine = engine()
        engine.syncOnce()

        assertEquals(FailureReason.SIGNERS_REFUSED, assertIs<SyncState.Failed>(engine.state.value).reason)
    }

    @Test
    fun concludeAgain_isRefusedForAnyOtherFailure() = runTest {
        store.saveVisit(submittedLocally("v1"))
        enqueue(submit("v1"))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.VISIT_INCOMPLETE) }
        val engine = engine()
        engine.syncOnce()
        assertEquals(FailureReason.OTHER, assertIs<SyncState.Failed>(engine.state.value).reason)

        assertEquals(false, engine.concludeAgain("v1"))
        assertEquals(1, pendingFor("v1").size)
        assertEquals(VisitStatus.SUBMITTED, store.visit("v1")?.status)
    }

    // M-a: useServer re-checks the conflict under the lock

    @Test
    fun useServer_afterKeepMineSettledTheConflict_doesNothing() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        server = { request -> if (request.method == "GET") visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 3))) else errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1"), engine.state.value)

        // Keep mine clears the conflict, then the network drops: the rows stay, no longer in conflict
        server = { request -> if (request.method == "GET") visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 3))) else throw IOException("offline") }
        engine.keepMine("v1")
        val rowsBefore = pendingFor("v1")
        val localBefore = store.visit("v1")
        assertEquals(listOf(false), rowsBefore.map { it.conflict })

        // A "Ver a versão do servidor" confirmed before keepMine ran now finds no conflict
        sent.clear()
        engine.useServer("v1")

        assertEquals(emptyList(), sent)
        assertEquals(rowsBefore, pendingFor("v1"))
        assertEquals(localBefore, store.visit("v1"))
    }

    // N-1: an added extinguisher that replaces another cannot be removed

    private val replacedByX1 = VisitRecordDto(outcome = QuickOutcome.REPLACED, replacedById = "x1")

    private suspend fun duplicateAddOfX1(vararg queued: OutboxChange): SyncEngine {
        enqueue(add("v1", "x1"), *queued)
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.SERIAL_NUMBER_IN_USE) }
        return engine().also { it.syncOnce() }
    }

    @Test
    fun removeAdded_isRefused_whileAQueuedSaveNamesItAsReplacement() = runTest {
        val replaceE1 = OutboxChange(
            ChangeKind.SAVE_RECORD, "v1", "PUT", "visits/v1/extinguishers/e1",
            ApiJson.encodeToString(VisitRecordDto.serializer(), replacedByX1), ifMatch = 0,
        )
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1"), extinguisher("x1")))
        val engine = duplicateAddOfX1(replaceE1)
        val failed = assertIs<SyncState.Failed>(engine.state.value)
        assertEquals("x1", failed.extinguisherId)
        assertTrue(engine.replacesAnother("v1", "x1"))

        assertEquals(RemoveAddedResult.REPLACES_ANOTHER, engine.removeAddedExtinguisher("v1", "x1"))

        // Nothing dropped: the add, the save naming it, and the extinguisher in the local visit all stay
        assertEquals(listOf(ChangeKind.ADD_EXTINGUISHER, ChangeKind.SAVE_RECORD), pendingFor("v1").map { it.change.kind })
        assertEquals(listOf("e1", "x1"), store.visit("v1")?.extinguishers?.map { it.id })
        assertEquals(failed, engine.state.value)
    }

    @Test
    fun removeAdded_isRefused_whileTheLocalVisitNamesItAsReplacement() = runTest {
        val e1 = extinguisher("e1").copy(record = replacedByX1)
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, e1, extinguisher("x1")))
        val engine = duplicateAddOfX1()

        assertEquals(RemoveAddedResult.REPLACES_ANOTHER, engine.removeAddedExtinguisher("v1", "x1"))
        assertEquals(1, pendingFor("v1").size)
    }

    @Test
    fun removeAdded_isAllowed_whenNothingNamesItAsReplacement() = runTest {
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1"), extinguisher("x1")))
        val engine = duplicateAddOfX1(save("v1", "e1", 0, 6.0))
        assertEquals(false, engine.replacesAnother("v1", "x1"))

        assertEquals(RemoveAddedResult.REMOVED, engine.removeAddedExtinguisher("v1", "x1"))
        assertEquals(listOf("visits/v1/extinguishers/e1"), pendingFor("v1").map { it.change.path })
    }

    // HIGH-005: a change the server refused for good waits on the user, not on the next background pass

    @Test
    fun refusal_isParked_andTheNextPassAsksNothingOfTheServer() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), save("v1", "e1", 1, 6.0))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_VISIT_RECORD) }
        val engine = engine()
        engine.syncOnce()

        assertEquals(listOf(true, false), pendingFor("v1").map { it.refused })
        assertEquals("refused: ${ErrorCodes.INVALID_VISIT_RECORD}", pendingFor("v1").first().refusedMessage)

        sent.clear()
        lookups = 0
        engine.syncOnce()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups, "not even the signed-in user is asked of the server")
        assertEquals(SyncState.Failed("v1", "refused: ${ErrorCodes.INVALID_VISIT_RECORD}"), engine.state.value)
    }

    @Test
    fun parkedRefusal_isReportedAfterARestart_withoutTheServer() = runTest {
        enqueue(submit("v1"))
        server = { errorReply(HttpStatusCode.UnprocessableEntity, ErrorCodes.INVALID_REQUEST) }
        engine().syncOnce()

        sent.clear()
        val restarted = engine()
        restarted.syncOnce()

        assertEquals(emptyList(), sent)
        assertEquals(SyncState.Failed("v1", "refused: ${ErrorCodes.INVALID_REQUEST}"), restarted.state.value)
    }

    @Test
    fun parkedDuplicate_afterARestart_canStillBeRemoved_andTheRestIsSent() = runTest {
        store.saveVisit(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1"), extinguisher("x1")))
        enqueue(add("v1", "x1"), save("v1", "e1", 0, 6.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.EXTINGUISHER_NUMBER_IN_USE) }
        engine().syncOnce()

        val restarted = engine()
        restarted.syncOnce()
        val failed = assertIs<SyncState.Failed>(restarted.state.value)
        assertEquals(FailureReason.DUPLICATE_NUMBER, failed.reason)
        assertEquals("x1", failed.extinguisherId)

        assertEquals(RemoveAddedResult.REMOVED, restarted.removeAddedExtinguisher("v1", "x1"))
        server = { visitReply(visit("v1", VisitStatus.IN_PROGRESS, extinguisher("e1", version = 1))) }
        sent.clear()
        restarted.syncOnce()

        assertEquals(listOf("visits/v1/extinguishers/e1"), sent.map { it.path })
        assertEquals(emptyList(), store.pending())
    }

    @Test
    fun retryRefused_sendsTheParkedVisitAgain() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), submit("v1"))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_VISIT_RECORD) }
        val engine = engine()
        engine.syncOnce()

        server = { visitReply(visit("v1", VisitStatus.SUBMITTED)) }
        sent.clear()
        engine.syncOnce(retryRefused = true)

        assertEquals(listOf("visits/v1/extinguishers/e1", "visits/v1/submit"), sent.map { it.path })
        assertEquals(emptyList(), store.pending())
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun retryRefused_sendsTheRefusedChangesOfTheUserTheAppKnows() = runTest {
        enqueue(submit("v1"))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST) }
        val engine = engine()
        engine.syncOnce()

        // The office fixed the cause meanwhile; the app opens (or the package was refreshed)
        known = "u1"
        server = { visitReply(visit("v1", VisitStatus.SUBMITTED)) }
        sent.clear()
        engine.retryRefused()

        assertEquals(listOf("visits/v1/submit"), sent.map { it.path })
        assertEquals(emptyList(), store.pending())
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun retryRefused_withNothingRefused_asksNothingOfTheServer() = runTest {
        known = "u1"
        val engine = engine()
        engine.retryRefused()

        enqueue(save("v1", "e1", 0, 5.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        engine.syncOnce()
        sent.clear()
        lookups = 0
        // A conflict waits on the user's choice, not on a retry
        engine.retryRefused()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups)
    }

    @Test
    fun retryRefused_leavesAnotherTechniciansRefusal_andAnUnknownUsers() = runTest {
        store.saveAndEnqueue(visit("v2"), open("v2"), owner = "u2")
        signedIn = "u2"
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST) }
        val engine = engine()
        engine.syncOnce()
        sent.clear()
        lookups = 0

        // No user known: nothing is asked of the server to find out
        known = null
        engine.retryRefused()
        // u1 is signed in: u2's refusal is not theirs to send
        known = "u1"
        signedIn = "u1"
        engine.retryRefused()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups)
        assertEquals(true, pendingFor("v2").single().refused)
    }

    @Test
    fun temporaryFailures_areNotParked_andAreSentAgainOnTheNextPass() = runTest {
        enqueue(open("v1"))
        val engine = engine()
        listOf(
            HttpStatusCode.Unauthorized, HttpStatusCode.RequestTimeout, HttpStatusCode.TooManyRequests,
            HttpStatusCode.InternalServerError, HttpStatusCode.ServiceUnavailable,
        ).forEach { status ->
            server = { errorReply(status, "temporary") }
            sent.clear()
            engine.syncOnce()

            assertEquals(1, sent.size, "$status: sent again")
            assertEquals(false, pendingFor("v1").single().refused, "$status: not parked")
        }
    }

    @Test
    fun nothingQueued_asksNothingOfTheServer() = runTest {
        val engine = engine()
        engine.syncOnce()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups)
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun visitInConflict_onTheNextPass_asksNothingOfTheServer() = runTest {
        enqueue(save("v1", "e1", 0, 5.0))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED) }
        val engine = engine()
        engine.syncOnce()

        sent.clear()
        lookups = 0
        engine.syncOnce()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups)
        assertEquals(SyncState.Conflict("v1"), engine.state.value)
    }

    @Test
    fun parkedVisitOfAnotherTechnician_isHeld_forTheUserTheAppKnows() = runTest {
        store.saveAndEnqueue(visit("v2"), open("v2"), owner = "u2")
        signedIn = "u2"
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST) }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Failed("v2", "refused: ${ErrorCodes.INVALID_REQUEST}"), engine.state.value)

        // u1 signs in on the device: u2's refusal is not theirs to see or resolve
        signedIn = "u1"
        known = "u1"
        sent.clear()
        lookups = 0
        engine.syncOnce()

        assertEquals(emptyList(), sent)
        assertEquals(0, lookups)
        assertEquals(SyncState.HeldForTechnician(1), engine.state.value)
    }

    @Test
    fun afterAConflictIsSettled_aParkedRefusalIsReported() = runTest {
        enqueue(save("v1", "e1", 0, 5.0), open("v2"))
        server = { request ->
            when {
                request.method == "GET" -> visitReply(visit("v1"))
                request.path.startsWith("visits/v1") -> errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED)
                else -> errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST)
            }
        }
        val engine = engine()
        engine.syncOnce()
        assertEquals(SyncState.Conflict("v1"), engine.state.value)

        engine.useServer("v1")

        assertEquals(SyncState.Failed("v2", "refused: ${ErrorCodes.INVALID_REQUEST}"), engine.state.value)
    }

    // N-7: the outbox split by whose changes they are

    @Test
    fun pendingChanges_countsTheSignedInUsersApartFromOthers() = runTest {
        enqueue(open("v1"), save("v1", "e1", 0, 5.0))
        store.saveAndEnqueue(visit("v2"), open("v2"), owner = "u2")
        val engine = engine()

        assertEquals(PendingChanges(mine = 2, others = 1), engine.pendingChanges("u1"))
        assertEquals(PendingChanges(mine = 1, others = 2), engine.pendingChanges("u2"))
        assertEquals(PendingChanges(mine = 0, others = 3), engine.pendingChanges(null))
    }
}
