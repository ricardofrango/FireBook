package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.presentation.users.UsersError
import com.ricardofrango.firebook.presentation.users.UsersUiState
import com.ricardofrango.firebook.presentation.users.UsersViewModel
import com.ricardofrango.firebook.users.FakeUsersRepository
import com.ricardofrango.firebook.users.domain.GetUsersUseCase
import com.ricardofrango.firebook.users.domain.UsersResult
import com.ricardofrango.firebook.users.managedUser
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UsersViewModelTest : ViewModelTest() {

    private val auth = FakeAuthRepository().apply { signIn(testUser.copy(id = "admin", roles = setOf(Role.ADMINISTRATOR))) }
    private val repository = FakeUsersRepository()
    private val admin = managedUser("admin", name = "Ana Mendes", email = "ana@alarmes24.pt", role = Role.ADMINISTRATOR)
    private val bruno = managedUser("2", name = "Bruno Carvalho", email = "bruno@alarmes24.pt")
    private val carla = managedUser("3", name = "Carla Ribeiro", email = "carla@alarmes24.pt", role = Role.ADMINISTRATIVE)

    private fun viewModel() = UsersViewModel(GetUsersUseCase(repository), ObserveSignedInUserUseCase(auth))

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun loadsTheUsers() = runTest(dispatcher) {
        repository.listResult = UsersResult.Success(listOf(admin, bruno, carla))
        val viewModel = viewModel()
        assertEquals(UsersUiState.Loading, viewModel.uiState.value)

        testScheduler.advanceUntilIdle()

        assertEquals(UsersUiState.Content(listOf(admin, bruno, carla), hasOtherUsers = true), viewModel.uiState.value)
        assertEquals(bruno, viewModel.user("2"))
    }

    @Test
    fun onlyTheSignedInAdministrator_isTheEmptyState() = runTest(dispatcher) {
        repository.listResult = UsersResult.Success(listOf(admin))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(assertIs<UsersUiState.Content>(viewModel.uiState.value).hasOtherUsers)
    }

    @Test
    fun filtersByNameOrEmail_andByProfile() = runTest(dispatcher) {
        repository.listResult = UsersResult.Success(listOf(admin, bruno, carla))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onQueryChanged("  BRUNO ")
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(bruno), assertIs<UsersUiState.Content>(viewModel.uiState.value).users)

        viewModel.onQueryChanged("carla@")
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(carla), assertIs<UsersUiState.Content>(viewModel.uiState.value).users)

        viewModel.onQueryChanged("")
        viewModel.onRoleFilterChanged(Role.ADMINISTRATOR)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(admin), assertIs<UsersUiState.Content>(viewModel.uiState.value).users)

        viewModel.onQueryChanged("bruno")
        testScheduler.advanceUntilIdle()
        val content = assertIs<UsersUiState.Content>(viewModel.uiState.value)
        assertTrue(content.users.isEmpty())
        assertTrue(content.hasOtherUsers)
    }

    @Test
    fun profileFilter_findsAUserByAnyOfTheirProfiles() = runTest(dispatcher) {
        val diogo = managedUser("4", roles = setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN))
        repository.listResult = UsersResult.Success(listOf(admin, diogo))
        val viewModel = viewModel()

        viewModel.onRoleFilterChanged(Role.MAINTENANCE_TECHNICIAN)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(diogo), assertIs<UsersUiState.Content>(viewModel.uiState.value).users)

        viewModel.onRoleFilterChanged(Role.TECHNICIAN_IN_CHARGE)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(diogo), assertIs<UsersUiState.Content>(viewModel.uiState.value).users)
    }

    @Test
    fun showsErrorAndRetries() = runTest(dispatcher) {
        repository.listResult = UsersResult.NoConnection
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(UsersUiState.Error(UsersError.NO_CONNECTION), viewModel.uiState.value)

        val states = mutableListOf<UsersUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { states += it } }
        testScheduler.runCurrent()
        repository.listResult = UsersResult.Success(listOf(admin, bruno))
        viewModel.load()
        testScheduler.advanceUntilIdle()

        assertEquals(UsersUiState.Error(UsersError.NO_CONNECTION), states.first())
        assertTrue(UsersUiState.Loading in states)
        assertIs<UsersUiState.Content>(states.last())
    }

    @Test
    fun quietReload_keepsTheListOnScreen() = runTest(dispatcher) {
        repository.listResult = UsersResult.Success(listOf(admin, bruno))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val states = mutableListOf<UsersUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { states += it } }
        testScheduler.runCurrent()
        repository.listResult = UsersResult.Success(listOf(admin, bruno, carla))
        viewModel.load(quietly = true)
        testScheduler.advanceUntilIdle()

        assertTrue(UsersUiState.Loading !in states)
        assertEquals(3, assertIs<UsersUiState.Content>(states.last()).users.size)
        assertEquals(2, repository.listCalls)
    }
}
