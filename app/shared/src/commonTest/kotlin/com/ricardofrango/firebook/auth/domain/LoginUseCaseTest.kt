package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.testUser
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LoginUseCaseTest {

    private val repository = FakeAuthRepository()
    private val login = LoginUseCase(repository)

    @Test
    fun signsInWithTrimmedEmailAndExactPassword() = runTest {
        val result = login("  ana@example.com ", " secret with spaces ")

        assertEquals(LoginResult.Success(testUser), result)
        assertEquals(listOf("ana@example.com" to " secret with spaces "), repository.loginCalls)
    }

    @Test
    fun rejectsEmptyFieldsWithoutCallingServer() = runTest {
        assertEquals(LoginResult.MissingFields, login("", "password"))
        assertEquals(LoginResult.MissingFields, login("   ", "password"))
        assertEquals(LoginResult.MissingFields, login("ana@example.com", ""))
        assertTrue(repository.loginCalls.isEmpty())
    }

    @Test
    fun rejectsInvalidEmailWithoutCallingServer() = runTest {
        listOf("ana", "ana@", "@example.com", "ana@example", "ana silva@example.com").forEach { email ->
            assertEquals(LoginResult.InvalidEmail, login(email, "password"), email)
        }
        assertTrue(repository.loginCalls.isEmpty())
    }

    @Test
    fun returnsServerOutcome() = runTest {
        repository.loginResult = LoginResult.TooManyAttempts

        assertEquals(LoginResult.TooManyAttempts, login("ana@example.com", "password"))
    }
}
