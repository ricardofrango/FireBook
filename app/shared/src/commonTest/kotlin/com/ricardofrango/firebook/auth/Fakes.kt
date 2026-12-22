package com.ricardofrango.firebook.auth

import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

val testUser = AuthUser(id = "user-1", email = "ana@example.com", name = "Ana Silva", roles = setOf(Role.MAINTENANCE_TECHNICIAN))

class InMemoryTokenStorage(var tokens: SessionTokens? = null) : TokenStorage {
    override fun read() = tokens
    override fun write(tokens: SessionTokens) { this.tokens = tokens }
    override fun clear() { tokens = null }
}

class FakeAuthRepository(
    var loginResult: LoginResult = LoginResult.Success(testUser),
    var currentUserResult: CurrentUserResult = CurrentUserResult.Success(testUser),
    var changePasswordResult: ChangePasswordResult = ChangePasswordResult.Changed,
    var logoutResult: LogoutResult = LogoutResult.LoggedOut,
) : AuthRepository {
    override val isSignedIn = MutableStateFlow(false)
    override val signedInUser = MutableStateFlow<AuthUser?>(null)
    val loginCalls = mutableListOf<Pair<String, String>>()
    val changePasswordCalls = mutableListOf<Pair<String, String>>()
    var logoutCalls = 0
    var saveSignatureResult: SaveSignatureResult = SaveSignatureResult.Saved
    val savedSignatures = mutableListOf<String>()

    override suspend fun login(email: String, password: String): LoginResult {
        loginCalls += email to password
        (loginResult as? LoginResult.Success)?.let {
            isSignedIn.value = true
            signedInUser.value = it.user
        }
        return loginResult
    }

    /** While set, [currentUser] waits for it: the server has not answered yet. */
    var currentUserGate: CompletableDeferred<Unit>? = null

    override suspend fun currentUser(): CurrentUserResult {
        currentUserGate?.await()
        return currentUserResult
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResult {
        changePasswordCalls += currentPassword to newPassword
        if (changePasswordResult == ChangePasswordResult.Changed) {
            signedInUser.value = signedInUser.value?.copy(mustChangePassword = false)
        }
        return changePasswordResult
    }

    override suspend fun saveSignature(signature: String): SaveSignatureResult {
        savedSignatures += signature
        if (saveSignatureResult == SaveSignatureResult.Saved) {
            signedInUser.value = signedInUser.value?.copy(hasSignature = true, signature = signature)
        }
        return saveSignatureResult
    }

    override suspend fun logout(): LogoutResult {
        logoutCalls++
        // As the real one: the session ends on the device only when the server ended it
        if (logoutResult == LogoutResult.LoggedOut) {
            isSignedIn.value = false
            signedInUser.value = null
        }
        return logoutResult
    }

    /** Signs [user] in directly, as after a login or a restart that loaded the user. */
    fun signIn(user: AuthUser = testUser) {
        isSignedIn.value = true
        signedInUser.value = user
    }
}
