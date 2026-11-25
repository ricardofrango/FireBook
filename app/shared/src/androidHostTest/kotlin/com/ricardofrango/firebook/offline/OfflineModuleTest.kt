package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.di.appModules
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.presentation.home.HomeViewModel
import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import com.ricardofrango.firebook.presentation.offline.SyncViewModel
import com.ricardofrango.firebook.presentation.visit.VisitConcludeViewModel
import com.ricardofrango.firebook.presentation.visit.VisitRecordViewModel
import com.ricardofrango.firebook.presentation.visit.VisitReviewViewModel
import com.ricardofrango.firebook.presentation.visit.VisitStartViewModel
import com.ricardofrango.firebook.presentation.visit.VisitValidationViewModel
import com.ricardofrango.firebook.presentation.visit.VisitViewModel
import com.ricardofrango.firebook.visits.data.VisitsRepositoryImpl
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertSame

/**
 * The Android Koin graph with the offline module: the shared modules plus [offlineCoreModule], with an in-memory
 * database (or none, as when it cannot be opened) in place of the encrypted one. The parts of `offlineModule` that
 * need an Android context are the storage, the notice's preferences and the scheduler. Each screen of the offline
 * flow resolves its view model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineModuleTest {

    private object NoTokens : TokenStorage {
        override fun read(): SessionTokens? = null
        override fun write(tokens: SessionTokens) = Unit
        override fun clear() = Unit
    }

    private object NoFlag : PersistentFlag {
        override fun get() = false
        override fun set(value: Boolean) = Unit
    }

    private lateinit var koin: Koin

    @BeforeTest
    fun setUp() {
        // View models load in init on Main; never advanced, so nothing reaches the network
        Dispatchers.setMain(StandardTestDispatcher())
        start(OfflineStorage.Ready(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }))
    }

    private fun start(storage: OfflineStorage) {
        if (::koin.isInitialized) koin.close()
        val androidParts = module {
            single<OfflineStorage> { storage }
            single { DatabaseResetNotice(NoFlag) }
            single { HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }) }
        }
        koin = koinApplication {
            allowOverride(true)
            modules(appModules(AppConfig.create("dev", "http://localhost:8080"), NoTokens) + androidParts + offlineCoreModule())
        }.koin
    }

    @AfterTest
    fun tearDown() {
        koin.close()
        Dispatchers.resetMain()
    }

    @Test
    fun visitsRepository_isTheOfflineOne() {
        assertIs<OfflineVisitsRepository>(koin.get<VisitsRepository>())
    }

    @Test
    fun withNoOfflineDatabase_visitsGoOnline_andTheVisitScreensStillResolve() {
        start(OfflineStorage.Unavailable(IllegalStateException("cannot open")))

        assertIs<VisitsRepositoryImpl>(koin.get<VisitsRepository>())
        koin.get<HomeViewModel>()
        koin.get<VisitStartViewModel> { parametersOf("installation-1") }
        koin.get<VisitViewModel> { parametersOf("visit-1") }
        koin.get<VisitRecordViewModel> { parametersOf("visit-1", "extinguisher-1", false) }
        koin.get<VisitConcludeViewModel> { parametersOf("visit-1") }
    }

    @Test
    fun syncEngine_isOneInstance() {
        assertSame(koin.get<SyncEngine>(), koin.get<SyncEngine>())
    }

    @Test
    fun homeCard_andSyncScreens_resolveTheirViewModels() {
        koin.get<HomeViewModel>()
        koin.get<PrepareViewModel>()
        koin.get<SyncViewModel>()
    }

    @Test
    fun visitScreens_resolveTheirViewModels() {
        koin.get<VisitStartViewModel> { parametersOf("installation-1") }
        koin.get<VisitViewModel> { parametersOf("visit-1") }
        koin.get<VisitRecordViewModel> { parametersOf("visit-1", "extinguisher-1", false) }
        koin.get<VisitConcludeViewModel> { parametersOf("visit-1") }
        koin.get<VisitReviewViewModel> { parametersOf("visit-1") }
        koin.get<VisitValidationViewModel>()
    }
}
