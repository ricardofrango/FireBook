package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository

/** Every user, active or not, ordered by name. For administrators (REQUIREMENTS section 3.1). */
class ListUsersUseCase(private val users: UserRepository) {
    operator fun invoke(): List<User> = users.findAll()
}
