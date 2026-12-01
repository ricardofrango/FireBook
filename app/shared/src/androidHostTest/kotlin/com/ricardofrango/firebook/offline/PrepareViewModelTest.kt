package com.ricardofrango.firebook.offline

import androidx.lifecycle.ViewModelStore
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.presentation.offline.PrepareError
import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PrepareViewModelTest {

    private class FakeClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val downloadedAt = Instant.parse("2026-11-20T08:00:00Z")
    private val clock = FakeClock(downloadedAt + 1.minutes)

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson, clock)

    private var reply: () -> Any = { error("no reply set") }
    private var gate: CompletableDeferred<Unit>? = null
    private var requests = 0

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")

    private fun offlineInstallation(id: String) = OfflineInstallationDto(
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
        installations = ids.map(::offlineInstallation),
        workshops = listOf(workshop),
        rejectionReasons = listOf(RejectionReasonDto(code = "R1", name = "Corroido")),
    )

    /** Every view model of a test is cleared before the Main dispatcher is reset: clearing cancels its scope. */
    private val models = ViewModelStore()
    private var modelCount = 0

    private fun viewModel(): PrepareViewModel {
        val engine = MockEngine {
            requests++
            gate?.await()
            when (val r = reply()) {
                is OfflinePackageResponse -> respond(
                    ApiJson.encodeToString(OfflinePackageResponse.serializer(), r), HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
                is HttpStatusCode -> respond("", r)
                is String -> respond(r, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                else -> throw IOException("no connection")
            }
        }
        val client = HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) { json(ApiJson) }
            defaultRequest { url("https://api.test/") }
        }
        return PrepareViewModel(DownloadOfflinePackageUseCase(client, store), store, clock).also { models.put(modelCount++, it) }
    }

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest fun tearDown() {
        models.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun prepare_storesThePackage_andShowsTheDate() = runTest {
        val model = viewModel()
        assertNull(model.state.value.lastDownloadedAt)
        reply = { pkg(downloadedAt, "i1", "i2") }

        model.prepare().join()

        val state = model.state.value
        assertEquals(downloadedAt, state.lastDownloadedAt)
        assertEquals(2, state.installations)
        assertFalse(state.working)
        assertNull(state.error)
        assertEquals(setOf("i1", "i2"), store.packageInfo()?.installationIds)
    }

    @Test
    fun prepare_withoutConnection_keepsTheOldPackage_andSaysSo() = runTest {
        store.replacePackage(pkg(downloadedAt, "i1"))
        val model = viewModel()
        reply = { IOException("down") }

        model.prepare().join()

        val state = model.state.value
        assertEquals(PrepareError.NO_CONNECTION, state.error)
        assertFalse(state.working)
        assertEquals(downloadedAt, state.lastDownloadedAt)
        assertEquals(1, state.installations)
        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
    }

    @Test
    fun prepare_serverError_keepsTheOldPackage() = runTest {
        store.replacePackage(pkg(downloadedAt, "i1"))
        val model = viewModel()
        reply = { HttpStatusCode.InternalServerError }

        model.prepare().join()

        assertEquals(PrepareError.FAILED, model.state.value.error)
        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
    }

    @Test
    fun prepare_malformedBody_keepsTheOldPackage() = runTest {
        store.replacePackage(pkg(downloadedAt, "i1"))
        val model = viewModel()
        reply = { "{\"nope\": true}" }

        model.prepare().join()

        assertEquals(PrepareError.FAILED, model.state.value.error)
        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
    }

    @Test
    fun prepare_whenTheStoreFails_rollsBack_andKeepsTheOldPackage() = runTest {
        store.replacePackage(pkg(downloadedAt, "i1"))
        driver.execute(null, "CREATE TRIGGER fail_install BEFORE INSERT ON package_installation BEGIN SELECT RAISE(ABORT, 'disk full'); END", 0)
        val model = viewModel()
        reply = { pkg(downloadedAt + 1.minutes, "i2", "i3") }

        model.prepare().join()

        assertEquals(PrepareError.FAILED, model.state.value.error)
        assertFalse(model.state.value.working)
        assertEquals(setOf("i1"), store.packageInfo()?.installationIds)
        assertEquals(downloadedAt, store.packageInfo()?.downloadedAt)
    }

    @Test
    fun prepare_whileRunning_returnsTheRunningJob() = runTest {
        val model = viewModel()
        val release = CompletableDeferred<Unit>()
        gate = release
        reply = { pkg(downloadedAt, "i1") }

        val first = model.prepare()
        assertTrue(model.state.value.working)
        val second = model.prepare()
        assertSame(first, second)

        release.complete(Unit)
        first.join()

        assertFalse(model.state.value.working)
        assertEquals(1, requests)
    }

    @Test
    fun stale_after7Days() = runTest {
        store.replacePackage(pkg(downloadedAt, "i1"))
        clock.now = downloadedAt + 6.days
        assertFalse(viewModel().state.value.stale)

        clock.now = downloadedAt + 7.days
        assertFalse(viewModel().state.value.stale)

        clock.now = downloadedAt + 7.days + 1.minutes
        assertTrue(viewModel().state.value.stale)
    }

    @Test
    fun noPackage_isNotStale() = runTest {
        assertFalse(viewModel().state.value.stale)
    }
}
