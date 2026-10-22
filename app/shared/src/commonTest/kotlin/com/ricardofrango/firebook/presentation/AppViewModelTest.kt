package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import com.ricardofrango.firebook.presentation.app.AppUiState
import com.ricardofrango.firebook.presentation.app.AppViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AppViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository()

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun followsTheSession() = runTest(dispatcher) {
        val viewModel = AppViewModel(ObserveSignedInUseCase(repository))
        assertEquals(AppUiState.SignedOut, viewModel.uiState.value)

        repository.isSignedIn.value = true
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn, viewModel.uiState.value)

        repository.isSignedIn.value = false
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedOut, viewModel.uiState.value)
    }

    @Test
    fun startsSignedInWhenASessionIsStored() {
        repository.isSignedIn.value = true

        assertEquals(AppUiState.SignedIn, AppViewModel(ObserveSignedInUseCase(repository)).uiState.value)
    }
}
