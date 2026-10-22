package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.presentation.home.HomeError
import com.ricardofrango.firebook.presentation.home.HomeUiState
import com.ricardofrango.firebook.presentation.home.HomeViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository()

    private fun viewModel() = HomeViewModel(GetCurrentUserUseCase(repository), LogoutUseCase(repository))

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun loadsTheSignedInUser() = runTest(dispatcher) {
        val viewModel = viewModel()
        assertEquals(HomeUiState.Loading, viewModel.uiState.value)

        testScheduler.advanceUntilIdle()

        assertEquals(HomeUiState.Content(testUser), viewModel.uiState.value)
    }

    @Test
    fun showsErrorAndRetries() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.NoConnection
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(HomeUiState.Error(HomeError.NO_CONNECTION), viewModel.uiState.value)

        repository.currentUserResult = CurrentUserResult.Success(testUser)
        viewModel.loadUser()
        testScheduler.advanceUntilIdle()

        assertEquals(HomeUiState.Content(testUser), viewModel.uiState.value)
    }

    @Test
    fun unexpectedFailureShowsError() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.UnexpectedError
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(HomeUiState.Error(HomeError.UNEXPECTED), viewModel.uiState.value)
    }

    @Test
    fun logoutEndsTheSession() = runTest(dispatcher) {
        repository.isSignedIn.value = true
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.logout()
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.logoutCalls)
        assertEquals(false, repository.isSignedIn.value)
    }
}
