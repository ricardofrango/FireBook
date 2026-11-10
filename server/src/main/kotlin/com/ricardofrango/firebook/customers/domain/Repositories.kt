package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import java.util.UUID

interface CustomerRepository {
    /**
     * Customers in name order whose name, number, tax number, or billing city contains [query] (ignoring case),
     * with [status] if given.
     */
    fun search(query: String?, status: CustomerStatus?, limit: Int, offset: Int): CustomerPage

    /** The customer with its additional contacts. */
    fun findById(id: UUID): Customer?

    /** Finds a customer by number, ignoring case. */
    fun findByNumber(number: String): Customer?

    /** Saves the customer and its additional contacts in one transaction. */
    fun create(customer: Customer)

    /** Saves every field, and replaces the additional contacts, in one transaction. */
    fun update(customer: Customer)
}

interface InstallationRepository {
    fun findById(id: UUID): Installation?

    /** The customer's installations in name order. */
    fun findByCustomer(customerId: UUID): List<Installation>

    /**
     * Active installations whose name, or whose customer's name or number, contains [query] (ignoring case), in
     * customer then installation name order, at most [limit].
     */
    fun searchActive(query: String, limit: Int): List<Installation>

    fun create(installation: Installation)

    fun update(installation: Installation)
}
