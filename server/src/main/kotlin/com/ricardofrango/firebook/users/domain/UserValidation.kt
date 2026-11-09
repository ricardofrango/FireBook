package com.ricardofrango.firebook.users.domain

/** Names are trimmed and must have 1 to [MAX_NAME_LENGTH] characters. */
internal const val MAX_NAME_LENGTH = 100

internal fun normalizeName(name: String): String = name.trim()

internal fun isValidName(normalizedName: String): Boolean = normalizedName.length in 1..MAX_NAME_LENGTH
