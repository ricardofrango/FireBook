package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role

/** The signed-in user, as returned by the server. */
data class AuthUser(
    val id: String,
    val email: String,
    val name: String,
    val role: Role,
)
