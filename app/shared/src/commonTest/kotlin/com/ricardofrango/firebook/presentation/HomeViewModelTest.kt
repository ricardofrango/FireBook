package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import com.ricardofrango.firebook.settings.InMemoryDeviceSettings
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.planning.FakePlanningRepository
import com.ricardofrango.firebook.planning.domain.GetPlanningSummaryUseCase
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.planning.testSummary
import com.ricardofrango.firebook.offline.FakeOfflineHomeSource
import com.ricardofrango.firebook.offline.NoOfflineHome
import com.ricardofrango.firebook.offline.FakePendingOfflineChanges
import com.ricardofrango.firebook.offline.OfflineHomeSource
import com.ricardofrango.firebook.offline.testOfflineHome
import com.ricardofrango.firebook.presentation.account.AccountViewModel
import com.ricardofrango.firebook.presentation.account.LogoutBlocked
import com.ricardofrango.firebook.presentation.account.LogoutError
import com.ricardofrango.firebook.presentation.home.HomeError
import com.ricardofrango.firebook.presentation.home.HomeUiState
import com.ricardofrango.firebook.presentation.home.HomeViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository()
    private val planning = FakePlanningRepository()

    private fun viewModel(offline: OfflineHomeSource = NoOfflineHome) =
        HomeViewModel(GetCurrentUserUseCase(repository), GetPlanningSummaryUseCase(planning), offline)

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun technicians_seeTheirInstallationsFirst_andCanSeeAll() = runTest(dispatcher) {
        val viewModel = viewModel()
        assertEquals(HomeUiState.Loading, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        val content = assertIs<HomeUiState.Content>(viewModel.uiState.value)
        assertEquals(testUser, content.user)
        assertEquals(testSummary("i1"), content.summary)
        assertTrue(content.mine)
        assertTrue(content.canChooseMine)
        assertEquals(TechnicianChoice.Is(testUser.id), planning.summaries.single())

        viewModel.onMineChanged(false)
        assertTrue(assertIs<HomeUiState.Content>(viewModel.uiState.value).refreshing)
        testScheduler.advanceUntilIdle()
        assertFalse(assertIs<HomeUiState.Content>(viewModel.uiState.value).mine)
        assertEquals(TechnicianChoice.Any, planning.summaries.last())
    }

    @Test
    fun office_seesEverything() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.Success(testUser.copy(roles = setOf(Role.ADMINISTRATIVE)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val content = assertIs<HomeUiState.Content>(viewModel.uiState.value)
        assertFalse(content.canChooseMine)
        assertEquals(TechnicianChoice.Any, planning.summaries.single())
    }

    @Test
    fun technicianInCharge_whoIsAlsoMaintenanceTechnician_validatesVisitsAndSeesOnlyTheirsFirst() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.Success(testUser.copy(roles = setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val content = assertIs<HomeUiState.Content>(viewModel.uiState.value)
        assertTrue(content.canValidateVisits)
        assertTrue(content.canChooseMine)
        assertEquals(TechnicianChoice.Is(testUser.id), planning.summaries.single())
    }

    @Test
    fun maintenanceTechnician_aloneDoesNotValidateVisits() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.Success(testUser)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(assertIs<HomeUiState.Content>(viewModel.uiState.value).canValidateVisits)
    }

    @Test
    fun showsErrorsAndRetries() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.NoConnection
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Error(HomeError.NO_CONNECTION), viewModel.uiState.value)

        repository.currentUserResult = CurrentUserResult.Success(testUser)
        planning.summaryResult = LoadResult.UnexpectedError
        viewModel.load()
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Error(HomeError.UNEXPECTED), viewModel.uiState.value)

        planning.summaryResult = LoadResult.Loaded(testSummary())
        viewModel.load()
        testScheduler.advanceUntilIdle()
        assertIs<HomeUiState.Content>(viewModel.uiState.value)
    }

    private fun account(pending: FakePendingOfflineChanges): AccountViewModel {
        repository.isSignedIn.value = true
        repository.signedInUser.value = testUser
        return AccountViewModel(
            ObserveSignedInUserUseCase(repository),
            LogoutUseCase(repository),
            pending,
            SaveSignatureUseCase(repository),
            ThemeSettings(InMemoryDeviceSettings()),
            AppConfig.create("dev", ""),
        )
    }

    @Test
    fun noConnection_showsTheOfflineHome_whenTheDeviceHasOne() = runTest(dispatcher) {
        planning.summaryResult = LoadResult.NoConnection
        val home = testOfflineHome()
        val viewModel = viewModel(FakeOfflineHomeSource(home))
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Offline(home), viewModel.uiState.value)
    }

    @Test
    fun noConnection_withoutAPackage_showsTheError() = runTest(dispatcher) {
        planning.summaryResult = LoadResult.NoConnection
        val viewModel = viewModel(FakeOfflineHomeSource(null))
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Error(HomeError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun userUnknownWithoutConnection_stillShowsTheOfflineHome() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.NoConnection
        val home = testOfflineHome()
        val viewModel = viewModel(FakeOfflineHomeSource(home))
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Offline(home), viewModel.uiState.value)
    }

    @Test
    fun accountMenu_showsTheUser_andLogsOut_whenNothingWaits() = runTest(dispatcher) {
        val account = account(FakePendingOfflineChanges(pending = 0))
        assertEquals(testUser, account.user.value)

        account.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.logoutCalls)
        assertEquals(false, repository.isSignedIn.value)
        assertNull(account.logoutBlocked.value)
    }

    @Test
    fun logout_isRefused_whileChangesWaitOnTheDevice() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, online = true)
        val account = account(pending)

        account.logout()
        testScheduler.advanceUntilIdle()

        // Refused, with the reason; nothing is sent or deleted until the technician asks
        assertEquals(LogoutBlocked(mine = 3, othersWaiting = false, online = true, sending = false), account.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)
        assertEquals(true, repository.isSignedIn.value)
        assertEquals(3, pending.pending.value)
        assertEquals(0, pending.passes)

        // Closing the refusal does not log out either
        account.dismissLogoutBlocked()
        testScheduler.advanceUntilIdle()
        assertNull(account.logoutBlocked.value)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(0, repository.logoutCalls)
    }

    @Test
    fun logout_isRefused_offline_withNoWayToSend() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 2, online = false)
        val account = account(pending)

        account.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutBlocked(mine = 2, othersWaiting = false, online = false, sending = false), account.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)
        assertEquals(2, pending.pending.value)
    }

    @Test
    fun sendNow_runsAPass_andLogoutIsAllowedOnceTheOutboxIsEmpty() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, online = true)
        val account = account(pending)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(3, account.logoutBlocked.value?.mine)

        account.sendNow()
        testScheduler.advanceUntilIdle()

        assertEquals(1, pending.passes)
        // Everything sent: the refusal closes by itself, and logout now goes through
        assertNull(account.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(1, repository.logoutCalls)
    }

    @Test
    fun sendNow_thatCannotReachTheServer_keepsLogoutRefused() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, online = true)
        val account = account(pending)
        account.logout()
        testScheduler.advanceUntilIdle()

        // The pass finds no connection: the changes stay, and the refusal now says so
        pending.isOnline.value = false
        account.sendNow()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutBlocked(mine = 3, othersWaiting = false, online = false, sending = false), account.logoutBlocked.value)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(0, repository.logoutCalls)
    }

    // N-7: the count is the signed-in technician's; another technician's changes are mentioned, never counted

    @Test
    fun logoutRefusal_countsOnlyTheSignedInTechniciansChanges() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 2, online = true, others = 5)
        val account = account(pending)

        account.logout()
        testScheduler.advanceUntilIdle()

        val blocked = account.logoutBlocked.value
        assertEquals(LogoutBlocked(mine = 2, othersWaiting = true, online = true, sending = false), blocked)
        assertTrue(blocked!!.canSend)
        assertEquals(0, repository.logoutCalls)
    }

    @Test
    fun logout_isStillRefused_whenOnlyAnotherTechniciansChangesWait() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 0, online = true, others = 4)
        val account = account(pending)

        account.logout()
        testScheduler.advanceUntilIdle()

        val blocked = account.logoutBlocked.value
        assertEquals(LogoutBlocked(mine = 0, othersWaiting = true, online = true, sending = false), blocked)
        // Nothing of this technician to send: no "Enviar agora"
        assertFalse(blocked!!.canSend)
        assertEquals(0, repository.logoutCalls)
        assertEquals(true, repository.isSignedIn.value)
    }

    // Logout always needs the server

    @Test
    fun logout_isRefusedOffline_andTheSessionStays() = runTest(dispatcher) {
        repository.logoutResult = LogoutResult.NoConnection
        val account = account(FakePendingOfflineChanges(pending = 0))

        account.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutError.NO_CONNECTION, account.logoutError.value)
        assertNull(account.logoutBlocked.value)
        assertEquals(1, repository.logoutCalls)
        assertEquals(true, repository.isSignedIn.value)
        assertEquals(testUser, account.user.value)

        account.dismissLogoutBlocked()
        assertNull(account.logoutError.value)
    }

    @Test
    fun logout_whenTheServerFails_keepsTheSession() = runTest(dispatcher) {
        repository.logoutResult = LogoutResult.UnexpectedError
        val account = account(FakePendingOfflineChanges(pending = 0))

        account.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutError.UNEXPECTED, account.logoutError.value)
        assertEquals(true, repository.isSignedIn.value)
    }

    @Test
    fun logout_online_withAnEmptyOutbox_endsTheSession() = runTest(dispatcher) {
        val account = account(FakePendingOfflineChanges(pending = 0, online = true))

        account.logout()
        testScheduler.advanceUntilIdle()

        assertNull(account.logoutError.value)
        assertEquals(1, repository.logoutCalls)
        assertEquals(false, repository.isSignedIn.value)
    }
}
