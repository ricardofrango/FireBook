package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.FakeCustomersRepository
import com.ricardofrango.firebook.customers.domain.GetTechniciansUseCase
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.planning.FakePlanningRepository
import com.ricardofrango.firebook.planning.domain.DueExtinguishersPage
import com.ricardofrango.firebook.planning.domain.GetDueExtinguishersUseCase
import com.ricardofrango.firebook.planning.domain.GetPlanningUseCase
import com.ricardofrango.firebook.planning.domain.PlanningFilter
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import com.ricardofrango.firebook.planning.testDueExtinguisher
import com.ricardofrango.firebook.planning.testPage
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.dueextinguishers.DueExtinguishersUiState
import com.ricardofrango.firebook.presentation.dueextinguishers.DueExtinguishersViewModel
import com.ricardofrango.firebook.presentation.planning.PlanningUiState
import com.ricardofrango.firebook.presentation.planning.PlanningViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PlanningViewModelsTest : ViewModelTest() {
    private val planning = FakePlanningRepository()
    private val customers = FakeCustomersRepository()
    private val november = CalendarMonth(2026, 11)

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    private fun planningViewModel(view: PlanningView = PlanningView.MONTH) =
        PlanningViewModel(view, GetPlanningUseCase(planning), GetTechniciansUseCase(customers)) { CalendarDate(2026, 11, 10) }

    @Test
    fun planning_loadsTheViewAndMonth_andMovesBetweenMonths() = runTest(dispatcher) {
        val viewModel = planningViewModel(PlanningView.OVERDUE)
        testScheduler.advanceUntilIdle()
        assertEquals(PlanningUiState.Content(testPage("i1")), viewModel.uiState.value)
        assertEquals(Triple(PlanningView.OVERDUE, november, PlanningFilter()), planning.lists.single())
        assertEquals(listOf("Bruno"), viewModel.technicians.value.map { it.name })

        viewModel.onViewChanged(PlanningView.MONTH)
        viewModel.nextMonth()
        testScheduler.advanceUntilIdle()
        assertEquals(CalendarMonth(2026, 12), planning.lists.last().second)
        viewModel.previousMonth()
        viewModel.previousMonth()
        testScheduler.advanceUntilIdle()
        assertEquals(CalendarMonth(2026, 10), planning.lists.last().second)
        viewModel.goToThisMonth()
        testScheduler.advanceUntilIdle()
        assertEquals(Triple(PlanningView.MONTH, november, PlanningFilter()), planning.lists.last())
    }

    @Test
    fun planning_searchesAfterTypingStops_andFilters() = runTest(dispatcher) {
        val viewModel = planningViewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onQueryChanged("s")
        viewModel.onQueryChanged("sil ")
        testScheduler.advanceUntilIdle()
        assertEquals(2, planning.lists.size)
        assertEquals("sil", planning.lists.last().third.query)

        viewModel.applyFilters("Porto", null, TechnicianChoice.None)
        testScheduler.advanceUntilIdle()
        assertEquals(PlanningFilter("sil ", "Porto", null, TechnicianChoice.None).copy(query = "sil"), planning.lists.last().third)
        assertEquals(2, viewModel.query.value.filter.count)

        viewModel.clearFilters()
        testScheduler.advanceUntilIdle()
        assertEquals(PlanningFilter(), planning.lists.last().third)
    }

    @Test
    fun planning_error() = runTest(dispatcher) {
        planning.listResult = LoadResult.NoConnection
        val viewModel = planningViewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(PlanningUiState.Error(LoadError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun dueExtinguishers_technicianSeesTheirsFirst_andSwitchesViews() = runTest(dispatcher) {
        val viewModel = DueExtinguishersViewModel(testUser, GetDueExtinguishersUseCase(planning))
        testScheduler.advanceUntilIdle()
        assertEquals(false to TechnicianChoice.Is(testUser.id), planning.dues.single())
        assertEquals(listOf("e1"), assertIs<DueExtinguishersUiState.Content>(viewModel.uiState.value).page.items.map { it.id })

        planning.dueResult = LoadResult.Loaded(DueExtinguishersPage(listOf(testDueExtinguisher("e2", DueStatus.OVERDUE)), 1, 1))
        viewModel.onOverdueChanged(true)
        viewModel.onMineChanged(false)
        testScheduler.advanceUntilIdle()
        assertEquals(true to TechnicianChoice.Any, planning.dues.last())
        assertEquals(listOf("e2"), assertIs<DueExtinguishersUiState.Content>(viewModel.uiState.value).page.items.map { it.id })
    }

    @Test
    fun dueExtinguishers_aTechnicianInChargeWhoIsAlsoAdministrativeSeesTheirsFirst() = runTest(dispatcher) {
        val user = testUser.copy(roles = setOf(Role.ADMINISTRATIVE, Role.TECHNICIAN_IN_CHARGE))
        val viewModel = DueExtinguishersViewModel(user, GetDueExtinguishersUseCase(planning))
        testScheduler.advanceUntilIdle()

        assertEquals(false to TechnicianChoice.Is(user.id), planning.dues.single())
        assertEquals(true, viewModel.query.value.canChooseMine)
    }

    @Test
    fun dueExtinguishers_officeSeesAll() = runTest(dispatcher) {
        val viewModel = DueExtinguishersViewModel(testUser.copy(roles = setOf(Role.ADMINISTRATOR)), GetDueExtinguishersUseCase(planning))
        testScheduler.advanceUntilIdle()
        assertEquals(false to TechnicianChoice.Any, planning.dues.single())
        assertEquals(false, viewModel.query.value.canChooseMine)
    }
}
