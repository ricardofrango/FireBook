package com.ricardofrango.firebook.auth

import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.LoginResult
import kotlinx.coroutines.flow.MutableStateFlow

val testUser = AuthUser(id = "user-1", email = "ana@example.com", name = "Ana Silva", role = Role.MAINTENANCE_TECHNICIAN)

class InMemoryTokenStorage(var tokens: SessionTokens? = null) : TokenStorage {
    override fun read() = tokens
    override fun write(tokens: SessionTokens) { this.tokens = tokens }
    override fun clear() { tokens = null }
}

class FakeAuthRepository(
    var loginResult: LoginResult = LoginResult.Success(testUser),
    var currentUserResult: CurrentUserResult = CurrentUserResult.Success(testUser),
) : AuthRepository {
    override val isSignedIn = MutableStateFlow(false)
    val loginCalls = mutableListOf<Pair<String, String>>()
    var logoutCalls = 0

    override suspend fun login(email: String, password: String): LoginResult {
        loginCalls += email to password
        if (loginResult is LoginResult.Success) isSignedIn.value = true
        return loginResult
    }

    override suspend fun currentUser() = currentUserResult

    override suspend fun logout() {
        logoutCalls++
        isSignedIn.value = false
    }
}
