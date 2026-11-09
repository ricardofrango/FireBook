package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.FakeAuthRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChangePasswordUseCaseTest {
    private val repository = FakeAuthRepository()
    private val changePassword = ChangePasswordUseCase(repository)

    @Test
    fun validNewPassword_isSentToTheServer() = runTest {
        assertEquals(ChangePasswordResult.Changed, changePassword("temporary-1", "my-new-password", "my-new-password"))
        assertEquals(listOf("temporary-1" to "my-new-password"), repository.changePasswordCalls)
    }

    @Test
    fun formErrors_areFoundBeforeCallingTheServer() = runTest {
        assertEquals(ChangePasswordResult.TooShort, changePassword("temporary-1", "a".repeat(11), "a".repeat(11)))
        assertEquals(ChangePasswordResult.Mismatch, changePassword("temporary-1", "my-new-password", "my-new-passwordX"))
        assertEquals(ChangePasswordResult.SameAsCurrent, changePassword("same-password-1", "same-password-1", "same-password-1"))
        assertTrue(repository.changePasswordCalls.isEmpty())
    }

    @Test
    fun twelveCharacters_isEnough() = runTest {
        assertEquals(ChangePasswordResult.Changed, changePassword("temporary-1", "a".repeat(12), "a".repeat(12)))
    }
}
