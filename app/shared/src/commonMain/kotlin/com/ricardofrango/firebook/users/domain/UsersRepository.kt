package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role

/** User management on the server (`/users`, administrators only). Inputs are already validated by the use cases. */
interface UsersRepository {
    suspend fun list(): UsersResult

    /** [nif] is empty when none was given. */
    suspend fun create(email: String, name: String, roles: Set<Role>, nif: String): CreateUserResult

    /** An empty [nif] clears the saved one. */
    suspend fun update(id: String, email: String, name: String, roles: Set<Role>, active: Boolean, nif: String): UpdateUserResult

    suspend fun resetPassword(id: String): ResetPasswordResult
}
