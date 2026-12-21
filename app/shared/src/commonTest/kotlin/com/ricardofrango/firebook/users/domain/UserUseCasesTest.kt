package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.users.CreatedUser
import com.ricardofrango.firebook.users.FakeUsersRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UserUseCasesTest {
    private val repository = FakeUsersRepository()

    @Test
    fun create_trimsAndSends() = runTest {
        val result = CreateUserUseCase(repository)("  Ana Mendes ", " ana@alarmes24.pt ", setOf(Role.ADMINISTRATIVE), " ")

        assertIs<CreateUserResult.Success>(result)
        assertEquals(listOf(CreatedUser("ana@alarmes24.pt", "Ana Mendes", setOf(Role.ADMINISTRATIVE), "")), repository.created)
    }

    @Test
    fun create_validatesInOrder_withoutCallingTheServer() = runTest {
        val create = CreateUserUseCase(repository)

        assertEquals(CreateUserResult.MissingName, create("  ", "nope", emptySet(), ""))
        assertEquals(CreateUserResult.InvalidEmail, create("Ana", "ana@", emptySet(), ""))
        assertEquals(CreateUserResult.MissingRole, create("Ana", "ana@alarmes24.pt", emptySet(), ""))
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun update_trimsAndValidates() = runTest {
        val update = UpdateUserUseCase(repository)

        assertEquals(UpdateUserResult.MissingName, update("1", " ", "a@b.pt", setOf(Role.ADMINISTRATIVE), true, ""))
        assertEquals(UpdateUserResult.InvalidEmail, update("1", "Ana", "a@b", setOf(Role.ADMINISTRATIVE), true, ""))
        assertIs<UpdateUserResult.Success>(update("1", " Ana ", " a@b.pt ", setOf(Role.ADMINISTRATIVE), false, ""))
        assertEquals("Ana", repository.updated.single().name)
        assertEquals("a@b.pt", repository.updated.single().email)
    }

    @Test
    fun create_needsAProfile_andANifForATechnicianInCharge() = runTest {
        val create = CreateUserUseCase(repository)

        assertEquals(CreateUserResult.MissingRole, create("Ana", "ana@alarmes24.pt", emptySet(), ""))
        assertEquals(CreateUserResult.MissingNif, create("Ana", "ana@alarmes24.pt", setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN), " "))
        assertEquals(CreateUserResult.InvalidNif, create("Ana", "ana@alarmes24.pt", setOf(Role.TECHNICIAN_IN_CHARGE), "123456788"))
        // Optional for the others, but checked when given
        assertEquals(CreateUserResult.InvalidNif, create("Ana", "ana@alarmes24.pt", setOf(Role.ADMINISTRATIVE), "12345"))
        assertTrue(repository.created.isEmpty())

        assertIs<CreateUserResult.Success>(create("Ana", "ana@alarmes24.pt", setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN), " 123456789 "))
        assertEquals(setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN), repository.created.single().roles)
        assertEquals("123456789", repository.created.single().nif)
    }

    @Test
    fun update_validatesTheProfilesAndTheNif_andSendsAnEmptyNifToClearIt() = runTest {
        val update = UpdateUserUseCase(repository)

        assertEquals(UpdateUserResult.MissingRole, update("1", "Ana", "a@b.pt", emptySet(), true, ""))
        assertEquals(UpdateUserResult.MissingNif, update("1", "Ana", "a@b.pt", setOf(Role.TECHNICIAN_IN_CHARGE), true, ""))
        assertEquals(UpdateUserResult.InvalidNif, update("1", "Ana", "a@b.pt", setOf(Role.TECHNICIAN_IN_CHARGE), true, "123456788"))
        assertTrue(repository.updated.isEmpty())

        assertIs<UpdateUserResult.Success>(update("1", "Ana", "a@b.pt", setOf(Role.ADMINISTRATIVE), true, ""))
        assertEquals(listOf(""), repository.updatedNifs)
    }

    @Test
    fun temporaryPasswords_areNotPrinted() {
        val created = CreateUserResult.Success(com.ricardofrango.firebook.users.managedUser("1"), "secret-temporary")
        val reset = ResetPasswordResult.Success(com.ricardofrango.firebook.users.managedUser("1"), "secret-temporary")

        assertTrue("secret-temporary" !in created.toString())
        assertTrue("secret-temporary" !in reset.toString())
    }
}
