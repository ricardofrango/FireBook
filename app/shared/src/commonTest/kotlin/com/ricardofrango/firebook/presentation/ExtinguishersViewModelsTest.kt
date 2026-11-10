package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.FakeCustomersRepository
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.FakeExtinguishersRepository
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherField
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.FieldError
import com.ricardofrango.firebook.extinguishers.domain.GetExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.extinguishers.domain.SaveExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.SearchInstallationsUseCase
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import com.ricardofrango.firebook.extinguishers.testExtinguisher
import com.ricardofrango.firebook.extinguishers.testInstallationRef
import com.ricardofrango.firebook.extinguishers.testOption
import com.ricardofrango.firebook.extinguishers.testSummary
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.extinguisher.ExtinguisherDetailsUiState
import com.ricardofrango.firebook.presentation.extinguisher.ExtinguisherDetailsViewModel
import com.ricardofrango.firebook.presentation.extinguisher.StatusDialog
import com.ricardofrango.firebook.presentation.extinguisherform.ExtinguisherFormUiState
import com.ricardofrango.firebook.presentation.extinguisherform.ExtinguisherFormViewModel
import com.ricardofrango.firebook.presentation.extinguisherform.FormHeader
import com.ricardofrango.firebook.presentation.extinguishers.ExtinguishersUiState
import com.ricardofrango.firebook.presentation.extinguishers.ExtinguishersViewModel
import com.ricardofrango.firebook.presentation.extinguishers.ListHeader
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsViewModel
import com.ricardofrango.firebook.presentation.installation.InstallationExtinguishers
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtinguishersViewModelsTest : ViewModelTest() {
    private val repository = FakeExtinguishersRepository()
    private val customers = FakeCustomersRepository()

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    private fun details() = ExtinguisherDetailsViewModel(
        "e1", GetExtinguisherUseCase(repository), ListExtinguishersUseCase(repository), SearchInstallationsUseCase(repository), ChangeExtinguisherStatusUseCase(repository),
    )

    private fun form(editing: com.ricardofrango.firebook.extinguishers.domain.Extinguisher? = null, replacesId: String? = null) = ExtinguisherFormViewModel(
        "i1", editing, replacesId,
        SaveExtinguisherUseCase(repository) { CalendarDate(2026, 11, 10) }, ChangeExtinguisherStatusUseCase(repository), GetInstallationUseCase(customers),
    )

    // List

    @Test
    fun list_loads_searchesAfterTypingStops_andFilters() = runTest(dispatcher) {
        repository.listResult = LoadResult.Loaded(listOf(testSummary("e1")))
        val viewModel = ExtinguishersViewModel("i1", ListExtinguishersUseCase(repository), GetInstallationUseCase(customers))
        testScheduler.advanceUntilIdle()
        assertEquals(ExtinguishersUiState.Content(listOf(testSummary("e1")), filtered = false), viewModel.uiState.value)
        assertEquals(ListHeader("Armazém A", "Armazéns Silva"), viewModel.header.value)

        viewModel.onQueryChanged("0")
        viewModel.onQueryChanged("07 ")
        testScheduler.advanceUntilIdle()
        viewModel.onFilterChanged(ExtinguisherFilter.OUT_OF_SERVICE)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(Triple("i1", "", ExtinguisherFilter.ALL), Triple("i1", "07", ExtinguisherFilter.ALL), Triple("i1", "07", ExtinguisherFilter.OUT_OF_SERVICE)), repository.lists)
        assertTrue(assertIs<ExtinguishersUiState.Content>(viewModel.uiState.value).filtered)

        repository.listResult = LoadResult.NoConnection
        viewModel.clearFilter()
        testScheduler.advanceUntilIdle()
        assertEquals(ExtinguishersUiState.Error(LoadError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun installationDetails_showsTheFirstThree_andCountsThoseStillThere() = runTest(dispatcher) {
        repository.listResult = LoadResult.Loaded(
            listOf(testSummary("1"), testSummary("2"), testSummary("3", status = ExtinguisherStatus.REMOVED), testSummary("4"), testSummary("5", status = ExtinguisherStatus.TRANSFERRED)),
        )
        val viewModel = InstallationDetailsViewModel("i1", GetInstallationUseCase(customers), ListExtinguishersUseCase(repository))
        testScheduler.advanceUntilIdle()

        val loaded = assertIs<InstallationExtinguishers.Loaded>(viewModel.extinguishers.value)
        assertEquals(listOf("1", "2", "3"), loaded.first.map { it.id })
        assertEquals(4, loaded.count)
        assertTrue(loaded.hasMore)
    }

    // Details

    @Test
    fun details_remove_closesTheDialogAndShowsTheNewStatus() = runTest(dispatcher) {
        val viewModel = details()
        testScheduler.advanceUntilIdle()

        viewModel.openRemove()
        viewModel.onReasonChanged("Avaria no manómetro")
        viewModel.confirm()
        assertTrue(viewModel.dialog.value?.working == true)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.dialog.value)
        assertEquals(ExtinguisherStatus.REMOVED, assertIs<ExtinguisherDetailsUiState.Content>(viewModel.uiState.value).extinguisher.status)
        assertEquals(listOf("remove e1 Avaria no manómetro"), repository.changes)
    }

    @Test
    fun details_scrap_needsAReason_andShowsServerErrors() = runTest(dispatcher) {
        val viewModel = details()
        testScheduler.advanceUntilIdle()

        viewModel.openScrap()
        viewModel.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals(StatusDialog.Scrap(error = StatusChangeError.MISSING_REASON), viewModel.dialog.value)
        assertTrue(repository.changes.isEmpty())

        repository.changeResult = StatusChangeResult.Failed(StatusChangeError.INVALID_STATUS_CHANGE)
        viewModel.onReasonChanged("Corrosão")
        viewModel.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals(StatusDialog.Scrap(reason = "Corrosão", error = StatusChangeError.INVALID_STATUS_CHANGE), viewModel.dialog.value)

        viewModel.closeDialog()
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun details_replace_offersTheOtherActiveExtinguishers() = runTest(dispatcher) {
        repository.listResult = LoadResult.Loaded(listOf(testSummary("e1", "07"), testSummary("e2", "09"), testSummary("e3", "02")))
        val viewModel = details()
        testScheduler.advanceUntilIdle()

        viewModel.openReplace()
        testScheduler.advanceUntilIdle()
        val dialog = assertIs<StatusDialog.Replace>(viewModel.dialog.value)
        assertEquals(listOf("e2", "e3"), dialog.candidates?.map { it.id })
        assertEquals(Triple("i1", "", ExtinguisherFilter.ACTIVE), repository.lists.last())

        viewModel.onQueryChanged("09")
        assertEquals(listOf("e2"), assertIs<StatusDialog.Replace>(viewModel.dialog.value).shown.map { it.id })

        viewModel.confirm()
        assertTrue(repository.changes.isEmpty(), "Nothing chosen yet")
        viewModel.select("e2")
        viewModel.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("replace e1 e2"), repository.changes)
        assertEquals("09", assertIs<ExtinguisherDetailsUiState.Content>(viewModel.uiState.value).extinguisher.replacedBy?.number)
    }

    @Test
    fun details_transfer_searchesOtherInstallations() = runTest(dispatcher) {
        repository.installationsResult = LoadResult.Loaded(listOf(testOption(testInstallationRef.id, "Armazém A"), testOption("i2", "Padaria — Forno")))
        val viewModel = details()
        testScheduler.advanceUntilIdle()

        viewModel.openTransfer()
        viewModel.onQueryChanged("pad")
        testScheduler.advanceUntilIdle()

        val dialog = assertIs<StatusDialog.Transfer>(viewModel.dialog.value)
        assertEquals(listOf("i2"), dialog.options?.map { it.id })
        viewModel.select("i2")
        viewModel.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("transfer e1 i2"), repository.changes)
        assertNull(viewModel.dialog.value)
    }

    // Form

    @Test
    fun form_new_startsWithTheInstallationsPlace_andShowsFieldErrors() = runTest(dispatcher) {
        val viewModel = form()
        testScheduler.advanceUntilIdle()
        assertEquals(FormHeader("Armazém A", "Armazéns Silva"), viewModel.header.value)
        assertEquals("A", viewModel.draft.value.building)
        assertEquals("0", viewModel.draft.value.floor)

        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals(ExtinguisherFormUiState.Invalid(mapOf(ExtinguisherField.NUMBER to FieldError.REQUIRED)), viewModel.uiState.value)

        viewModel.update { it.copy(number = "12") }
        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals("12", assertIs<ExtinguisherFormUiState.Saved>(viewModel.uiState.value).extinguisher.number)
        assertNull(repository.saved.single().first)
    }

    @Test
    fun form_edit_startsWithTheExtinguishersValues() = runTest(dispatcher) {
        val viewModel = form(editing = testExtinguisher())
        testScheduler.advanceUntilIdle()

        assertEquals("9,8", viewModel.draft.value.tareKg)
        assertEquals("14/03/2019", viewModel.draft.value.manufacturedOn)
        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals("e1", repository.saved.single().first)
    }

    @Test
    fun form_replacement_replacesAfterSaving_andRetriesOnlyThat() = runTest(dispatcher) {
        repository.changeResult = StatusChangeResult.Failed(StatusChangeError.NO_CONNECTION)
        val viewModel = form(replacesId = "e1")
        testScheduler.advanceUntilIdle()
        viewModel.update { it.copy(number = "09") }

        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertEquals(ExtinguisherFormUiState.ReplaceFailed(StatusChangeError.NO_CONNECTION), viewModel.uiState.value)

        repository.changeResult = null
        viewModel.save()
        testScheduler.advanceUntilIdle()
        assertIs<ExtinguisherFormUiState.Saved>(viewModel.uiState.value)
        assertEquals(1, repository.saved.size, "Created once")
        assertEquals(listOf("replace e1 new", "replace e1 new"), repository.changes)
    }
}
