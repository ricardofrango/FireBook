package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.planning.FakePlanningRepository
import com.ricardofrango.firebook.planning.domain.GetPlanningSummaryUseCase
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.planning.testSummary
import com.ricardofrango.firebook.offline.FakePendingOfflineChanges
import com.ricardofrango.firebook.presentation.account.AccountViewModel
import com.ricardofrango.firebook.presentation.account.LogoutBlocked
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

    private fun viewModel() = HomeViewModel(GetCurrentUserUseCase(repository), GetPlanningSummaryUseCase(planning))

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
        repository.currentUserResult = CurrentUserResult.Success(testUser.copy(role = Role.ADMINISTRATIVE))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val content = assertIs<HomeUiState.Content>(viewModel.uiState.value)
        assertFalse(content.canChooseMine)
        assertEquals(TechnicianChoice.Any, planning.summaries.single())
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
        return AccountViewModel(ObserveSignedInUserUseCase(repository), LogoutUseCase(repository), pending)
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
        assertEquals(LogoutBlocked(pending = 3, online = true, sending = false), account.logoutBlocked.value)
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

        assertEquals(LogoutBlocked(pending = 2, online = false, sending = false), account.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)
        assertEquals(2, pending.pending.value)
    }

    @Test
    fun sendNow_runsAPass_andLogoutIsAllowedOnceTheOutboxIsEmpty() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, online = true)
        val account = account(pending)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(3, account.logoutBlocked.value?.pending)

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

        assertEquals(LogoutBlocked(pending = 3, online = false, sending = false), account.logoutBlocked.value)
        account.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(0, repository.logoutCalls)
    }
}
