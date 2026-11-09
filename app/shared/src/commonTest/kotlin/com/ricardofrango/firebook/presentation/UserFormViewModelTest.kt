package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.presentation.userform.UserFormError
import com.ricardofrango.firebook.presentation.userform.UserFormUiState
import com.ricardofrango.firebook.presentation.userform.UserFormViewModel
import com.ricardofrango.firebook.users.FakeUsersRepository
import com.ricardofrango.firebook.users.domain.CreateUserResult
import com.ricardofrango.firebook.users.domain.CreateUserUseCase
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.ResetPasswordResult
import com.ricardofrango.firebook.users.domain.ResetUserPasswordUseCase
import com.ricardofrango.firebook.users.domain.UpdateUserResult
import com.ricardofrango.firebook.users.domain.UpdateUserUseCase
import com.ricardofrango.firebook.users.managedUser
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserFormViewModelTest : ViewModelTest() {

    private val auth = FakeAuthRepository().apply { signIn(testUser.copy(id = "admin", role = Role.ADMINISTRATOR)) }
    private val repository = FakeUsersRepository()
    private val bruno = managedUser("2", name = "Bruno Carvalho", email = "bruno@alarmes24.pt")

    private fun viewModel(editing: ManagedUser? = null) = UserFormViewModel(
        editing,
        CreateUserUseCase(repository),
        UpdateUserUseCase(repository),
        ResetUserPasswordUseCase(repository),
        ObserveSignedInUserUseCase(auth),
    )

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun create_showsTheTemporaryPasswordOnce() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("Joana Pires", "joana@alarmes24.pt", Role.ADMINISTRATIVE)
        assertEquals(UserFormUiState.Saving, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.TemporaryPassword("temporary-1", reset = false), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.toString().contains("temporary-1"))
    }

    @Test
    fun create_errorsAreShown_andClearedOnInput() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("", "joana@alarmes24.pt", Role.ADMINISTRATIVE)
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.MISSING_NAME), viewModel.uiState.value)

        viewModel.onInputChanged()
        assertEquals(UserFormUiState.Idle, viewModel.uiState.value)

        repository.createResult = CreateUserResult.EmailInUse
        viewModel.create("Joana", "bruno@alarmes24.pt", Role.ADMINISTRATIVE)
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.EMAIL_IN_USE), viewModel.uiState.value)

        repository.createResult = CreateUserResult.NoConnection
        viewModel.create("Joana", "joana@alarmes24.pt", null)
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.MISSING_ROLE), viewModel.uiState.value)
    }

    @Test
    fun secondSubmitWhileSaving_isIgnored() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("Joana", "joana@alarmes24.pt", Role.ADMINISTRATIVE)
        viewModel.create("Joana", "joana@alarmes24.pt", Role.ADMINISTRATIVE)
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.created.size)
    }

    @Test
    fun save_closesTheForm() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        viewModel.save("Bruno C.", bruno.email, Role.COORDINATOR_TECHNICIAN, active = false)
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.Saved, viewModel.uiState.value)
        assertEquals(bruno.copy(name = "Bruno C.", role = Role.COORDINATOR_TECHNICIAN, active = false), repository.updated.single())
    }

    @Test
    fun save_serverRefusals() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        repository.updateResult = UpdateUserResult.LastAdministrator
        viewModel.save(bruno.name, bruno.email, Role.ADMINISTRATIVE, active = true)
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.LAST_ADMINISTRATOR), viewModel.uiState.value)

        repository.updateResult = UpdateUserResult.NotFound
        viewModel.save(bruno.name, bruno.email, bruno.role, active = true)
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.NOT_FOUND), viewModel.uiState.value)
    }

    @Test
    fun resetPassword_showsTheNewTemporaryPassword() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        viewModel.resetPassword()
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.TemporaryPassword("temporary-1", reset = true), viewModel.uiState.value)
        assertEquals(listOf("2"), repository.resets)

        repository.resetResult = ResetPasswordResult.NoConnection
        viewModel.resetPassword()
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun ownAccount_isRecognised() {
        assertTrue(viewModel(managedUser("admin", role = Role.ADMINISTRATOR)).isOwnAccount)
        assertFalse(viewModel(bruno).isOwnAccount)
        assertFalse(viewModel(null).isOwnAccount)
    }
}
