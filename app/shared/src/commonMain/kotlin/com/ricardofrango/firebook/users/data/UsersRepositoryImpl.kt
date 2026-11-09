package com.ricardofrango.firebook.users.data

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import com.ricardofrango.firebook.users.domain.CreateUserResult
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.ResetPasswordResult
import com.ricardofrango.firebook.users.domain.UpdateUserResult
import com.ricardofrango.firebook.users.domain.UsersRepository
import com.ricardofrango.firebook.users.domain.UsersResult
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

/** [UsersRepository] backed by the server's `/users` endpoints. */
class UsersRepositoryImpl(private val client: HttpClient) : UsersRepository {

    override suspend fun list(): UsersResult {
        val response = sendOrNull { client.get("users") } ?: return UsersResult.NoConnection
        if (response.status != HttpStatusCode.OK) return UsersResult.UnexpectedError
        return response.bodyOrNull<List<ManagedUserResponse>>()?.let { users -> UsersResult.Success(users.map { it.toDomain() }) }
            ?: UsersResult.UnexpectedError
    }

    override suspend fun create(email: String, name: String, role: Role): CreateUserResult {
        val response = sendOrNull {
            client.post("users") {
                contentType(ContentType.Application.Json)
                setBody(CreateUserRequest(email, name, role))
            }
        } ?: return CreateUserResult.NoConnection
        return when (response.status) {
            HttpStatusCode.Created -> response.bodyOrNull<TemporaryPasswordResponse>()
                ?.let { CreateUserResult.Success(it.user.toDomain(), it.temporaryPassword) }
                ?: CreateUserResult.UnexpectedError
            else -> when (response.errorCode()) {
                ErrorCodes.INVALID_NAME -> CreateUserResult.MissingName
                ErrorCodes.INVALID_EMAIL -> CreateUserResult.InvalidEmail
                ErrorCodes.EMAIL_IN_USE -> CreateUserResult.EmailInUse
                else -> CreateUserResult.UnexpectedError
            }
        }
    }

    override suspend fun update(id: String, email: String, name: String, role: Role, active: Boolean): UpdateUserResult {
        val response = sendOrNull {
            client.put("users/$id") {
                contentType(ContentType.Application.Json)
                setBody(UpdateUserRequest(email, name, role, active))
            }
        } ?: return UpdateUserResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<ManagedUserResponse>()?.let { UpdateUserResult.Success(it.toDomain()) }
                ?: UpdateUserResult.UnexpectedError
            else -> when (response.errorCode()) {
                ErrorCodes.INVALID_NAME -> UpdateUserResult.MissingName
                ErrorCodes.INVALID_EMAIL -> UpdateUserResult.InvalidEmail
                ErrorCodes.EMAIL_IN_USE -> UpdateUserResult.EmailInUse
                ErrorCodes.OWN_ACCOUNT -> UpdateUserResult.OwnAccount
                ErrorCodes.LAST_ADMINISTRATOR -> UpdateUserResult.LastAdministrator
                ErrorCodes.NOT_FOUND -> UpdateUserResult.NotFound
                else -> UpdateUserResult.UnexpectedError
            }
        }
    }

    override suspend fun resetPassword(id: String): ResetPasswordResult {
        val response = sendOrNull { client.post("users/$id/reset-password") } ?: return ResetPasswordResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<TemporaryPasswordResponse>()
                ?.let { ResetPasswordResult.Success(it.user.toDomain(), it.temporaryPassword) }
                ?: ResetPasswordResult.UnexpectedError
            else -> when (response.errorCode()) {
                ErrorCodes.OWN_ACCOUNT -> ResetPasswordResult.OwnAccount
                ErrorCodes.NOT_FOUND -> ResetPasswordResult.NotFound
                else -> ResetPasswordResult.UnexpectedError
            }
        }
    }

    private suspend fun HttpResponse.errorCode(): String? = bodyOrNull<ErrorResponse>()?.code
}

private fun ManagedUserResponse.toDomain() = ManagedUser(
    id = id,
    email = email,
    name = name,
    role = role,
    active = active,
    mustChangePassword = mustChangePassword,
)
