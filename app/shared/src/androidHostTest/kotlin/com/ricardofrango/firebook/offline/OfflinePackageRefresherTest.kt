package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class OfflinePackageRefresherTest {

    private class FakeClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val downloadedAt = Instant.parse("2026-12-04T08:00:00Z")
    private val clock = FakeClock(downloadedAt)
    private val maxAge = 6.hours

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson, clock)

    private var reply: () -> Any = { error("no reply set") }
    private var requests = 0

    /** The path of each request other than the package download: the visit changes sent. */
    private val changesSent = mutableListOf<String>()

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")

    private fun installation(id: String) = OfflineInstallationDto(
        preparation = VisitPreparationResponse(
            installation = VisitInstallationDto(id, "Inst $id", "c1", "Cliente", "100"),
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

    private fun pkg(at: Instant, vararg ids: String) = OfflinePackageResponse(
        downloadedAt = at.toString(),
        installations = ids.map(::installation),
        workshops = listOf(workshop),
        rejectionReasons = listOf(RejectionReasonDto(code = "R1", name = "Corroido")),
    )

    private val client = HttpClient(
        MockEngine { request ->
            val path = request.url.encodedPath.removePrefix("/")
            if (path != "technician/offline-package") {
                changesSent += path
                // The server now takes the change and answers with the visit, so the engine drops it from the outbox
                return@MockEngine respond(
                    ApiJson.encodeToString(VisitResponse.serializer(), refusedVisit), HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
            requests++
            when (val r = reply()) {
                is OfflinePackageResponse -> respond(
                    ApiJson.encodeToString(OfflinePackageResponse.serializer(), r), HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
                is HttpStatusCode -> respond("", r)
                else -> throw IOException("no connection")
            }
        },
    ) {
        expectSuccess = false
        install(ContentNegotiation) { json(ApiJson) }
        defaultRequest { url("https://api.test/") }
    }

    private val engine = SyncEngine(store, client, ApiJson, knownUserId = { "tech-1" }) { "tech-1" }

    private val refusedVisit = VisitResponse(
        id = "v9",
        installation = VisitInstallationDto("i1", "Inst i1", "c1", "Cliente", "100"),
        status = VisitStatus.SUBMITTED,
        workshop = workshop,
        technician = UserRefDto("tech-1", "Tecnico"),
        openedAt = "2026-12-04T10:00:00Z",
        visitDate = "2026-12-04",
        extinguishers = emptyList(),
        blockers = emptyList(),
        rejectionReasons = emptyList(),
    )

    /** A submit of tech-1 the server refused for good, parked in the outbox. */
    private fun parkRefusedSubmit() {
        store.saveAndEnqueue(
            refusedVisit,
            OutboxChange(ChangeKind.SUBMIT, "v9", "POST", "visits/v9/submit", "{}", ifMatch = null),
            owner = "tech-1",
        )
        store.markRefused(store.pending().single().seq, "invalid_request", "Pedido inválido")
    }

    @Test
    fun aRefresh_sendsTheRefusedChangesAgain() = runTest {
        storePackage(downloadedAt, "i1")
        parkRefusedSubmit()
        clock.now = downloadedAt + 7.hours
        reply = { pkg(clock.now(), "i1") }

        assertEquals(DownloadResult.Done(1), refresher().refreshIfDue())

        assertEquals(listOf("visits/v9/submit"), changesSent)
        assertEquals(emptyList(), store.pending())
    }

    @Test
    fun noRefresh_orAFailedOne_leavesTheRefusedChangesParked() = runTest {
        storePackage(downloadedAt, "i1")
        parkRefusedSubmit()

        clock.now = downloadedAt + 1.hours
        assertNull(refresher().refreshIfDue())
        clock.now = downloadedAt + 7.hours
        reply = { error("no connection") }
        assertEquals(DownloadResult.NoConnection, refresher().refreshIfDue())
        reply = { HttpStatusCode.InternalServerError }
        assertEquals(DownloadResult.Failed, refresher().refreshIfDue())

        assertEquals(emptyList(), changesSent)
        assertEquals(true, store.pending().single().refused)
    }

    private fun refresher() = OfflinePackageRefresher(
        store = store,
        download = DownloadOfflinePackageUseCase(client, store),
        engine = engine,
        clock = clock,
        maxAge = maxAge,
    )

    private fun storePackage(at: Instant, vararg ids: String) = store.replacePackage(pkg(at, *ids))

    @Test
    fun neverPrepared_makesNoRequest() = runTest {
        reply = { pkg(clock.now(), "i1") }

        assertNull(refresher().refreshIfDue())

        assertEquals(0, requests)
        assertNull(store.packageInfo())
    }

    @Test
    fun fresh_makesNoRequest() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + 1.hours
        reply = { pkg(clock.now(), "i1", "i2") }

        assertNull(refresher().refreshIfDue())

        assertEquals(0, requests)
    }

    @Test
    fun aFreshPackageOfAnOlderBuild_withoutSigners_isDownloadedAgain_once() = runTest {
        storePackage(downloadedAt, "i1")
        // As the migration from a build that did not keep the signers leaves it
        driver.execute(null, "UPDATE package_meta SET signers = NULL", 0)
        clock.now = downloadedAt + 1.hours
        reply = { pkg(clock.now(), "i1") }

        assertEquals(DownloadResult.Done(1), refresher().refreshIfDue())
        assertNull(refresher().refreshIfDue())

        assertEquals(1, requests)
        assertEquals(SignersResponse(emptyList(), emptyList()), store.signers())
    }

    @Test
    fun due_downloadsAndReplacesThePackage() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + 7.hours
        reply = { pkg(clock.now(), "i1", "i2") }

        assertEquals(DownloadResult.Done(2), refresher().refreshIfDue())

        assertEquals(1, requests)
        assertEquals(setOf("i1", "i2"), store.packageInfo()?.installationIds)
        assertEquals(clock.now(), store.packageInfo()?.downloadedAt)
    }

    @Test
    fun refresh_noConnection_keepsOldPackage() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + 7.hours
        reply = { error("no connection") }

        assertEquals(DownloadResult.NoConnection, refresher().refreshIfDue())

        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
        assertEquals(downloadedAt, store.packageInfo()?.downloadedAt)
    }

    @Test
    fun refresh_failed_keepsOldPackage() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + 7.hours
        reply = { HttpStatusCode.InternalServerError }

        assertEquals(DownloadResult.Failed, refresher().refreshIfDue())

        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
    }

    @Test
    fun refresh_waitsForARunningSync() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + 7.hours
        reply = { pkg(clock.now(), "i1") }
        // Holds the engine's lock the way a running sync pass does
        val syncing = CompletableDeferred<Unit>()
        val pass = async { engine.whenNotSyncing { syncing.await() } }
        val refresh = async { refresher().refreshIfDue() }

        assertEquals(0, requests, "the download must wait for the sync pass")

        syncing.complete(Unit)
        pass.await()
        assertEquals(DownloadResult.Done(1), refresh.await())
        assertTrue(requests == 1)
    }

    @Test
    fun refresh_keepsUnsentVisitChanges() = runTest {
        storePackage(downloadedAt, "i1", "i-v1")
        // A visit opened on the device, with one change not yet sent
        val localVisit = VisitResponse(
            id = "v1",
            installation = VisitInstallationDto("i-v1", "Inst v1", "c1", "Cliente", "100"),
            status = VisitStatus.IN_PROGRESS,
            workshop = workshop,
            technician = UserRefDto("tech-1", "Tecnico"),
            openedAt = "2026-12-04T10:00:00Z",
            visitDate = "2026-12-04",
            extinguishers = emptyList(),
            blockers = emptyList(),
            rejectionReasons = emptyList(),
        )
        val change = OutboxChange(ChangeKind.OPEN, "v1", "POST", "installations/i-v1/visits", """{"open":"v1"}""", ifMatch = null)
        store.saveAndEnqueue(localVisit, change, owner = "tech-1")
        // The office's new package no longer contains installation i-v1
        clock.now = downloadedAt + 7.hours
        reply = { pkg(clock.now(), "i1") }

        assertEquals(DownloadResult.Done(1), refresher().refreshIfDue())

        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
        assertEquals("v1", store.visit("v1")?.id, "the local visit must stay")
        assertEquals(listOf("v1"), store.pending().map { it.change.visitId }, "the unsent change must stay queued")
    }

    @Test
    fun exactlyAtTheAge_refreshes() = runTest {
        storePackage(downloadedAt, "i1")
        clock.now = downloadedAt + maxAge - 1.minutes
        assertNull(refresher().refreshIfDue())
        clock.now = downloadedAt + maxAge
        reply = { pkg(clock.now(), "i1") }
        assertEquals(DownloadResult.Done(1), refresher().refreshIfDue())
    }
}
