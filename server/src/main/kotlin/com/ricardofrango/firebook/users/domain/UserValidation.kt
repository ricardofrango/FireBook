package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.customers.isValidPortugueseTaxNumber

/** Names are trimmed and must have 1 to [MAX_NAME_LENGTH] characters. */
internal const val MAX_NAME_LENGTH = 100

internal fun normalizeName(name: String): String = name.trim()

/** Outcome of [checkNif]. */
internal sealed interface NifResult {
    data class Valid(val nif: String?) : NifResult
    data object Invalid : NifResult
}

/**
 * A user's NIF without spaces, or null when blank. It must pass the Portuguese check digit and is required for a
 * user holding the technician in charge profile; otherwise the result is [NifResult.Invalid].
 */
internal fun checkNif(nif: String?, roles: Set<Role>): NifResult {
    val clean = nif?.filterNot { it.isWhitespace() }?.takeIf { it.isNotEmpty() }
    if (clean == null) return if (Role.TECHNICIAN_IN_CHARGE in roles) NifResult.Invalid else NifResult.Valid(null)
    return if (isValidPortugueseTaxNumber(clean)) NifResult.Valid(clean) else NifResult.Invalid
}

internal fun isValidName(normalizedName: String): Boolean = normalizedName.length in 1..MAX_NAME_LENGTH
