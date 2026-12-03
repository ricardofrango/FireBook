package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.credentials.PasswordSaveRequest
import com.ricardofrango.firebook.credentials.PasswordSaveRequests
import com.ricardofrango.firebook.presentation.login.LoginError
import com.ricardofrango.firebook.presentation.login.LoginUiState
import com.ricardofrango.firebook.presentation.login.LoginViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LoginViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository()
    private val saveRequests = PasswordSaveRequests()
    private lateinit var viewModel: LoginViewModel

    @BeforeTest
    fun before() {
        setUp()
        viewModel = LoginViewModel(LoginUseCase(repository), saveRequests)
    }

    @AfterTest
    fun after() = tearDown()

    @Test
    fun startsIdle() {
        assertEquals(LoginUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun login_showsLoadingThenReturnsToIdleOnSuccess() = runTest(dispatcher) {
        viewModel.login("ana@example.com", "password")
        assertEquals(LoginUiState.Loading, viewModel.uiState.value)

        testScheduler.advanceUntilIdle()

        assertEquals(LoginUiState.Idle, viewModel.uiState.value)
        assertEquals(true, repository.isSignedIn.value)
    }

    @Test
    fun login_mapsEachFailureToAnError() = runTest(dispatcher) {
        val cases = mapOf(
            LoginResult.InvalidCredentials to LoginError.INVALID_CREDENTIALS,
            LoginResult.TooManyAttempts to LoginError.TOO_MANY_ATTEMPTS,
            LoginResult.NoConnection to LoginError.NO_CONNECTION,
            LoginResult.ServerNotConfigured to LoginError.SERVER_NOT_CONFIGURED,
            LoginResult.UnexpectedError to LoginError.UNEXPECTED,
        )
        cases.forEach { (result, error) ->
            repository.loginResult = result
            viewModel.login("ana@example.com", "password")
            testScheduler.advanceUntilIdle()
            assertEquals(LoginUiState.Error(error), viewModel.uiState.value, result.toString())
        }
    }

    @Test
    fun login_validatesFormBeforeCallingServer() = runTest(dispatcher) {
        viewModel.login("", "")
        testScheduler.advanceUntilIdle()
        assertEquals(LoginUiState.Error(LoginError.MISSING_FIELDS), viewModel.uiState.value)

        viewModel.login("ana", "password")
        testScheduler.advanceUntilIdle()
        assertEquals(LoginUiState.Error(LoginError.INVALID_EMAIL), viewModel.uiState.value)

        assertEquals(0, repository.loginCalls.size)
    }

    @Test
    fun login_ignoresSecondSubmitWhileLoading() = runTest(dispatcher) {
        viewModel.login("ana@example.com", "password")
        viewModel.login("ana@example.com", "password")
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.loginCalls.size)
    }

    @Test
    fun editingTheFormClearsTheError() = runTest(dispatcher) {
        repository.loginResult = LoginResult.InvalidCredentials
        viewModel.login("ana@example.com", "wrong")
        testScheduler.advanceUntilIdle()

        viewModel.onInputChanged()

        assertEquals(LoginUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun login_success_offersToSaveWithTheServersEmail() = runTest(dispatcher) {
        viewModel.login("Ana@Example.com", "my-password-123")
        testScheduler.advanceUntilIdle()

        assertEquals(PasswordSaveRequest(testUser.email, "my-password-123"), saveRequests.requests.first())
    }

    @Test
    fun login_failure_offersNothing() = runTest(dispatcher) {
        repository.loginResult = LoginResult.InvalidCredentials
        viewModel.login("ana@example.com", "wrong-password")
        testScheduler.advanceUntilIdle()

        assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
    }

    @Test
    fun login_withTemporaryPassword_offersNothing() = runTest(dispatcher) {
        repository.loginResult = LoginResult.Success(testUser.copy(mustChangePassword = true))
        viewModel.login("ana@example.com", "temporary-password")
        testScheduler.advanceUntilIdle()

        assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
    }

    @Test
    fun loginFromPasswordManager_signsIn_andOffersNothingToSave() = runTest(dispatcher) {
        viewModel.loginFromPasswordManager("ana@example.com", "my-password-123")
        assertEquals(LoginUiState.Loading, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        assertEquals(LoginUiState.Idle, viewModel.uiState.value)
        assertEquals(true, repository.isSignedIn.value)
        assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
    }

    @Test
    fun loginFromPasswordManager_failure_showsTheError() = runTest(dispatcher) {
        repository.loginResult = LoginResult.InvalidCredentials
        viewModel.loginFromPasswordManager("ana@example.com", "changed-elsewhere")
        testScheduler.advanceUntilIdle()

        assertEquals(LoginUiState.Error(LoginError.INVALID_CREDENTIALS), viewModel.uiState.value)
        assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
    }
}
