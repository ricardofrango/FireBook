package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.domain.isValidEmail
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.isValidPortugueseTaxNumber
import com.ricardofrango.firebook.customers.isValidPostalCode

/** Customers whose name, number, NIF, or city contains [query], with [status] if given. */
class SearchCustomersUseCase(private val repository: CustomersRepository) {
    suspend operator fun invoke(query: String, status: CustomerStatus?): LoadResult<CustomerPage> = repository.search(query.trim(), status)
}

class GetCustomerUseCase(private val repository: CustomersRepository) {
    suspend operator fun invoke(id: String): LoadResult<Customer> = repository.customer(id)
}

class GetInstallationUseCase(private val repository: CustomersRepository) {
    suspend operator fun invoke(id: String): LoadResult<Installation> = repository.installation(id)
}

class GetTechniciansUseCase(private val repository: CustomersRepository) {
    suspend operator fun invoke(): LoadResult<List<Technician>> = repository.technicians()
}

/** Checks the customer form like the server does, then creates ([id] null) or saves the customer. */
class SaveCustomerUseCase(private val repository: CustomersRepository) {
    suspend operator fun invoke(id: String?, draft: CustomerDraft): SaveResult<Customer> {
        val error = when {
            draft.number.isBlank() -> SaveError.MISSING_NUMBER
            draft.name.isBlank() -> SaveError.MISSING_NAME
            draft.taxNumber.isNotBlank() && !isValidPortugueseTaxNumber(draft.taxNumber) -> SaveError.INVALID_TAX_NUMBER
            draft.billingAddress.postalCode.orEmpty().isNotBlank() && !isValidPostalCode(draft.billingAddress.postalCode.orEmpty().trim()) ->
                SaveError.INVALID_POSTAL_CODE
            !draft.mainContact.email.isBlankOrEmail() || draft.additionalContacts.any { !it.email.isBlankOrEmail() } -> SaveError.INVALID_EMAIL
            draft.additionalContacts.any { it.name.isNullOrBlank() } -> SaveError.MISSING_CONTACT_NAME
            else -> null
        }
        return if (error != null) SaveResult.Failed(error) else repository.saveCustomer(id, draft)
    }
}

/**
 * Checks the installation form like the server does, then adds ([id] null) or saves the installation. [today] is the
 * day in Portugal, for the last maintenance (not in the future).
 */
class SaveInstallationUseCase(private val repository: CustomersRepository, private val today: () -> CalendarDate = { CalendarDate.today() }) {
    suspend operator fun invoke(customerId: String, id: String?, draft: InstallationDraft): SaveResult<Installation> {
        if (draft.name.isBlank()) return SaveResult.Failed(SaveError.MISSING_NAME)
        val postalCode = draft.address.postalCode.orEmpty().trim()
        if (postalCode.isNotEmpty() && !isValidPostalCode(postalCode)) return SaveResult.Failed(SaveError.INVALID_POSTAL_CODE)
        val coordinates = if (draft.coordinates.isBlank()) null else parseCoordinates(draft.coordinates) ?: return SaveResult.Failed(SaveError.INVALID_COORDINATES)
        val lastMaintenance = if (draft.lastMaintenanceOn.isBlank()) {
            null
        } else {
            CalendarDate.parse(draft.lastMaintenanceOn)?.takeIf { it <= today() } ?: return SaveResult.Failed(SaveError.INVALID_DATE)
        }
        return repository.saveInstallation(customerId, id, draft, coordinates, lastMaintenance)
    }
}

private fun String?.isBlankOrEmail() = this.isNullOrBlank() || isValidEmail(trim().lowercase())

private val COORDINATES = Regex("^\\s*(-?\\d{1,3}(?:\\.\\d+)?)\\s*[,;\\s]\\s*(-?\\d{1,3}(?:\\.\\d+)?)\\s*$")

/**
 * "41.2352, -8.6204" (latitude, longitude in decimal degrees, with a point as decimal separator) as numbers,
 * or null when it is not in that form or out of range.
 */
fun parseCoordinates(text: String): Pair<Double, Double>? {
    val match = COORDINATES.matchEntire(text) ?: return null
    val latitude = match.groupValues[1].toDouble()
    val longitude = match.groupValues[2].toDouble()
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return latitude to longitude
}

/** Coordinates as shown and typed: "41.2352, -8.6204". */
fun formatCoordinates(latitude: Double, longitude: Double): String = "$latitude, $longitude"
