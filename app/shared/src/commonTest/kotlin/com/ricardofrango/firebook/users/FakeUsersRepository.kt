package com.ricardofrango.firebook.users

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.users.domain.CreateUserResult
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.ResetPasswordResult
import com.ricardofrango.firebook.users.domain.UpdateUserResult
import com.ricardofrango.firebook.users.domain.UsersRepository
import com.ricardofrango.firebook.users.domain.UsersResult

fun managedUser(
    id: String,
    name: String = "User $id",
    email: String = "user$id@alarmes24.pt",
    role: Role = Role.MAINTENANCE_TECHNICIAN,
    active: Boolean = true,
    mustChangePassword: Boolean = false,
    roles: Set<Role> = setOf(role),
    nif: String? = null,
) = ManagedUser(id, email, name, roles, active, mustChangePassword, nif)

data class CreatedUser(val email: String, val name: String, val roles: Set<Role>, val nif: String)

class FakeUsersRepository : UsersRepository {
    var listResult: UsersResult = UsersResult.Success(emptyList())
    var createResult: CreateUserResult? = null
    var updateResult: UpdateUserResult? = null
    var resetResult: ResetPasswordResult = ResetPasswordResult.Success(managedUser("1", mustChangePassword = true), "temporary-1")
    var listCalls = 0
    val created = mutableListOf<CreatedUser>()
    val updated = mutableListOf<ManagedUser>()

    /** The NIF sent with each update: empty clears the saved one. */
    val updatedNifs = mutableListOf<String>()
    val resets = mutableListOf<String>()

    override suspend fun list(): UsersResult {
        listCalls++
        return listResult
    }

    override suspend fun create(email: String, name: String, roles: Set<Role>, nif: String): CreateUserResult {
        created += CreatedUser(email, name, roles, nif)
        return createResult ?: CreateUserResult.Success(ManagedUser("new", email, name, roles, true, true, nif.ifBlank { null }), "temporary-1")
    }

    override suspend fun update(id: String, email: String, name: String, roles: Set<Role>, active: Boolean, nif: String): UpdateUserResult {
        val user = ManagedUser(id, email, name, roles, active, mustChangePassword = false, nif = nif.ifBlank { null })
        updated += user
        updatedNifs += nif
        return updateResult ?: UpdateUserResult.Success(user)
    }

    override suspend fun resetPassword(id: String): ResetPasswordResult {
        resets += id
        return resetResult
    }
}
