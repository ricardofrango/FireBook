package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.customers.FakeCustomersRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomerUseCasesTest {
    private val repository = FakeCustomersRepository()
    private val saveCustomer = SaveCustomerUseCase(repository)
    private val saveInstallation = SaveInstallationUseCase(repository) { com.ricardofrango.firebook.common.CalendarDate(2026, 11, 10) }
    private val valid = CustomerDraft(number = "1042", name = "Silva", taxNumber = "123456789", billingAddress = Address(postalCode = "4000-001"))

    @Test
    fun saveCustomer_sendsValidDrafts() = runTest {
        assertIs<SaveResult.Saved<Customer>>(saveCustomer(null, valid))
        assertIs<SaveResult.Saved<Customer>>(saveCustomer("c1", valid.copy(taxNumber = "", billingAddress = Address())))
        assertEquals(listOf(null, "c1"), repository.savedCustomers.map { it.first })
    }

    @Test
    fun saveCustomer_checksTheFormFirst() = runTest {
        suspend fun failed(draft: CustomerDraft) = (saveCustomer(null, draft) as SaveResult.Failed).error

        assertEquals(SaveError.MISSING_NUMBER, failed(valid.copy(number = " ")))
        assertEquals(SaveError.MISSING_NAME, failed(valid.copy(name = "")))
        assertEquals(SaveError.INVALID_TAX_NUMBER, failed(valid.copy(taxNumber = "123456780")))
        assertEquals(SaveError.INVALID_POSTAL_CODE, failed(valid.copy(billingAddress = Address(postalCode = "4000"))))
        assertEquals(SaveError.INVALID_EMAIL, failed(valid.copy(mainContact = Contact(email = "rui@"))))
        assertEquals(SaveError.INVALID_EMAIL, failed(valid.copy(additionalContacts = listOf(Contact("Maria", email = "x")))))
        assertEquals(SaveError.MISSING_CONTACT_NAME, failed(valid.copy(additionalContacts = listOf(Contact(phone = "910")))))
        assertTrue(repository.savedCustomers.isEmpty())
    }

    @Test
    fun saveInstallation_parsesCoordinates() = runTest {
        assertIs<SaveResult.Saved<Installation>>(saveInstallation("c1", null, InstallationDraft(name = "A", coordinates = "41.2352, -8.6204")))
        assertEquals(41.2352 to -8.6204, repository.savedInstallations.single().third)

        assertIs<SaveResult.Saved<Installation>>(saveInstallation("c1", "i1", InstallationDraft(name = "A", coordinates = " ")))
        assertNull(repository.savedInstallations.last().third)
    }

    @Test
    fun saveInstallation_checksTheFormFirst() = runTest {
        suspend fun failed(draft: InstallationDraft) = (saveInstallation("c1", null, draft) as SaveResult.Failed).error

        assertEquals(SaveError.MISSING_NAME, failed(InstallationDraft(name = " ")))
        assertEquals(SaveError.INVALID_COORDINATES, failed(InstallationDraft(name = "A", coordinates = "41,2352 / 8,6204")))
        assertEquals(SaveError.INVALID_POSTAL_CODE, failed(InstallationDraft(name = "A", address = Address(postalCode = "abc"))))
        assertEquals(SaveError.INVALID_DATE, failed(InstallationDraft(name = "A", lastMaintenanceOn = "11/11/2026")))
        assertTrue(repository.savedInstallations.isEmpty())
    }

    @Test
    fun saveInstallation_sendsTheLastMaintenance() = runTest {
        saveInstallation("c1", null, InstallationDraft(name = "A", lastMaintenanceOn = "10/11/2026"))
        saveInstallation("c1", null, InstallationDraft(name = "A"))

        assertEquals(listOf(com.ricardofrango.firebook.common.CalendarDate(2026, 11, 10), null), repository.savedLastMaintenance)
    }

    @Test
    fun coordinates() {
        assertEquals(41.2352 to -8.6204, parseCoordinates("41.2352, -8.6204"))
        assertEquals(41.0 to -8.0, parseCoordinates("41 -8"))
        assertEquals(41.5 to 8.5, parseCoordinates(" 41.5;8.5 "))
        assertNull(parseCoordinates("41,2352 -8,6204"))
        assertNull(parseCoordinates("91, 0"))
        assertNull(parseCoordinates("0, 181"))
        assertNull(parseCoordinates("41.1"))
        assertEquals("41.2352, -8.6204", formatCoordinates(41.2352, -8.6204))
    }
}
