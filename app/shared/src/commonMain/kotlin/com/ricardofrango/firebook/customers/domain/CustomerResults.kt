package com.ricardofrango.firebook.customers.domain

/** Why saving a customer or an installation failed. Field errors are shown next to their field. */
enum class SaveError {
    MISSING_NUMBER,
    NUMBER_IN_USE,
    MISSING_NAME,
    INVALID_TAX_NUMBER,
    INVALID_POSTAL_CODE,
    INVALID_EMAIL,
    MISSING_CONTACT_NAME,
    INVALID_COORDINATES,
    INVALID_TECHNICIAN,

    /** The last maintenance is not a date, or in the future. */
    INVALID_DATE,
    TEXT_TOO_LONG,
    NOT_FOUND,
    NO_CONNECTION,
    UNEXPECTED,
}

sealed interface SaveResult<out T> {
    data class Saved<T>(val value: T) : SaveResult<T>
    data class Failed(val error: SaveError) : SaveResult<Nothing>
}

/** A page of customers and how many match in total. */
data class CustomerPage(val items: List<CustomerSummary>, val total: Long)
