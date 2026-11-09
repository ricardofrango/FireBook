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
) = ManagedUser(id, email, name, role, active, mustChangePassword)

class FakeUsersRepository : UsersRepository {
    var listResult: UsersResult = UsersResult.Success(emptyList())
    var createResult: CreateUserResult? = null
    var updateResult: UpdateUserResult? = null
    var resetResult: ResetPasswordResult = ResetPasswordResult.Success(managedUser("1", mustChangePassword = true), "temporary-1")
    var listCalls = 0
    val created = mutableListOf<Triple<String, String, Role>>()
    val updated = mutableListOf<ManagedUser>()
    val resets = mutableListOf<String>()

    override suspend fun list(): UsersResult {
        listCalls++
        return listResult
    }

    override suspend fun create(email: String, name: String, role: Role): CreateUserResult {
        created += Triple(email, name, role)
        return createResult ?: CreateUserResult.Success(ManagedUser("new", email, name, role, true, true), "temporary-1")
    }

    override suspend fun update(id: String, email: String, name: String, role: Role, active: Boolean): UpdateUserResult {
        val user = ManagedUser(id, email, name, role, active, mustChangePassword = false)
        updated += user
        return updateResult ?: UpdateUserResult.Success(user)
    }

    override suspend fun resetPassword(id: String): ResetPasswordResult {
        resets += id
        return resetResult
    }
}
