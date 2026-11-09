package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role

/** User management on the server (`/users`, administrators only). Inputs are already validated by the use cases. */
interface UsersRepository {
    suspend fun list(): UsersResult

    suspend fun create(email: String, name: String, role: Role): CreateUserResult

    suspend fun update(id: String, email: String, name: String, role: Role, active: Boolean): UpdateUserResult

    suspend fun resetPassword(id: String): ResetPasswordResult
}
