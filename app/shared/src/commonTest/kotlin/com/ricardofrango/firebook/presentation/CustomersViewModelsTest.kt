package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.FakeCustomersRepository
import com.ricardofrango.firebook.extinguishers.FakeExtinguishersRepository
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.customers.domain.CustomerPage
import com.ricardofrango.firebook.customers.domain.GetCustomerUseCase
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.GetTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.SaveCustomerUseCase
import com.ricardofrango.firebook.customers.domain.SaveError
import com.ricardofrango.firebook.customers.domain.SaveInstallationUseCase
import com.ricardofrango.firebook.customers.domain.SaveResult
import com.ricardofrango.firebook.customers.domain.SearchCustomersUseCase
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.customers.summary
import com.ricardofrango.firebook.customers.testCustomer
import com.ricardofrango.firebook.customers.testInstallation
import com.ricardofrango.firebook.visits.FakeVisitsRepository
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.visits.domain.ListInstallationReportsUseCase
import com.ricardofrango.firebook.presentation.customer.CustomerDetailsUiState
import com.ricardofrango.firebook.presentation.customer.CustomerDetailsViewModel
import com.ricardofrango.firebook.presentation.customerform.CustomerFormUiState
import com.ricardofrango.firebook.presentation.customerform.CustomerFormViewModel
import com.ricardofrango.firebook.presentation.customers.CustomersUiState
import com.ricardofrango.firebook.presentation.customers.CustomersViewModel
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsUiState
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsViewModel
import com.ricardofrango.firebook.presentation.installationform.InstallationFormUiState
import com.ricardofrango.firebook.presentation.installationform.InstallationFormViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CustomersViewModelsTest : ViewModelTest() {
    private val repository = FakeCustomersRepository()

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    // List

    @Test
    fun list_loads_andSearchesAfterTypingStops() = runTest(dispatcher) {
        repository.searchResult = LoadResult.Loaded(CustomerPage(listOf(summary("c1", "Silva")), 1))
        val viewModel = CustomersViewModel(SearchCustomersUseCase(repository))
        testScheduler.advanceUntilIdle()
        assertEquals(CustomersUiState.Content(listOf(summary("c1", "Silva")), filtered = false), viewModel.uiState.value)

        viewModel.onQueryChanged("s")
        viewModel.onQueryChanged("si")
        viewModel.onQueryChanged("sil ")
        testScheduler.advanceUntilIdle()

        // Only the last text is searched, trimmed
        assertEquals(listOf<Pair<String, CustomerStatus?>>("" to null, "sil" to null), repository.searches)
        assertTrue(assertIs<CustomersUiState.Content>(viewModel.uiState.value).filtered)

        viewModel.onStatusChanged(CustomerStatus.BLOCKED)
        testScheduler.advanceUntilIdle()
        assertEquals("sil" to CustomerStatus.BLOCKED, repository.searches.last())

        viewModel.clearFilter()
        testScheduler.advanceUntilIdle()
        assertEquals<Pair<String, CustomerStatus?>>("" to null, repository.searches.last())
        assertFalse(assertIs<CustomersUiState.Content>(viewModel.uiState.value).filtered)
    }

    @Test
    fun list_error() = runTest(dispatcher) {
        repository.searchResult = LoadResult.NoConnection
        val viewModel = CustomersViewModel(SearchCustomersUseCase(repository))
        testScheduler.advanceUntilIdle()

        assertEquals(CustomersUiState.Error(LoadError.NO_CONNECTION), viewModel.uiState.value)
    }

    // Details

    @Test
    fun customerDetails_loadAndErrors() = runTest(dispatcher) {
        val viewModel = CustomerDetailsViewModel("c1", GetCustomerUseCase(repository))
        testScheduler.advanceUntilIdle()
        assertEquals(CustomerDetailsUiState.Content(testCustomer()), viewModel.uiState.value)
        assertEquals(testCustomer(), viewModel.customer)

        repository.customerResult = LoadResult.NotFound
        viewModel.refresh(quietly = true)
        assertIs<CustomerDetailsUiState.Content>(viewModel.uiState.value)
        testScheduler.advanceUntilIdle()
        assertEquals(CustomerDetailsUiState.Error(LoadError.NOT_FOUND), viewModel.uiState.value)
    }

    @Test
    fun installationDetails_load() = runTest(dispatcher) {
        val viewModel = InstallationDetailsViewModel("i1", GetInstallationUseCase(repository), ListExtinguishersUseCase(FakeExtinguishersRepository()), ListInstallationReportsUseCase(FakeVisitsRepository()), GetReportPdfUseCase(FakeVisitsRepository()))
        testScheduler.advanceUntilIdle()

        assertEquals(InstallationDetailsUiState.Content(testInstallation()), viewModel.uiState.value)
    }

    // Customer form

    @Test
    fun customerForm_editsTheDraft_andSaves() = runTest(dispatcher) {
        val viewModel = CustomerFormViewModel(null, SaveCustomerUseCase(repository))

        viewModel.update { it.copy(number = "1042", name = "Silva") }
        viewModel.addContact()
        viewModel.updateContact(0) { it.copy(name = "Maria") }
        viewModel.addContact()
        viewModel.removeContact(1)
        viewModel.save()
        assertEquals(CustomerFormUiState.Saving, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        assertIs<CustomerFormUiState.Saved>(viewModel.uiState.value)
        val (id, draft) = repository.savedCustomers.single()
        assertEquals(null, id)
        assertEquals(listOf("Maria"), draft.additionalContacts.map { it.name })
    }

    @Test
    fun customerForm_editingStartsFromTheCustomer_andShowsErrorsUntilChanged() = runTest(dispatcher) {
        val viewModel = CustomerFormViewModel(testCustomer(), SaveCustomerUseCase(repository))
        assertEquals("Armazéns Silva", viewModel.draft.value.name)
        assertEquals("123456789", viewModel.draft.value.taxNumber)

        repository.saveCustomerResult = SaveResult.Failed(SaveError.NUMBER_IN_USE)
        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals(CustomerFormUiState.Error(SaveError.NUMBER_IN_USE), viewModel.uiState.value)

        viewModel.update { it.copy(number = "2") }
        assertEquals(CustomerFormUiState.Idle, viewModel.uiState.value)
        assertEquals("c1", repository.savedCustomers.single().first)
    }

    @Test
    fun customerForm_blockingOrDeactivatingIsConfirmed() {
        val active = CustomerFormViewModel(testCustomer(), SaveCustomerUseCase(repository))
        assertFalse(active.needsStatusConfirmation)
        active.update { it.copy(status = CustomerStatus.BLOCKED) }
        assertTrue(active.needsStatusConfirmation)
        active.update { it.copy(status = CustomerStatus.INACTIVE) }
        assertTrue(active.needsStatusConfirmation)

        val blocked = CustomerFormViewModel(testCustomer(status = CustomerStatus.BLOCKED), SaveCustomerUseCase(repository))
        assertFalse(blocked.needsStatusConfirmation)
        blocked.update { it.copy(status = CustomerStatus.ACTIVE) }
        assertFalse(blocked.needsStatusConfirmation)
    }

    // Installation form

    @Test
    fun installationForm_loadsTechnicians_keepingTheCurrentOne() = runTest(dispatcher) {
        val editing = testInstallation(technician = UserRef("old", "Diogo"))
        val viewModel = InstallationFormViewModel("c1", "Silva", editing, SaveInstallationUseCase(repository), GetTechniciansUseCase(repository))
        assertEquals("41.1, -8.6", viewModel.draft.value.coordinates)
        assertEquals("old", viewModel.draft.value.usualTechnicianId)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Bruno", "Diogo"), viewModel.technicians.value.map { it.name })
    }

    @Test
    fun installationForm_savesForTheCustomer() = runTest(dispatcher) {
        val viewModel = InstallationFormViewModel("c1", "Silva", null, SaveInstallationUseCase(repository), GetTechniciansUseCase(repository))

        viewModel.update { it.copy(name = "Armazém", coordinates = "41.2, -8.6") }
        viewModel.save()
        testScheduler.advanceUntilIdle()

        assertIs<InstallationFormUiState.Saved>(viewModel.uiState.value)
        assertEquals(41.2 to -8.6, repository.savedInstallations.single().third)

        viewModel.update { it.copy(coordinates = "nope") }
        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals(InstallationFormUiState.Error(SaveError.INVALID_COORDINATES), viewModel.uiState.value)
    }
}
