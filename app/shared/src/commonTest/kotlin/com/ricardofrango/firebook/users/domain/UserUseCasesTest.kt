package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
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
        val result = CreateUserUseCase(repository)("  Ana Mendes ", " ana@alarmes24.pt ", Role.ADMINISTRATIVE)

        assertIs<CreateUserResult.Success>(result)
        assertEquals(listOf(Triple("ana@alarmes24.pt", "Ana Mendes", Role.ADMINISTRATIVE)), repository.created)
    }

    @Test
    fun create_validatesInOrder_withoutCallingTheServer() = runTest {
        val create = CreateUserUseCase(repository)

        assertEquals(CreateUserResult.MissingName, create("  ", "nope", null))
        assertEquals(CreateUserResult.InvalidEmail, create("Ana", "ana@", null))
        assertEquals(CreateUserResult.MissingRole, create("Ana", "ana@alarmes24.pt", null))
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun update_trimsAndValidates() = runTest {
        val update = UpdateUserUseCase(repository)

        assertEquals(UpdateUserResult.MissingName, update("1", " ", "a@b.pt", Role.ADMINISTRATIVE, true))
        assertEquals(UpdateUserResult.InvalidEmail, update("1", "Ana", "a@b", Role.ADMINISTRATIVE, true))
        assertIs<UpdateUserResult.Success>(update("1", " Ana ", " a@b.pt ", Role.ADMINISTRATIVE, false))
        assertEquals("Ana", repository.updated.single().name)
        assertEquals("a@b.pt", repository.updated.single().email)
    }

    @Test
    fun temporaryPasswords_areNotPrinted() {
        val created = CreateUserResult.Success(com.ricardofrango.firebook.users.managedUser("1"), "secret-temporary")
        val reset = ResetPasswordResult.Success(com.ricardofrango.firebook.users.managedUser("1"), "secret-temporary")

        assertTrue("secret-temporary" !in created.toString())
        assertTrue("secret-temporary" !in reset.toString())
    }
}
