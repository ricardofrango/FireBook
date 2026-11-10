package com.ricardofrango.firebook.customers

// Format rules for customer and installation fields, shared by the server and the apps so both check the same way.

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

private val POSTAL_CODE = Regex("^\\d{4}-\\d{3}$")

/** Portuguese postal code: "0000-000". */
fun isValidPostalCode(value: String): Boolean = POSTAL_CODE.matches(value)
