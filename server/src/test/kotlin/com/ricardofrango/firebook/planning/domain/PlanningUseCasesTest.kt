package com.ricardofrango.firebook.planning.domain

import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.config.MaintenanceIntervals
import com.ricardofrango.firebook.config.PlanningConfig
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.InMemoryExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.CreateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.extinguisherInput
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.InMemoryCustomerRepository
import com.ricardofrango.firebook.customers.domain.InMemoryInstallationRepository
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.PlanningView
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import java.time.Instant
import java.time.YearMonth
import java.util.UUID
import kotlin.test.*

class InMemoryPlanningRepository : PlanningRepository {
    val items = mutableListOf<PlannableInstallation>()
    val visits = mutableMapOf<UUID, PlanningVisitStatus>()
    override fun plannable() = items
    override fun visitStatuses(month: YearMonth) = visits
}

class PlanningUseCasesTest {
    // 2026-11-10 in Lisbon
    private val clock = MutableClock(Instant.parse("2026-11-10T10:00:00Z"))
    private val repository = InMemoryPlanningRepository()
    private val schedule = MaintenanceSchedule(PlanningConfig(listOf(60, 30)))
    private val list = ListPlanningUseCase(repository, schedule, clock)
    private val technician = UUID.randomUUID()

    private fun add(name: String, customer: String = "Silva", planned: Int? = 9, last: String? = null, technicianId: UUID? = null, city: String = "Porto",
        periodicity: MaintenancePeriodicity = MaintenancePeriodicity.ANNUAL) =
        PlannableInstallation(testInstallation(periodicity, planned, last, name, technicianId = technicianId, city = city), "10$name", customer, CustomerStatus.ACTIVE, 2)
            .also { repository.items += it }

    @Test
    fun month_listsThoseDueThen_byCustomerAndInstallation() {
        add("B", planned = 11)
        add("A", customer = "Padaria", planned = 11, last = "2025-11-05")
        add("C", planned = 9)
        add("D", planned = null)

        val november = list(PlanningView.MONTH, YearMonth.of(2026, 11), PlanningFilter()).entries
        assertEquals(listOf("A", "B"), november.map { it.plannable.installation.name })
        assertEquals(MaintenanceStatus.DUE, november.first().next.status)
        assertEquals(AlertKind.MONTH, november.first().alert?.kind)
        assertEquals(listOf("C"), list(PlanningView.MONTH, YearMonth.of(2027, 9), PlanningFilter()).entries.map { it.plannable.installation.name })
    }

    @Test
    fun listing_showsTheLatestVisitOfTheMonth_andAValidatedOneStaysInTheCurrentMonth() {
        add("Em curso", planned = 11)
        add("Validada", last = "2026-11-05")
        add("Sem visita", planned = 11)
        repository.visits[repository.items[0].installation.id] = PlanningVisitStatus.IN_PROGRESS
        repository.visits[repository.items[1].installation.id] = PlanningVisitStatus.VALIDATED

        val statuses = list(PlanningView.MONTH, YearMonth.of(2026, 11), PlanningFilter()).entries.associate { it.plannable.installation.name to it.visitStatus }
        assertEquals(mapOf("Em curso" to PlanningVisitStatus.IN_PROGRESS, "Validada" to PlanningVisitStatus.VALIDATED, "Sem visita" to null), statuses)
    }

    @Test
    fun overdueAndUnscheduled() {
        add("Old", last = "2024-09-01")
        add("Late", last = "2025-09-01")
        add("Fine", last = "2026-09-01")
        add("Unplanned", planned = null)

        assertEquals(listOf("Old", "Late"), list(PlanningView.OVERDUE, YearMonth.of(2026, 11), PlanningFilter()).entries.map { it.plannable.installation.name })
        assertEquals(listOf("Unplanned"), list(PlanningView.UNSCHEDULED, YearMonth.of(2026, 11), PlanningFilter()).entries.map { it.plannable.installation.name })
        val page = list(PlanningView.OVERDUE, YearMonth.of(2026, 11), PlanningFilter())
        assertEquals(listOf(2, 0, 1), listOf(page.overdueCount, page.monthCount, page.unscheduledCount))
    }

