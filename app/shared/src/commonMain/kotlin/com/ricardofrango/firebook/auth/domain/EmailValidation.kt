package com.ricardofrango.firebook.auth.domain

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/** Whether [email] (already trimmed) looks like an address: something, `@`, a domain with a dot. Same check as the server. */
fun isValidEmail(email: String): Boolean = EMAIL.matches(email)
