package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import java.time.Clock
import java.util.UUID

/** What the office types for a customer, before validation. */
data class CustomerInput(
    val number: String,
    val name: String,
    val taxNumber: String?,
    val billingAddress: Address,
    val mainContact: MainContact,
    val additionalContacts: List<CustomerContact>,
    val status: CustomerStatus,
    val adminNotes: String?,
    val reportEmailConsent: Boolean,
    val dataProcessingConsent: Boolean,
)

/** A customer and its installations, for the details screen. */
data class CustomerDetails(val customer: Customer, val installations: List<Installation>)

/** Customers in name order, filtered by text and status; [limit] is capped at [MAX_PAGE_SIZE]. */
class SearchCustomersUseCase(private val customers: CustomerRepository) {
    operator fun invoke(query: String?, status: CustomerStatus?, limit: Int = DEFAULT_PAGE_SIZE, offset: Int = 0): CustomerPage =
        customers.search(query?.trim()?.takeIf { it.isNotEmpty() }, status, limit.coerceIn(1, MAX_PAGE_SIZE), offset.coerceAtLeast(0))

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 200
    }
}

class GetCustomerUseCase(private val customers: CustomerRepository, private val installations: InstallationRepository) {
    operator fun invoke(id: UUID): CustomerDetails? {
        val customer = customers.findById(id) ?: return null
        return CustomerDetails(customer, installations.findByCustomer(id))
    }
}

/** Result of creating or editing a customer. */
sealed interface SaveCustomerResult {
    data class Saved(val customer: Customer) : SaveCustomerResult
    data class Invalid(val error: InputError) : SaveCustomerResult
    data object NumberInUse : SaveCustomerResult
    data object NotFound : SaveCustomerResult
}

/** Creates a customer. Text is trimmed, blank optional fields are stored as empty, and the number must be unique. */
class CreateCustomerUseCase(private val customers: CustomerRepository, private val clock: Clock) {
    operator fun invoke(actorId: UUID, input: CustomerInput): SaveCustomerResult {
        val fields = try {
            input.validated()
        } catch (e: InvalidInput) {
            return SaveCustomerResult.Invalid(e.error)
        }
        if (customers.findByNumber(fields.number) != null) return SaveCustomerResult.NumberInUse
        val now = clock.instant()
        val customer = fields.toCustomer(UUID.randomUUID(), AuditInfo(now, actorId, now, actorId))
        customers.create(customer)
        return SaveCustomerResult.Saved(customer)
    }
}

/** Replaces every field of a customer, keeping who created it. */
class UpdateCustomerUseCase(private val customers: CustomerRepository, private val clock: Clock) {
    operator fun invoke(actorId: UUID, id: UUID, input: CustomerInput): SaveCustomerResult {
        val current = customers.findById(id) ?: return SaveCustomerResult.NotFound
        val fields = try {
            input.validated()
        } catch (e: InvalidInput) {
            return SaveCustomerResult.Invalid(e.error)
        }
        if (customers.findByNumber(fields.number)?.takeIf { it.id != id } != null) return SaveCustomerResult.NumberInUse
        val customer = fields.toCustomer(id, current.audit.copy(updatedAt = clock.instant(), updatedBy = actorId))
        customers.update(customer)
        return SaveCustomerResult.Saved(customer)
    }
}

private fun CustomerInput.validated() = copy(
    number = number.required(InputError.INVALID_NUMBER, MAX_NUMBER_LENGTH),
    name = name.required(InputError.INVALID_NAME, MAX_NAME_LENGTH),
    taxNumber = taxNumber.cleanTaxNumber(),
    billingAddress = billingAddress.cleaned(),
    mainContact = MainContact(mainContact.name.clean(), mainContact.phone.clean(), mainContact.email.cleanEmail()),
    additionalContacts = additionalContacts.map { contact ->
        CustomerContact(
            name = contact.name.required(InputError.INVALID_CONTACT, MAX_FIELD_LENGTH),
            role = contact.role.clean(),
            phone = contact.phone.clean(),
            email = contact.email.cleanEmail(),
        )
    },
    adminNotes = adminNotes.clean(MAX_NOTES_LENGTH),
)

private fun CustomerInput.toCustomer(id: UUID, audit: AuditInfo) = Customer(
    id = id,
    number = number,
    name = name,
    taxNumber = taxNumber,
    billingAddress = billingAddress,
    mainContact = mainContact,
    additionalContacts = additionalContacts,
    status = status,
    adminNotes = adminNotes,
    reportEmailConsent = reportEmailConsent,
    dataProcessingConsent = dataProcessingConsent,
    audit = audit,
)
