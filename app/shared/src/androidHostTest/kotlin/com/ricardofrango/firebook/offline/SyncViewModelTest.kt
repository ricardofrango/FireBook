package com.ricardofrango.firebook.offline

import androidx.lifecycle.ViewModelStore
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.presentation.offline.SyncViewModel
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitExtinguisherDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson)

    /** "METHOD path" of each request the fake server received. */
    private val sent = mutableListOf<String>()
    private var server: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { throw IOException("offline") }

    private val engine = SyncEngine(
        store,
        HttpClient(MockEngine { request -> sent += "${request.method.value} ${request.url.encodedPath.removePrefix("/")}"; server(request) }) {
            expectSuccess = false
            defaultRequest { url("https://api.test/") }
        },
        ApiJson,
    ) { "u1" }

    /**
     * Every view model of a test goes here, and is cleared before the Main dispatcher is reset: clearing cancels its
     * scope. A scope left running would resume on the reset Main dispatcher and fail a later test.
     */
    private val models = ViewModelStore()
    private var modelCount = 0

    private fun viewModel() = SyncViewModel(engine, store).also { models.put(modelCount++, it) }

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() {
        models.clear()
        // Not reset: work still running on Default (the engine's sync, a view model's flows) resumes on Main after this
        // test, and with Main reset that throws in the background and fails whichever test runs next. Left set, the
        // resumption just queues. Each test class sets its own Main dispatcher in its setUp.
    }

    // Fixtures

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")

    private fun extinguisher(version: Int = 0, pressure: Double? = null) = VisitExtinguisherDto(
        id = "e1", number = "N-1", agent = ExtinguisherAgent.entries.first(),
        status = VisitExtinguisherStatus.PLANNED, record = VisitRecordDto(pressureBar = pressure), version = version,
    )

    private fun visit(id: String, version: Int = 0, pressure: Double? = null) = VisitResponse(
        id = id,
        installation = VisitInstallationDto("i-$id", "Inst $id", "c1", "Cliente", "100"),
        status = VisitStatus.IN_PROGRESS,
        workshop = workshop,
        technician = UserRefDto("u1", "Tecnico"),
        openedAt = "2026-11-25T10:00:00Z",
        visitDate = "2026-11-25",
        extinguishers = listOf(extinguisher(version, pressure)),
        blockers = emptyList(),
        rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
    )

    private fun save(visitId: String, ifMatch: Int, pressure: Double) = OutboxChange(
        ChangeKind.SAVE_RECORD, visitId, "PUT", "visits/$visitId/extinguishers/e1", """{"pressureBar":$pressure}""", ifMatch,
    )

    private fun enqueue(vararg changes: OutboxChange) = changes.forEach { store.saveAndEnqueue(visit(it.visitId), it) }

    private fun MockRequestHandleScope.visitReply(visit: VisitResponse) = respond(
        ApiJson.encodeToString(VisitResponse.serializer(), visit), HttpStatusCode.OK,
        headersOf(HttpHeaders.ContentType, "application/json"),
    )

    private fun MockRequestHandleScope.errorReply(status: HttpStatusCode, code: String) = respond(
        ApiJson.encodeToString(ErrorResponse.serializer(), ErrorResponse(code, "refused: $code")), status,
        headersOf(HttpHeaders.ContentType, "application/json"),
    )

    /** Sends one change that the server refuses with a conflict, leaving the engine in [SyncState.Conflict]. */
    private suspend fun conflictOn(visitId: String) {
        enqueue(save(visitId, 0, 5.0))
        server = { request ->
            if (request.method.value == "GET") visitReply(visit(visitId, version = 4, pressure = 4.0))
            else errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED)
        }
        engine.syncOnce()
        assertEquals(SyncState.Conflict(visitId), engine.state.value)
        sent.clear()
    }

    @Test
    fun pendingCount_drivesTheHeaderText() = runTest {
        val model = viewModel()
        assertEquals(0, model.state.first { it.pending.isEmpty() }.pending.size)

        enqueue(save("v1", 0, 5.0), save("v1", 1, 6.0))
        assertEquals(2, model.state.first { it.pending.size == 2 }.pending.size)

        // Offline: the engine waits with what is left, and the screens read "no connection"
        engine.syncOnce()
        val waiting = model.state.first { it.sync is SyncState.Waiting }
        assertEquals(SyncState.Waiting(2), waiting.sync)
        assertEquals(false, waiting.online)
    }

    @Test
    fun sendNow_runsSync() = runTest {
        enqueue(save("v1", 0, 5.0))
        server = { visitReply(visit("v1", version = 1, pressure = 5.0)) }
        val model = viewModel()

        model.sendNow().join()

        assertEquals(listOf("PUT visits/v1/extinguishers/e1"), sent)
        assertEquals(0, model.state.first { it.pending.isEmpty() }.pending.size)
        assertEquals(SyncState.Idle, model.state.first { it.sync == SyncState.Idle }.sync)
        assertEquals(true, model.state.value.online)
    }

    @Test
    fun retry_sendsARefusedChangeAgain_thoughBackgroundPassesSkipIt() = runTest {
        enqueue(save("v1", 0, 5.0))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_VISIT_RECORD) }
        engine.syncOnce()
        assertEquals(SyncState.Failed("v1", "refused: ${ErrorCodes.INVALID_VISIT_RECORD}"), engine.state.value)
        sent.clear()
        server = { visitReply(visit("v1", version = 1, pressure = 5.0)) }

        // A background pass leaves the refusal alone
        engine.syncOnce()
        assertEquals(emptyList(), sent)

        // "Tentar novamente" is the user's choice to send it again
        val model = viewModel()
        model.retry().join()

        assertEquals(listOf("PUT visits/v1/extinguishers/e1"), sent)
        assertEquals(SyncState.Idle, model.state.first { it.sync == SyncState.Idle }.sync)
    }

    @Test
    fun conflict_offersBothChoices_andKeepMineCallsTheEngine() = runTest {
        conflictOn("v1")
        val model = viewModel()
        assertEquals(SyncState.Conflict("v1"), model.state.first { it.sync is SyncState.Conflict }.sync)

        // Keep mine: the engine reads the server's visit, then resends with the server's version
        server = { request ->
            if (request.method.value == "GET") visitReply(visit("v1", version = 4, pressure = 4.0))
            else visitReply(visit("v1", version = 5, pressure = 5.0))
        }
        model.keepMine("v1").join()

        assertEquals(listOf("GET visits/v1", "PUT visits/v1/extinguishers/e1"), sent)
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun useServer_isCalledOnlyAfterTheUserConfirms() = runTest {
        conflictOn("v1")
        server = { visitReply(visit("v1", version = 4, pressure = 4.0)) }
        val model = viewModel()

        // The first choice only asks: nothing reaches the engine, the queued changes stay
        model.askUseServer("v1")
        assertEquals("v1", model.state.first { it.confirmingDiscard != null }.confirmingDiscard)
        assertEquals(emptyList(), sent)
        assertEquals(1, store.pending().size)

        // Cancelling closes the question and still sends nothing
        model.cancelUseServer()
        assertNull(model.state.first { it.confirmingDiscard == null }.confirmingDiscard)
        assertEquals(emptyList(), sent)
        assertEquals(1, store.pending().size)

        // Asking again and confirming takes the server's side
        model.askUseServer("v1")
        model.state.first { it.confirmingDiscard != null }
        model.confirmUseServer()?.join()
        assertEquals(listOf("GET visits/v1"), sent)
        assertEquals(0, store.pending().size)
        assertNull(model.state.first { it.confirmingDiscard == null }.confirmingDiscard)
    }

    @Test
    fun confirmation_isDroppedWhenTheEngineMovesOn() = runTest {
        conflictOn("v1")
        val model = viewModel()
        model.askUseServer("v1")
        model.state.first { it.confirmingDiscard == "v1" }

        // The conflict is settled by someone else (the server's visit is read and applied): the engine goes to Idle
        server = { visitReply(visit("v1", version = 4, pressure = 4.0)) }
        engine.useServer("v1")
        assertEquals(SyncState.Idle, engine.state.value)
        model.state.first { it.confirmingDiscard == null }

        sent.clear()
        assertNull(model.confirmUseServer())
        assertEquals(emptyList(), sent)
    }

    /** Leaves the engine in Failed for a visit the server no longer has, with its rows kept. */
    private suspend fun visitGoneOn(visitId: String) {
        conflictOn(visitId)
        server = { errorReply(HttpStatusCode.NotFound, "not_found") }
        engine.useServer(visitId)
        assertEquals(SyncState.Failed(visitId, "A visita já não existe no servidor; as alterações ficam guardadas no dispositivo", FailureReason.VISIT_GONE), engine.state.value)
        sent.clear()
    }

    @Test
    fun discardLocal_isCalledOnlyAfterTheUserConfirms() = runTest {
        visitGoneOn("v1")
        val model = viewModel()

        model.askDiscardLocal("v1")
        assertEquals("v1", model.state.first { it.confirmingDiscardLocal != null }.confirmingDiscardLocal)
        assertEquals(1, store.pending().size)
        assertEquals(true, store.visit("v1") != null)

        model.cancelDiscardLocal()
        model.state.first { it.confirmingDiscardLocal == null }
        assertEquals(1, store.pending().size)
        assertEquals(true, store.visit("v1") != null)

        model.askDiscardLocal("v1")
        model.state.first { it.confirmingDiscardLocal != null }
        model.confirmDiscardLocal()?.join()
        assertEquals(0, store.pending().size)
        assertNull(store.visit("v1"))
        assertEquals(SyncState.Idle, engine.state.value)
        assertEquals(emptyList(), sent)
    }

    @Test
    fun discardLocal_isRefusedForAFailureThatIsNotVisitGone() = runTest {
        enqueue(save("v1", 0, 5.0))
        server = { errorReply(HttpStatusCode.BadRequest, "invalid_request") }
        engine.syncOnce()
        assertEquals(true, engine.state.value is SyncState.Failed)
        val model = viewModel()

        model.askDiscardLocal("v1")
        assertNull(model.state.first { it.sync is SyncState.Failed }.confirmingDiscardLocal)
        assertNull(model.confirmDiscardLocal())
        assertEquals(1, store.pending().size)
        assertEquals(true, store.visit("v1") != null)
    }

    @Test
    fun discardLocal_isRefusedForAVisitThatNeverReachedTheServer() = runTest {
        // OPEN conflict (visit_in_progress), then the server has no such visit: a 404 that does not mean "deleted"
        store.saveAndEnqueue(visit("v1"), OutboxChange(ChangeKind.OPEN, "v1", "POST", "installations/i-v1/visits", "{}", null))
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.VISIT_IN_PROGRESS) }
        engine.syncOnce()
        server = { errorReply(HttpStatusCode.NotFound, "not_found") }
        engine.useServer("v1")
        val failed = engine.state.value
        assertEquals(true, failed is SyncState.Failed && failed.reason == FailureReason.OTHER)
        val model = viewModel()

        model.askDiscardLocal("v1")
        assertNull(model.state.first { it.sync is SyncState.Failed }.confirmingDiscardLocal)
        assertNull(model.confirmDiscardLocal())
        assertEquals(1, store.pending().size)
        assertEquals(true, store.visit("v1") != null)
    }

    @Test
    fun askDiscardLocal_isRefusedWhenTheVisitIsNotGone_evenIfItBecomesGoneLater() = runTest {
        conflictOn("v1")
        val model = viewModel()

        // Conflict, not gone: refused. If the ask were accepted anyway, the flag would show once the visit is gone
        model.askDiscardLocal("v1")
        server = { errorReply(HttpStatusCode.NotFound, "not_found") }
        engine.useServer("v1")

        assertNull(model.state.first { it.sync is SyncState.Failed }.confirmingDiscardLocal)
    }

    @Test
    fun confirmDiscardLocal_doesNothingOnceTheEngineMovedOn() = runTest {
        visitGoneOn("v1")
        val model = viewModel()
        model.askDiscardLocal("v1")
        model.state.first { it.confirmingDiscardLocal != null }

        // The engine moves on (a retry sends the queued change): the question no longer applies
        server = { visitReply(visit("v1", version = 1, pressure = 5.0)) }
        engine.syncOnce()

        assertNull(model.confirmDiscardLocal())
        assertEquals(true, store.visit("v1") != null)
    }

    @Test
    fun discardLocal_isRefusedForAGoneFailureOfAnotherVisit() = runTest {
        visitGoneOn("v1")
        val model = viewModel()

        model.askDiscardLocal("v2")

        assertNull(model.state.first { it.sync is SyncState.Failed }.confirmingDiscardLocal)
        assertNull(model.confirmDiscardLocal())
        assertEquals(1, store.pending().size)
    }

    @Test
    fun removeAdded_isDoneOnlyAfterTheUserConfirms_andSendsTheRest() = runTest {
        val add = OutboxChange(ChangeKind.ADD_EXTINGUISHER, "v1", "POST", "visits/v1/extinguishers?extinguisherId=x1", """{"number":"1"}""", null)
        enqueue(add, save("v1", 0, 5.0))
        server = { request ->
            if (request.url.encodedPath.endsWith("/extinguishers")) errorReply(HttpStatusCode.Conflict, ErrorCodes.EXTINGUISHER_NUMBER_IN_USE)
            else visitReply(visit("v1", version = 1, pressure = 5.0))
        }
        engine.syncOnce()
        val model = viewModel()
        assertEquals(FailureReason.DUPLICATE_NUMBER, (model.state.first { it.sync is SyncState.Failed }.sync as SyncState.Failed).reason)
        sent.clear()

        // Asking does nothing yet; cancelling keeps everything
        model.askRemoveAdded("x1")
        assertEquals("x1", model.state.first { it.confirmingRemoveAdded != null }.confirmingRemoveAdded)
        model.cancelRemoveAdded()
        model.state.first { it.confirmingRemoveAdded == null }
        assertEquals(2, store.pending().size)
        assertNull(model.confirmRemoveAdded())

        // Another extinguisher is not offered
        model.askRemoveAdded("e1")
        assertNull(model.state.value.confirmingRemoveAdded)

        // Confirmed: only that add goes, and the visit's other change is sent
        model.askRemoveAdded("x1")
        model.state.first { it.confirmingRemoveAdded != null }
        model.confirmRemoveAdded()?.join()
        assertEquals(listOf("PUT visits/v1/extinguishers/e1"), sent)
        assertEquals(emptyList(), store.pending())
        assertEquals(SyncState.Idle, engine.state.value)
    }

    @Test
    fun concludeAgain_afterARefusedSigner_reopensTheVisitAndOpensItsConclusion() = runTest {
        enqueue(OutboxChange(ChangeKind.SUBMIT, "v1", "POST", "visits/v1/submit", """{"s":1}""", null))
        server = { errorReply(HttpStatusCode.BadRequest, ErrorCodes.INVALID_SIGNER) }
        engine.syncOnce()
        val model = viewModel()
        assertEquals(FailureReason.SIGNERS_REFUSED, (model.state.first { it.sync is SyncState.Failed }.sync as SyncState.Failed).reason)

        val opened = mutableListOf<String>()
        model.concludeAgain("v1") { opened += it }.join()

        assertEquals(listOf("v1"), opened)
        assertEquals(emptyList(), store.pending())
        assertEquals(VisitStatus.IN_PROGRESS, store.visit("v1")?.status)
    }

    @Test
    fun discardDialog_countsTheChangesOfThatVisit() = runTest {
        conflictOn("v1")
        enqueue(save("v1", 1, 6.0), save("v2", 0, 7.0))
        val model = viewModel()

        val state = model.state.first { it.pending.size == 3 }
        assertEquals(2, state.pendingCountFor("v1"))
        assertEquals(1, state.pendingCountFor("v2"))
    }

    @Test
    fun removeAdded_thatReplacesAnother_isRefusedWithItsReason_andNothingIsRemoved() = runTest {
        val add = OutboxChange(ChangeKind.ADD_EXTINGUISHER, "v1", "POST", "visits/v1/extinguishers?extinguisherId=x1", """{"number":"1"}""", null)
        val replaceE1 = OutboxChange(
            ChangeKind.SAVE_RECORD, "v1", "PUT", "visits/v1/extinguishers/e1",
            ApiJson.encodeToString(VisitRecordDto.serializer(), VisitRecordDto(outcome = QuickOutcome.REPLACED, replacedById = "x1")), 0,
        )
        enqueue(add, replaceE1)
        server = { errorReply(HttpStatusCode.Conflict, ErrorCodes.SERIAL_NUMBER_IN_USE) }
        engine.syncOnce()
        val model = viewModel()
        model.state.first { it.sync is SyncState.Failed }
        sent.clear()

        model.askRemoveAdded("x1")?.join()

        // No confirmation is offered: the user is told why instead
        val state = model.state.first { it.removeAddedRefused != null }
        assertEquals("x1", state.removeAddedRefused)
        assertNull(state.confirmingRemoveAdded)
        assertNull(model.confirmRemoveAdded())
        assertEquals(2, store.pending().size)
        assertEquals(emptyList(), sent)

        model.dismissRemoveAddedRefused()
        assertNull(model.state.first { it.removeAddedRefused == null }.removeAddedRefused)
    }
}
