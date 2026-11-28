package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.offline.FakePendingOfflineChanges
import com.ricardofrango.firebook.presentation.account.LogoutBlocked
import com.ricardofrango.firebook.presentation.account.LogoutError
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordError
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordUiState
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ChangePasswordViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository().apply { signIn(testUser.copy(mustChangePassword = true)) }

    private val pending = FakePendingOfflineChanges()

    private fun viewModel() = ChangePasswordViewModel(ChangePasswordUseCase(repository), LogoutUseCase(repository), pending)

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun change_succeeds_andClearsTheTemporaryPassword() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.change("temporary-1", "my-new-password", "my-new-password")
        assertEquals(ChangePasswordUiState.Saving, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        assertEquals(ChangePasswordUiState.Changed, viewModel.uiState.value)
        assertFalse(repository.signedInUser.value!!.mustChangePassword)

        viewModel.onInputChanged()
        assertEquals(ChangePasswordUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun errors_mapToTheirFields() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.change("temporary-1", "short", "short")
        testScheduler.advanceUntilIdle()
        assertEquals(ChangePasswordUiState.Error(ChangePasswordError.TOO_SHORT), viewModel.uiState.value)

        viewModel.change("temporary-1", "my-new-password", "other-password")
        testScheduler.advanceUntilIdle()
        assertEquals(ChangePasswordUiState.Error(ChangePasswordError.MISMATCH), viewModel.uiState.value)

        repository.changePasswordResult = ChangePasswordResult.WrongCurrentPassword
        viewModel.change("wrong", "my-new-password", "my-new-password")
        testScheduler.advanceUntilIdle()
        assertEquals(ChangePasswordUiState.Error(ChangePasswordError.WRONG_CURRENT), viewModel.uiState.value)

        repository.changePasswordResult = ChangePasswordResult.NoConnection
        viewModel.change("temporary-1", "my-new-password", "my-new-password")
        testScheduler.advanceUntilIdle()
        assertEquals(ChangePasswordUiState.Error(ChangePasswordError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun logout_endsTheSession() = runTest(dispatcher) {
        viewModel().logout()
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.logoutCalls)
    }

    @Test
    fun forcedScreenLogout_isRefused_whileChangesWaitOnTheDevice() = runTest(dispatcher) {
        pending.pending.value = 2
        val viewModel = viewModel()

        viewModel.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutBlocked(mine = 2, othersWaiting = false, online = true, sending = false), viewModel.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)
        assertEquals(2, pending.pending.value)

        // "Enviar agora" sends them; then the logout goes through
        viewModel.sendNow()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.logoutBlocked.value)
        viewModel.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(1, repository.logoutCalls)
    }

    @Test
    fun forcedScreenLogout_isRefusedOffline_andTheSessionStays() = runTest(dispatcher) {
        repository.isSignedIn.value = true
        repository.logoutResult = LogoutResult.NoConnection
        val viewModel = viewModel()

        viewModel.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(LogoutError.NO_CONNECTION, viewModel.logoutError.value)
        assertEquals(true, repository.isSignedIn.value)

        // Online with nothing waiting: the logout goes through
        viewModel.dismissLogoutBlocked()
        repository.logoutResult = LogoutResult.LoggedOut
        viewModel.logout()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.logoutError.value)
        assertEquals(false, repository.isSignedIn.value)
    }
}
