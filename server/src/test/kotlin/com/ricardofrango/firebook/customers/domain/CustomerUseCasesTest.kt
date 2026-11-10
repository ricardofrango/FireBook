package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.isValidPortugueseTaxNumber
import java.time.Duration
import java.util.UUID
import kotlin.test.*

class CustomerUseCasesTest {
    private val clock = MutableClock()
    private val customers = InMemoryCustomerRepository()
    private val installations = InMemoryInstallationRepository().also { customers.installations = it }
    private val create = CreateCustomerUseCase(customers, clock)
    private val update = UpdateCustomerUseCase(customers, clock)
    private val actor = UUID.randomUUID()

    private fun created(input: CustomerInput = customerInput()) = assertIs<SaveCustomerResult.Saved>(create(actor, input)).customer

    @Test
    fun create_trimsText_storesBlankAsEmpty_andRecordsWho() {
        val customer = created(
            customerInput(
                number = " 1042 ",
                name = "  Armazéns Silva ",
                taxNumber = "123 456 789",
                mainContact = MainContact("  ", null, " RUI@Silva.pt "),
                additionalContacts = listOf(CustomerContact(" Maria ", " ", "910", null)),
            ),
        )

        assertEquals("1042", customer.number)
        assertEquals("Armazéns Silva", customer.name)
        assertEquals("123456789", customer.taxNumber)
        assertEquals(MainContact(null, null, "rui@silva.pt"), customer.mainContact)
        assertEquals(listOf(CustomerContact("Maria", null, "910", null)), customer.additionalContacts)
        assertEquals(AuditInfo(clock.now, actor, clock.now, actor), customer.audit)
        assertEquals(customer, customers.findById(customer.id))
    }

    @Test
    fun create_validatesFields() {
        fun error(input: CustomerInput) = assertIs<SaveCustomerResult.Invalid>(create(actor, input)).error

        assertEquals(InputError.INVALID_NUMBER, error(customerInput(number = " ")))
        assertEquals(InputError.INVALID_NAME, error(customerInput(name = "")))
        assertEquals(InputError.INVALID_TAX_NUMBER, error(customerInput(taxNumber = "123456780")))
        assertEquals(InputError.INVALID_POSTAL_CODE, error(customerInput(billingAddress = Address(postalCode = "4000123"))))
        assertEquals(InputError.INVALID_EMAIL, error(customerInput(mainContact = MainContact(email = "rui@"))))
        assertEquals(InputError.INVALID_CONTACT, error(customerInput(additionalContacts = listOf(CustomerContact(" ")))))
        assertEquals(InputError.TEXT_TOO_LONG, error(customerInput(name = "a".repeat(201))))
        assertTrue(customers.customers.isEmpty())
    }

    @Test
    fun taxNumberIsOptional() {
        assertNull(created(customerInput(taxNumber = " ")).taxNumber)
    }

    @Test
    fun numbersAreUnique_ignoringCase() {
        created(customerInput(number = "AB-1"))

        assertEquals(SaveCustomerResult.NumberInUse, create(actor, customerInput(number = "ab-1")))
    }

    @Test
    fun update_replacesFields_keepsCreation_andRecordsWho() {
        val customer = created()
        val editor = UUID.randomUUID()
        clock.advance(Duration.ofHours(1))

        val updated = assertIs<SaveCustomerResult.Saved>(
            update(editor, customer.id, customerInput(name = "Silva & Filhos", status = CustomerStatus.BLOCKED)),
        ).customer

        assertEquals("Silva & Filhos", updated.name)
        assertEquals(CustomerStatus.BLOCKED, updated.status)
        assertEquals(customer.audit.createdAt, updated.audit.createdAt)
        assertEquals(actor, updated.audit.createdBy)
        assertEquals(clock.now, updated.audit.updatedAt)
        assertEquals(editor, updated.audit.updatedBy)
    }

    @Test
    fun update_keepingItsOwnNumber_isAllowed_butNotAnotherOne() {
        val first = created(customerInput(number = "1"))
        created(customerInput(number = "2"))

        assertIs<SaveCustomerResult.Saved>(update(actor, first.id, customerInput(number = "1")))
        assertEquals(SaveCustomerResult.NumberInUse, update(actor, first.id, customerInput(number = "2")))
        assertEquals(SaveCustomerResult.NotFound, update(actor, UUID.randomUUID(), customerInput()))
    }

    @Test
    fun search_trimsQuery_andCapsPageSize() {
        created(customerInput(number = "1", name = "Alfa"))
        created(customerInput(number = "2", name = "Beta"))
        val search = SearchCustomersUseCase(customers)

        assertEquals(listOf("Beta"), search("  bet ", null).items.map { it.name })
        assertEquals(2, search("   ", null).total)
        assertEquals(1, search(null, null, limit = 1).items.size)
        assertEquals(2, search(null, null, limit = 10_000).items.size)
    }

    @Test
    fun get_includesInstallations() {
        val customer = created()
        val installation = assertIs<SaveInstallationResult.Saved>(
            CreateInstallationUseCase(installations, customers, com.ricardofrango.firebook.auth.domain.InMemoryUserRepository(), clock)(actor, customer.id, installationInput()),
        ).installation

        assertEquals(CustomerDetails(customer, listOf(installation)), GetCustomerUseCase(customers, installations)(customer.id))
        assertNull(GetCustomerUseCase(customers, installations)(UUID.randomUUID()))
    }

    @Test
    fun portugueseTaxNumbers() {
        assertTrue(isValidPortugueseTaxNumber("123456789"))
        assertTrue(isValidPortugueseTaxNumber("500000000"))
        assertTrue(isValidPortugueseTaxNumber("123 456 789"))
        assertFalse(isValidPortugueseTaxNumber("123456780"))
        assertFalse(isValidPortugueseTaxNumber("12345678"))
        assertFalse(isValidPortugueseTaxNumber("12345678a"))
    }
}
