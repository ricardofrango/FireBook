package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import java.util.UUID

// In-memory test doubles for customers and installations. The Postgres repositories have their own tests.

class InMemoryCustomerRepository : CustomerRepository {
    val customers = mutableMapOf<UUID, Customer>()
    var installations: InMemoryInstallationRepository? = null

    override fun search(query: String?, status: CustomerStatus?, limit: Int, offset: Int): CustomerPage {
        val matching = customers.values
            .filter { status == null || it.status == status }
            .filter { c -> query == null || listOfNotNull(c.name, c.number, c.taxNumber, c.billingAddress.city).any { it.contains(query, ignoreCase = true) } }
            .sortedBy { it.name.lowercase() }
        return CustomerPage(
            items = matching.drop(offset).take(limit).map { c ->
                CustomerSummary(c.id, c.number, c.name, c.taxNumber, c.billingAddress.city, c.status, installations?.findByCustomer(c.id)?.size ?: 0)
            },
            total = matching.size.toLong(),
        )
    }

    override fun findById(id: UUID) = customers[id]
    override fun findByNumber(number: String) = customers.values.firstOrNull { it.number.equals(number, ignoreCase = true) }
    override fun create(customer: Customer) {
        customers[customer.id] = customer
    }
    override fun update(customer: Customer) {
        check(customer.id in customers)
        customers[customer.id] = customer
    }
}

class InMemoryInstallationRepository : InstallationRepository {
    val installations = mutableMapOf<UUID, Installation>()
    var customers: InMemoryCustomerRepository? = null

    override fun findById(id: UUID) = installations[id]
    override fun findByCustomer(customerId: UUID) = installations.values.filter { it.customerId == customerId }.sortedBy { it.name.lowercase() }
    override fun searchActive(query: String, limit: Int) = installations.values
        .filter { it.status == InstallationStatus.ACTIVE }
        .filter { i ->
            val customer = customers?.findById(i.customerId)
            listOfNotNull(i.name, customer?.name, customer?.number).any { it.contains(query, ignoreCase = true) }
        }
        .sortedWith(compareBy({ customers?.findById(it.customerId)?.name?.lowercase() }, { it.name.lowercase() }))
        .take(limit)
    override fun create(installation: Installation) {
        installations[installation.id] = installation
    }
    override fun update(installation: Installation) {
        check(installation.id in installations)
        installations[installation.id] = installation
    }
}

/** A valid Portuguese tax number (its check digit is right). */
const val VALID_NIF = "123456789"

fun customerInput(
    number: String = "1042",
    name: String = "Armazéns Silva, Lda.",
    taxNumber: String? = VALID_NIF,
    billingAddress: Address = Address("Rua das Flores, 10", "4000-123", "Porto", "Porto", "Porto"),
    mainContact: MainContact = MainContact("Rui Silva", "912 345 678", "rui@silva.pt"),
    additionalContacts: List<CustomerContact> = emptyList(),
    status: CustomerStatus = CustomerStatus.ACTIVE,
) = CustomerInput(number, name, taxNumber, billingAddress, mainContact, additionalContacts, status, null, true, true)

fun installationInput(
    name: String = "Armazém de Gaia",
    latitude: Double? = null,
    longitude: Double? = null,
    plannedMonth: Int? = 3,
    usualTechnicianId: UUID? = null,
) = InstallationInput(
    name = name,
    address = Address("Rua do Cais, 5", "4400-001", "Vila Nova de Gaia", null, "Porto"),
    building = "A", block = null, floor = "0", zone = "Cais",
    latitude = latitude, longitude = longitude,
    accessInstructions = "Pedir chave na portaria", siteContactName = "Ana", siteContactPhone = "220 000 000",
    periodicity = MaintenancePeriodicity.ANNUAL, plannedMonth = plannedMonth, usualTechnicianId = usualTechnicianId,
    status = InstallationStatus.ACTIVE, technicalNotes = null,
)
