package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.domain.isValidEmail
import com.ricardofrango.firebook.auth.domain.normalizeEmail

/** Why a customer or installation form was refused. Each value maps to an API error code. */
enum class InputError {
    INVALID_NUMBER,
    INVALID_NAME,
    INVALID_TAX_NUMBER,
    INVALID_POSTAL_CODE,
    INVALID_EMAIL,
    INVALID_CONTACT,
    INVALID_COORDINATES,
    INVALID_MONTH,
    INVALID_TECHNICIAN,
    TEXT_TOO_LONG,
}

/** Thrown inside validation; the use cases turn it into their `Invalid` result. */
internal class InvalidInput(val error: InputError) : Exception(error.name)

internal const val MAX_NUMBER_LENGTH = 30
internal const val MAX_NAME_LENGTH = 200
internal const val MAX_FIELD_LENGTH = 200
internal const val MAX_NOTES_LENGTH = 4000

/** Trimmed text, null when blank; refused when longer than [max]. */
internal fun String?.clean(max: Int = MAX_FIELD_LENGTH): String? {
    val trimmed = this?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (trimmed.length > max) throw InvalidInput(InputError.TEXT_TOO_LONG)
    return trimmed
}

/** Trimmed required text; refused with [error] when blank. */
internal fun String?.required(error: InputError, max: Int): String = clean(max) ?: throw InvalidInput(error)

/** Lowercase email, null when blank. */
internal fun String?.cleanEmail(): String? {
    val email = clean()?.let(::normalizeEmail) ?: return null
    if (!isValidEmail(email)) throw InvalidInput(InputError.INVALID_EMAIL)
    return email
}

/** Address with trimmed parts; the postal code must be Portuguese ("0000-000"). */
internal fun Address.cleaned(): Address {
    val postalCode = postalCode.clean()
    if (postalCode != null && !POSTAL_CODE.matches(postalCode)) throw InvalidInput(InputError.INVALID_POSTAL_CODE)
    return Address(street.clean(), postalCode, city.clean(), municipality.clean(), district.clean())
}

private val POSTAL_CODE = Regex("^\\d{4}-\\d{3}$")

/**
 * Portuguese tax number (NIF): nine digits whose last one is the check digit (weights 9 to 2, modulo 11).
 * Spaces are ignored. Foreign tax numbers are not accepted yet (to confirm with the client).
 */
fun isValidPortugueseTaxNumber(value: String): Boolean {
    val digits = value.filterNot { it.isWhitespace() }
    if (digits.length != 9 || !digits.all { it.isDigit() }) return false
    val sum = (0 until 8).sumOf { index -> (digits[index] - '0') * (9 - index) }
    val remainder = sum % 11
    val check = if (remainder < 2) 0 else 11 - remainder
    return digits[8] - '0' == check
}

/** Tax number without spaces, null when blank. */
internal fun String?.cleanTaxNumber(): String? {
    val taxNumber = clean()?.filterNot { it.isWhitespace() } ?: return null
    if (!isValidPortugueseTaxNumber(taxNumber)) throw InvalidInput(InputError.INVALID_TAX_NUMBER)
    return taxNumber
}
