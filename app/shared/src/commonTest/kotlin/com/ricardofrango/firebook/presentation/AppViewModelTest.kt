package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.presentation.app.AppUiState
import com.ricardofrango.firebook.presentation.app.AppViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AppViewModelTest : ViewModelTest() {

    private val repository = FakeAuthRepository()

    private fun viewModel() = AppViewModel(ObserveSignedInUseCase(repository), ObserveSignedInUserUseCase(repository))

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun followsTheSession() = runTest(dispatcher) {
        val viewModel = viewModel()
        assertEquals(AppUiState.SignedOut, viewModel.uiState.value)

        repository.signIn()
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn(isAdministrator = false, canDoMaintenance = true), viewModel.uiState.value)

        repository.isSignedIn.value = false
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedOut, viewModel.uiState.value)
    }

    @Test
    fun startsSignedInWhenASessionIsStored_beforeTheUserIsLoaded() {
        repository.isSignedIn.value = true

        assertEquals(AppUiState.SignedIn(isAdministrator = false), viewModel().uiState.value)
    }

    @Test
    fun administratorsGetTheirMenus() = runTest(dispatcher) {
        val viewModel = viewModel()
        repository.signIn(testUser.copy(role = Role.ADMINISTRATOR))
        testScheduler.advanceUntilIdle()

        assertEquals(AppUiState.SignedIn(isAdministrator = true, canManageCustomers = true, canManageExtinguishers = true, canDoMaintenance = true, canValidateVisits = true), viewModel.uiState.value)
    }

    @Test
    fun onlyTheOfficeProfilesManageCustomers_onlyCoordinatorsManageExtinguishers_andTheOfficeDoesNoMaintenance() = runTest(dispatcher) {
        val viewModel = viewModel()
        repository.signIn(testUser.copy(role = Role.MAINTENANCE_TECHNICIAN))
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn(isAdministrator = false, canManageCustomers = false, canDoMaintenance = true), viewModel.uiState.value)

        repository.signedInUser.value = testUser.copy(role = Role.ADMINISTRATIVE)
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn(isAdministrator = false, canManageCustomers = true, canManageExtinguishers = false), viewModel.uiState.value)

        repository.signedInUser.value = testUser.copy(role = Role.COORDINATOR_TECHNICIAN)
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn(isAdministrator = false, canManageCustomers = true, canManageExtinguishers = true, canDoMaintenance = true, canValidateVisits = true), viewModel.uiState.value)
    }

    @Test
    fun temporaryPassword_requiresAChange_thenContinues() = runTest(dispatcher) {
        val viewModel = viewModel()
        repository.signIn(testUser.copy(mustChangePassword = true))
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.PasswordChangeRequired, viewModel.uiState.value)

        repository.signedInUser.value = testUser
        testScheduler.advanceUntilIdle()
        assertEquals(AppUiState.SignedIn(isAdministrator = false, canDoMaintenance = true), viewModel.uiState.value)
    }
}
