package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerContact
import com.ricardofrango.firebook.customers.domain.CustomerPage
import com.ricardofrango.firebook.customers.domain.CustomerRepository
import com.ricardofrango.firebook.customers.domain.CustomerSummary
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.util.UUID

class PostgresCustomerRepository(private val database: Database) : CustomerRepository {

    override fun search(query: String?, status: CustomerStatus?, limit: Int, offset: Int): CustomerPage = transaction(database) {
        var condition: Op<Boolean> = Op.TRUE
        if (query != null) {
            // The value is a bound parameter; % and _ typed by the user are matched literally
            val pattern = "%" + query.lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            condition = condition and (
                (CustomersTable.name.lowerCase() like pattern) or
                    (CustomersTable.number.lowerCase() like pattern) or
                    (CustomersTable.taxNumber like pattern) or
                    (CustomersTable.billingCity.lowerCase() like pattern)
                )
        }
        if (status != null) condition = condition and (CustomersTable.status eq status.id)

        val total = CustomersTable.selectAll().where(condition).count()
        val rows = CustomersTable.selectAll()
            .where(condition)
            .orderBy(CustomersTable.name.lowerCase() to SortOrder.ASC, CustomersTable.number to SortOrder.ASC)
            .limit(limit)
            .offset(offset.toLong())
            .toList()
        val ids = rows.map { it[CustomersTable.id] }
        val counts = if (ids.isEmpty()) {
            emptyMap()
        } else {
            val count = InstallationsTable.id.count()
            InstallationsTable.select(InstallationsTable.customerId, count)
                .where { InstallationsTable.customerId inList ids }
                .groupBy(InstallationsTable.customerId)
                .associate { it[InstallationsTable.customerId] to it[count].toInt() }
        }
        CustomerPage(
            items = rows.map { row ->
                CustomerSummary(
                    id = row[CustomersTable.id],
                    number = row[CustomersTable.number],
                    name = row[CustomersTable.name],
                    taxNumber = row[CustomersTable.taxNumber],
                    city = row[CustomersTable.billingCity],
                    status = CustomerStatus.fromId(row[CustomersTable.status]),
                    installationCount = counts[row[CustomersTable.id]] ?: 0,
                )
            },
            total = total,
        )
    }

    override fun findById(id: UUID): Customer? = transaction(database) {
        CustomersTable.selectAll().where { CustomersTable.id eq id }.singleOrNull()?.toCustomer()
    }

    override fun findByNumber(number: String): Customer? = transaction(database) {
        CustomersTable.selectAll().where { CustomersTable.number.lowerCase() eq number.lowercase() }.singleOrNull()?.toCustomer()
    }

    override fun create(customer: Customer) {
        transaction(database) {
            CustomersTable.insert {
                it[id] = customer.id
                it[createdAt] = customer.audit.createdAt.toUtc()
                it[createdBy] = customer.audit.createdBy
                write(it, customer)
            }
            insertContacts(customer)
        }
    }

    override fun update(customer: Customer) {
        transaction(database) {
            CustomersTable.update({ CustomersTable.id eq customer.id }) { write(it, customer) }
            CustomerContactsTable.deleteWhere { CustomerContactsTable.customerId eq customer.id }
            insertContacts(customer)
        }
    }

    /** The fields that both create and update write. */
    private fun write(statement: UpdateBuilder<*>, customer: Customer) = with(CustomersTable) {
        statement[number] = customer.number
        statement[name] = customer.name
        statement[taxNumber] = customer.taxNumber
        statement[billingAddress] = customer.billingAddress.street
        statement[billingPostalCode] = customer.billingAddress.postalCode
        statement[billingCity] = customer.billingAddress.city
        statement[billingMunicipality] = customer.billingAddress.municipality
        statement[billingDistrict] = customer.billingAddress.district
        statement[contactName] = customer.mainContact.name
        statement[contactPhone] = customer.mainContact.phone
        statement[contactEmail] = customer.mainContact.email
        statement[status] = customer.status.id
        statement[adminNotes] = customer.adminNotes
        statement[reportEmailConsent] = customer.reportEmailConsent
        statement[dataProcessingConsent] = customer.dataProcessingConsent
        statement[updatedAt] = customer.audit.updatedAt.toUtc()
        statement[updatedBy] = customer.audit.updatedBy
    }

    private fun insertContacts(customer: Customer) {
        CustomerContactsTable.batchInsert(customer.additionalContacts.withIndex()) { (index, contact) ->
            this[CustomerContactsTable.id] = UUID.randomUUID()
            this[CustomerContactsTable.customerId] = customer.id
            this[CustomerContactsTable.position] = index
            this[CustomerContactsTable.name] = contact.name
            this[CustomerContactsTable.role] = contact.role
            this[CustomerContactsTable.phone] = contact.phone
            this[CustomerContactsTable.email] = contact.email
        }
    }

    // Runs inside the caller's transaction
    private fun ResultRow.toCustomer(): Customer {
        val customerId = this[CustomersTable.id]
        val contacts = CustomerContactsTable.selectAll()
            .where { CustomerContactsTable.customerId eq customerId }
            .orderBy(CustomerContactsTable.position)
            .map {
                CustomerContact(
                    name = it[CustomerContactsTable.name],
                    role = it[CustomerContactsTable.role],
                    phone = it[CustomerContactsTable.phone],
                    email = it[CustomerContactsTable.email],
                )
            }
        return Customer(
            id = customerId,
            number = this[CustomersTable.number],
            name = this[CustomersTable.name],
            taxNumber = this[CustomersTable.taxNumber],
            billingAddress = Address(
                street = this[CustomersTable.billingAddress],
                postalCode = this[CustomersTable.billingPostalCode],
                city = this[CustomersTable.billingCity],
                municipality = this[CustomersTable.billingMunicipality],
                district = this[CustomersTable.billingDistrict],
            ),
            mainContact = MainContact(this[CustomersTable.contactName], this[CustomersTable.contactPhone], this[CustomersTable.contactEmail]),
            additionalContacts = contacts,
            status = CustomerStatus.fromId(this[CustomersTable.status]),
            adminNotes = this[CustomersTable.adminNotes],
            reportEmailConsent = this[CustomersTable.reportEmailConsent],
            dataProcessingConsent = this[CustomersTable.dataProcessingConsent],
            audit = AuditInfo(
                createdAt = this[CustomersTable.createdAt].toInstant(),
                createdBy = this[CustomersTable.createdBy],
                updatedAt = this[CustomersTable.updatedAt].toInstant(),
                updatedBy = this[CustomersTable.updatedBy],
            ),
        )
    }
}