    @Test
    fun citiesAndMunicipalities_fromEveryPlannedInstallation() {
        add("A", city = "Porto")
        add("B", city = "porto ")
        add("C", city = "Lisboa", technicianId = technician)

        val page = list(PlanningView.MONTH, YearMonth.of(2026, 11), PlanningFilter(technician = TechnicianFilter.Is(technician)))
        assertEquals(listOf("Lisboa", "Porto"), page.cities)
        assertEquals(listOf("Matosinhos"), page.municipalities)
    }

    @Test
    fun filters() {
        add("Forno", customer = "Padaria Sol", planned = 11, technicianId = technician, city = "Lisboa")
        add("Armazém", customer = "Silva", planned = 11)
        val month = YearMonth.of(2026, 11)

        fun names(filter: PlanningFilter) = list(PlanningView.MONTH, month, filter).entries.map { it.plannable.installation.name }
        assertEquals(listOf("Forno"), names(PlanningFilter(query = "sol")))
        assertEquals(listOf("Armazém"), names(PlanningFilter(query = "10Arm")))
        assertEquals(listOf("Forno"), names(PlanningFilter(city = "lisboa")))
        assertEquals(listOf("Forno"), names(PlanningFilter(technician = TechnicianFilter.Is(technician))))
        assertEquals(listOf("Armazém"), names(PlanningFilter(technician = TechnicianFilter.None)))
        assertEquals(listOf("Forno", "Armazém"), names(PlanningFilter(municipality = "MATOSINHOS")).sortedDescending())
    }

    @Test
    fun summary_countsAndOrdersAlertsByUrgency() {
        val extinguishers = InMemoryExtinguisherRepository()
        add("Due", planned = 11)
        add("Overdue", last = "2025-09-01")
        add("Soon", planned = 1)
        add("Later", planned = 9)
        add("Unplanned", planned = null)
        val customers = InMemoryCustomerRepository()
        val installations = InMemoryInstallationRepository()
        val due = repository.items.first().installation
        installations.create(due)
        customers.create(
            Customer(due.customerId, "1", "Silva", null, Address(), MainContact(null, null, null), emptyList(), CustomerStatus.ACTIVE, null, false, false, due.audit),
        )
        val create = CreateExtinguisherUseCase(extinguishers, GetInstallationUseCase(installations, customers), clock)
        // Charge overdue (last 2020) and one in date
        create(UUID.randomUUID(), due.id, extinguisherInput(number = "1", serialNumber = null, lastChargeOn = "2020-01-01"))
        create(UUID.randomUUID(), due.id, extinguisherInput(number = "2", serialNumber = null, lastChargeOn = "2026-06-15", lastHydraulicTestOn = "2022-01-12"))

        val dueExtinguishers = ListDueExtinguishersUseCase(repository, extinguishers, DueDates(MaintenanceIntervals()), clock)
        val summary = PlanningSummaryUseCase(repository, schedule, dueExtinguishers, clock)(TechnicianFilter.Any)

        assertEquals(YearMonth.of(2026, 11), summary.month)
        assertEquals(1, summary.dueThisMonth)
        assertEquals(1, summary.overdue)
        assertEquals(1, summary.unscheduled)
        assertEquals(1, summary.extinguishersDue)
        assertEquals(listOf("Overdue", "Due", "Soon"), summary.alerts.map { it.plannable.installation.name })
        assertEquals(PlanningSummaryUseCase(repository, schedule, dueExtinguishers, clock)(TechnicianFilter.Is(technician)).alerts, emptyList())

        val listed = dueExtinguishers(TechnicianFilter.Any).single()
        assertEquals("1", listed.extinguisher.number)
        assertEquals(com.ricardofrango.firebook.extinguishers.DueStatus.OVERDUE, listed.status)
        assertEquals(java.time.LocalDate.parse("2025-01-01"), listed.dueOn)
        assertTrue(dueExtinguishers(TechnicianFilter.Is(technician)).isEmpty())
    }
}
