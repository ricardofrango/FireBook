package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class OfflineVisitStoreTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson)

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")
    private val reason = RejectionReasonDto(code = "R1", name = "Corroido")

    private fun installation(id: String) = VisitInstallationDto(id, "Inst $id", "c1", "Cliente", "100")

    private fun offlineInstallation(id: String) = OfflineInstallationDto(
        preparation = VisitPreparationResponse(
            installation = installation(id),
            extinguisherCount = 0,
            annualMaintenance = emptyList(),
            charges = emptyList(),
            hydraulicTests = emptyList(),
            newForecast = emptyList(),
            workshops = listOf(workshop),
            contacts = emptyList(),
        ),
        extinguishers = emptyList(),
    )

    private fun pkg(downloadedAt: String, vararg ids: String) = OfflinePackageResponse(
        downloadedAt = downloadedAt,
        installations = ids.map(::offlineInstallation),
        workshops = listOf(workshop),
        rejectionReasons = listOf(reason),
    )

    private fun visit(id: String, installationId: String, status: VisitStatus = VisitStatus.IN_PROGRESS) = VisitResponse(
        id = id,
        installation = installation(installationId),
        status = status,
        workshop = workshop,
        technician = UserRefDto("u1", "Tecnico"),
        openedAt = "2026-11-25T10:00:00Z",
        visitDate = "2026-11-25",
        extinguishers = emptyList(),
        blockers = emptyList(),
        rejectionReasons = listOf(reason),
    )

    private fun change(visitId: String, kind: ChangeKind = ChangeKind.SAVE_RECORD) =
        OutboxChange(kind, visitId, "PUT", "/visits/$visitId/record", """{"x":1}""", ifMatch = 3)

    @Test
    fun replacePackage_replacesTheEarlierOne() {
        store.replacePackage(pkg("2026-11-01T08:00:00Z", "i1", "i2"))
        store.saveVisit(visit("v1", "i1"))

        store.replacePackage(pkg("2026-11-25T08:00:00Z", "i3"))

        val info = assertNotNull(store.packageInfo())
        assertEquals(setOf("i3"), info.installationIds)
        assertEquals("2026-11-25T08:00:00Z", info.downloadedAt.toString())
        assertNull(store.packageInstallation("i1"))
        assertNotNull(store.packageInstallation("i3"))
        assertEquals(listOf(workshop), store.workshops())
        assertEquals(listOf(reason), store.rejectionReasons())
        // Local visits are kept
        assertEquals("v1", store.visit("v1")?.id)
        assertEquals("v1", store.visitInProgress("i1")?.id)
    }

    @Test
    fun saveAndEnqueue_isAllOrNothing() {
        store.saveVisit(visit("v1", "i1", VisitStatus.IN_PROGRESS))
        driver.execute(null, "CREATE TRIGGER fail_enqueue BEFORE INSERT ON outbox BEGIN SELECT RAISE(ABORT, 'boom'); END", 0)

        assertFailsWith<Exception> {
            store.saveAndEnqueue(visit("v1", "i1", VisitStatus.SUBMITTED), change("v1", ChangeKind.SUBMIT))
        }

        assertEquals(VisitStatus.IN_PROGRESS, store.visit("v1")?.status)
        assertEquals(emptyList(), store.pending())
    }

    @Test
    fun pending_inOrder_andCountFollows() = runTest {
        assertEquals(0, store.pendingCount().first())

        store.saveAndEnqueue(visit("v1", "i1"), change("v1", ChangeKind.OPEN))
        store.saveAndEnqueue(visit("v2", "i1"), change("v2"))
        store.saveAndEnqueue(visit("v1", "i1"), change("v1", ChangeKind.ADD_EXTINGUISHER))

        val pending = store.pending()
        assertEquals(listOf("v1", "v2", "v1"), pending.map { it.change.visitId })
        assertEquals(listOf(ChangeKind.OPEN, ChangeKind.SAVE_RECORD, ChangeKind.ADD_EXTINGUISHER), pending.map { it.change.kind })
        assertEquals(pending.map { it.seq }.sorted(), pending.map { it.seq })
        assertEquals(change("v2"), pending[1].change)
        assertEquals(3, store.pendingCount().first())

        store.markFailed(pending[0].seq, "offline", conflict = false)
        store.markFailed(pending[1].seq, "412", conflict = true)
        val after = store.pending()
        assertEquals(1, after[0].attempts)
        assertEquals("offline", after[0].lastError)
        assertEquals(false, after[0].conflict)
        assertEquals(true, after[1].conflict)

        store.remove(pending[0].seq)
        assertEquals(2, store.pendingCount().first())
        assertEquals(listOf("v2", "v1"), store.pending().map { it.change.visitId })
    }

    @Test
    fun refused_keepsTheServersMessage_untilItsVisitIsCleared() {
        store.saveAndEnqueue(visit("v1", "i1"), change("v1", ChangeKind.OPEN))
        store.saveAndEnqueue(visit("v1", "i1"), change("v1"))
        store.saveAndEnqueue(visit("v2", "i1"), change("v2"))
        val first = store.pending().first()

        store.markRefused(first.seq, "invalid_visit_record", "O registo não é válido")

        val v1 = store.pendingFor("v1")
        assertEquals(listOf(true, false), v1.map { it.refused })
        assertEquals("O registo não é válido", v1[0].refusedMessage)
        assertEquals("invalid_visit_record", v1[0].lastError)
        assertEquals(1, v1[0].attempts)
        assertEquals(false, store.pendingFor("v2").single().refused)

        store.clearRefused("v1")

        assertEquals(listOf(false, false), store.pendingFor("v1").map { it.refused })
        assertEquals(null, store.pendingFor("v1")[0].refusedMessage)
    }

    @Test
    fun sendableCount_leavesOutTheVisitsInConflictOrRefused() = runTest {
        listOf("v1", "v2", "v3").forEach { id ->
            store.saveAndEnqueue(visit(id, "i1"), change(id, ChangeKind.OPEN))
            store.saveAndEnqueue(visit(id, "i1"), change(id))
        }
        val firsts = store.pending().groupBy { it.change.visitId }.mapValues { it.value.first().seq }
        store.markFailed(firsts.getValue("v1"), "visit_changed", conflict = true)
        store.markRefused(firsts.getValue("v2"), "invalid_request", "Pedido inválido")

        // Only v3 can be sent: the later changes of v1 and v2 wait on their first one
        assertEquals(2, store.sendableCount().first())
        assertEquals(6, store.pendingCount().first())

        store.clearRefused("v2")
        assertEquals(4, store.sendableCount().first())
    }

    @Test
    fun owner_isWhoQueuedTheFirstChange_andStaysWhileChangesAreQueued() {
        store.saveAndEnqueue(visit("v1", "i1"), change("v1", ChangeKind.OPEN), owner = "a")
        // Another user's change does not take over a visit with queued changes
        store.saveAndEnqueue(visit("v1", "i1"), change("v1"), owner = "b")
        assertEquals("a", store.visitOwner("v1"))

        store.pending().forEach { store.remove(it.seq) }
        store.saveAndEnqueue(visit("v1", "i1"), change("v1"), owner = "b")
        assertEquals("b", store.visitOwner("v1"))

        // A visit saved from the server, with nothing queued, belongs to its technician
        store.saveVisit(visit("v2", "i1"))
        assertEquals("u1", store.visitOwner("v2"))
        assertNull(store.visitOwner("v3"))
    }

    @Test
    fun dropAddedExtinguisher_dropsOnlyThatAddAndItsSaves() {
        val added = com.ricardofrango.firebook.visits.api.VisitExtinguisherDto(
            id = "x1", number = "9", agent = com.ricardofrango.firebook.extinguishers.ExtinguisherAgent.entries.first(),
            status = com.ricardofrango.firebook.visits.VisitExtinguisherStatus.PLANNED,
            record = com.ricardofrango.firebook.visits.api.VisitRecordDto(),
        )
        val local = visit("v1", "i1").copy(
            extinguishers = listOf(added, added.copy(id = "e1", number = "1")),
            blockers = listOf(com.ricardofrango.firebook.visits.api.VisitBlockerDto("x1", com.ricardofrango.firebook.visits.VisitBlockerKind.entries.first())),
        )
        store.saveAndEnqueue(local, OutboxChange(ChangeKind.ADD_EXTINGUISHER, "v1", "POST", "visits/v1/extinguishers?extinguisherId=x1", "{}", null), owner = "u1")
        store.saveAndEnqueue(local, OutboxChange(ChangeKind.SAVE_RECORD, "v1", "PUT", "visits/v1/extinguishers/x1", "{}", 0))
        store.saveAndEnqueue(local, OutboxChange(ChangeKind.SAVE_RECORD, "v1", "PUT", "visits/v1/extinguishers/e1", "{}", 0))
        store.saveAndEnqueue(local, OutboxChange(ChangeKind.SUBMIT, "v1", "POST", "visits/v1/submit", "{}", null))

        assertEquals(2, store.dropAddedExtinguisher("v1", "x1"))

        assertEquals(listOf("visits/v1/extinguishers/e1", "visits/v1/submit"), store.pending().map { it.change.path })
        val after = assertNotNull(store.visit("v1"))
        assertEquals(listOf("e1"), after.extinguishers.map { it.id })
        assertEquals(emptyList(), after.blockers)
        assertEquals("u1", store.visitOwner("v1"))
    }
}
