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

    private val auth = FakeAuthRepository().apply { signIn(testUser.copy(id = "admin", roles = setOf(Role.ADMINISTRATOR))) }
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

        viewModel.create("Joana Pires", "joana@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "")
        assertEquals(UserFormUiState.Saving, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.TemporaryPassword("temporary-1", reset = false), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.toString().contains("temporary-1"))
    }

    @Test
    fun create_errorsAreShown_andClearedOnInput() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("", "joana@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.MISSING_NAME), viewModel.uiState.value)

        viewModel.onInputChanged()
        assertEquals(UserFormUiState.Idle, viewModel.uiState.value)

        repository.createResult = CreateUserResult.EmailInUse
        viewModel.create("Joana", "bruno@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.EMAIL_IN_USE), viewModel.uiState.value)

        repository.createResult = CreateUserResult.NoConnection
        viewModel.create("Joana", "joana@alarmes24.pt", emptySet(), "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.MISSING_ROLE), viewModel.uiState.value)
    }

    @Test
    fun secondSubmitWhileSaving_isIgnored() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("Joana", "joana@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "")
        viewModel.create("Joana", "joana@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "")
        testScheduler.advanceUntilIdle()

        assertEquals(1, repository.created.size)
    }

    @Test
    fun save_closesTheForm() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        viewModel.save("Bruno C.", bruno.email, setOf(Role.COORDINATOR_TECHNICIAN), active = false, nif = "")
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.Saved, viewModel.uiState.value)
        assertEquals(bruno.copy(name = "Bruno C.", roles = setOf(Role.COORDINATOR_TECHNICIAN), active = false), repository.updated.single())
    }

    @Test
    fun save_serverRefusals() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        repository.updateResult = UpdateUserResult.LastAdministrator
        viewModel.save(bruno.name, bruno.email, setOf(Role.ADMINISTRATIVE), active = true, nif = "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.LAST_ADMINISTRATOR), viewModel.uiState.value)

        repository.updateResult = UpdateUserResult.NotFound
        viewModel.save(bruno.name, bruno.email, bruno.roles, active = true, nif = "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.NOT_FOUND), viewModel.uiState.value)
    }

    @Test
    fun create_needsAtLeastOneProfile() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("Joana", "joana@alarmes24.pt", emptySet(), "")
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.Error(UserFormError.MISSING_ROLE), viewModel.uiState.value)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun create_aTechnicianInCharge_needsAValidNif() = runTest(dispatcher) {
        val viewModel = viewModel()
        val profiles = setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)

        viewModel.create("Joana", "joana@alarmes24.pt", profiles, "")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.MISSING_NIF), viewModel.uiState.value)

        viewModel.onInputChanged()
        viewModel.create("Joana", "joana@alarmes24.pt", profiles, "123456788")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.Error(UserFormError.INVALID_NIF), viewModel.uiState.value)
        assertTrue(repository.created.isEmpty())

        viewModel.onInputChanged()
        viewModel.create("Joana", "joana@alarmes24.pt", profiles, "123456789")
        testScheduler.advanceUntilIdle()
        assertEquals(UserFormUiState.TemporaryPassword("temporary-1", reset = false), viewModel.uiState.value)
        assertEquals(profiles, repository.created.single().roles)
        assertEquals("123456789", repository.created.single().nif)
    }

    @Test
    fun create_theNifIsOptionalForOtherProfiles() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.create("Joana", "joana@alarmes24.pt", setOf(Role.ADMINISTRATIVE, Role.COORDINATOR_TECHNICIAN), "")
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.TemporaryPassword("temporary-1", reset = false), viewModel.uiState.value)
    }

    @Test
    fun save_withTheNifEmptied_sendsItEmptyToClearIt() = runTest(dispatcher) {
        val withNif = managedUser("2", name = "Bruno Carvalho", email = "bruno@alarmes24.pt", nif = "123456789")
        val viewModel = viewModel(withNif)

        viewModel.save(withNif.name, withNif.email, withNif.roles, active = true, nif = "")
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.Saved, viewModel.uiState.value)
        assertEquals(listOf(""), repository.updatedNifs)
        assertEquals(null, repository.updated.single().nif)
    }

    @Test
    fun save_theNifIsRequiredWhileTechnicianInChargeStaysTicked() = runTest(dispatcher) {
        val viewModel = viewModel(bruno)

        viewModel.save(bruno.name, bruno.email, setOf(Role.TECHNICIAN_IN_CHARGE), active = true, nif = " ")
        testScheduler.advanceUntilIdle()

        assertEquals(UserFormUiState.Error(UserFormError.MISSING_NIF), viewModel.uiState.value)
        assertTrue(repository.updated.isEmpty())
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
