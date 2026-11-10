package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.domain.CreateCustomerUseCase
import com.ricardofrango.firebook.customers.domain.CreateInstallationUseCase
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.InMemoryCustomerRepository
import com.ricardofrango.firebook.customers.domain.InMemoryInstallationRepository
import com.ricardofrango.firebook.customers.domain.SaveCustomerResult
import com.ricardofrango.firebook.customers.domain.SaveInstallationResult
import com.ricardofrango.firebook.customers.domain.customerInput
import com.ricardofrango.firebook.customers.domain.installationInput
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.auth.domain.InMemoryUserRepository
import java.time.Duration
import java.util.UUID
import kotlin.test.*

class ExtinguisherUseCasesTest {
    private val clock = MutableClock()
    private val customers = InMemoryCustomerRepository()
    private val installations = InMemoryInstallationRepository()
    private val extinguishers = InMemoryExtinguisherRepository()
    private val getInstallation = GetInstallationUseCase(installations, customers)
    private val create = CreateExtinguisherUseCase(extinguishers, getInstallation, clock)
    private val update = UpdateExtinguisherUseCase(extinguishers, clock)
    private val list = ListExtinguishersUseCase(extinguishers, getInstallation)
    private val get = GetExtinguisherUseCase(extinguishers, getInstallation)
    private val change = ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock)
    private val actor = UUID.randomUUID()
    private val customer = assertIs<SaveCustomerResult.Saved>(CreateCustomerUseCase(customers, clock)(actor, customerInput())).customer
    private val installation = newInstallation("Armazém A")
    private val other = newInstallation("Padaria")

    private fun newInstallation(name: String) = assertIs<SaveInstallationResult.Saved>(
        CreateInstallationUseCase(installations, customers, InMemoryUserRepository(), clock)(actor, customer.id, installationInput(name = name)),
    ).installation

    private fun created(input: ExtinguisherInput = extinguisherInput(), installationId: UUID = installation.id) =
        assertIs<SaveExtinguisherResult.Saved>(create(actor, installationId, input)).extinguisher

    private fun error(result: SaveExtinguisherResult) = assertIs<SaveExtinguisherResult.Invalid>(result).error
    private fun error(result: ChangeStatusResult) = assertIs<ChangeStatusResult.Invalid>(result).error

    @Test
    fun create_storesAnActiveExtinguisher() {
        val extinguisher = created(extinguisherInput(number = " 07 "))

        assertEquals("07", extinguisher.number)
        assertEquals(installation.id, extinguisher.installationId)
        assertEquals(RegistryStatus.ACTIVE, extinguisher.status)
        assertEquals(java.time.LocalDate.parse("2022-01-12"), extinguisher.lastHydraulicTestOn)
        assertEquals(extinguisher, extinguishers.findById(extinguisher.id))
    }

    @Test
    fun create_forUnknownInstallation_isNotFound() {
        assertEquals(SaveExtinguisherResult.NotFound, create(actor, UUID.randomUUID(), extinguisherInput()))
    }

    @Test
    fun create_validatesFields() {
        fun error(input: ExtinguisherInput) = error(create(actor, installation.id, input))

        assertEquals(ExtinguisherError.INVALID_NUMBER, error(extinguisherInput(number = " ")))
        assertEquals(ExtinguisherError.MISSING_AGENT_DESCRIPTION, error(extinguisherInput(agent = ExtinguisherAgent.OTHER)))
        assertEquals(ExtinguisherError.INVALID_MEASURE, error(extinguisherInput(capacityUnit = null)))
        assertEquals(ExtinguisherError.INVALID_MEASURE, error(extinguisherInput(tareKg = -1.0)))
        assertEquals(ExtinguisherError.INVALID_DATE, error(extinguisherInput(manufacturedOn = "14/03/2019")))
        assertEquals(ExtinguisherError.INVALID_DATE, error(extinguisherInput(lastChargeOn = "2031-03-14")))
        assertEquals(ExtinguisherError.DATE_BEFORE_MANUFACTURE, error(extinguisherInput(lastHydraulicTestOn = "2018-02-10")))
    }

    @Test
    fun create_keepsTheDescriptionOnlyForOther() {
        assertNull(created(extinguisherInput(agentDescription = "ignored")).agentDescription)
        assertEquals(
            "Pó D",
            created(extinguisherInput(number = "08", serialNumber = null, agent = ExtinguisherAgent.OTHER, agentDescription = " Pó D ")).agentDescription,
        )
    }

    @Test
    fun create_enforcesUniqueness() {
        created()

        assertEquals(ExtinguisherError.NUMBER_IN_USE, error(create(actor, installation.id, extinguisherInput(number = "07", serialNumber = null))))
        assertEquals(ExtinguisherError.SERIAL_NUMBER_IN_USE, error(create(actor, other.id, extinguisherInput(number = "01", serialNumber = "sn-447921"))))
        // The same number in another installation is fine
        created(extinguisherInput(number = "07", serialNumber = null), installationId = other.id)
    }

    @Test
    fun create_reusesTheNumberOfAScrappedExtinguisher() {
        val old = created()
        change.scrap(actor, old.id, "Fim de vida útil")

        created(extinguisherInput(serialNumber = "SN-2"))
    }

    @Test
    fun update_changesFieldsButNotStatusOrInstallation() {
        val extinguisher = created()
        clock.advance(Duration.ofMinutes(5))
        val editor = UUID.randomUUID()

        val updated = assertIs<SaveExtinguisherResult.Saved>(update(editor, extinguisher.id, extinguisherInput(capacity = 9.0))).extinguisher

        assertEquals(9.0, updated.capacity)
        assertEquals(extinguisher.installationId, updated.installationId)
        assertEquals(RegistryStatus.ACTIVE, updated.status)
        assertEquals(extinguisher.audit.createdAt, updated.audit.createdAt)
        assertEquals(clock.now, updated.audit.updatedAt)
        assertEquals(editor, updated.audit.updatedBy)
        // Its own number and serial number are not a conflict
        assertIs<SaveExtinguisherResult.Saved>(update(actor, extinguisher.id, extinguisherInput()))
        assertEquals(SaveExtinguisherResult.NotFound, update(actor, UUID.randomUUID(), extinguisherInput()))
    }

    @Test
    fun removeAndReactivate() {
        val extinguisher = created()

        assertEquals(ChangeStatusResult.Changed, change.remove(actor, extinguisher.id, " Avaria no manómetro "))
        assertEquals(RegistryStatus.REMOVED, extinguishers.findById(extinguisher.id)!!.status)
        assertEquals("Avaria no manómetro", extinguishers.lastEvent(extinguisher.id)!!.reason)
        assertEquals(ExtinguisherError.INVALID_STATUS_CHANGE, error(change.remove(actor, extinguisher.id, null)))

        assertEquals(ChangeStatusResult.Changed, change.reactivate(actor, extinguisher.id))
        assertEquals(RegistryStatus.ACTIVE, extinguishers.findById(extinguisher.id)!!.status)
        assertEquals(ExtinguisherEventType.REACTIVATED, extinguishers.lastEvent(extinguisher.id)!!.type)
        assertEquals(ExtinguisherError.INVALID_STATUS_CHANGE, error(change.reactivate(actor, extinguisher.id)))
        assertEquals(ChangeStatusResult.NotFound, change.reactivate(actor, UUID.randomUUID()))
    }

    @Test
    fun scrap_needsAReasonAndIsFinal() {
        val extinguisher = created()

        assertEquals(ExtinguisherError.MISSING_REASON, error(change.scrap(actor, extinguisher.id, " ")))
        assertEquals(ChangeStatusResult.Changed, change.scrap(actor, extinguisher.id, "Corrosão no cilindro"))
        assertEquals(RegistryStatus.SCRAPPED, extinguishers.findById(extinguisher.id)!!.status)
        assertEquals(ExtinguisherError.INVALID_STATUS_CHANGE, error(change.reactivate(actor, extinguisher.id)))
        assertEquals(ExtinguisherError.INVALID_STATUS_CHANGE, error(change.transfer(actor, extinguisher.id, other.id)))
    }

    @Test
    fun replace_linksBothExtinguishers() {
        val old = created()
        val new = created(extinguisherInput(number = "09", serialNumber = "SN-552103"))

        assertEquals(ChangeStatusResult.Changed, change.replace(actor, old.id, new.id))

        val details = get(old.id)!!
        assertEquals(RegistryStatus.REPLACED, details.extinguisher.status)
        assertEquals(new.id, details.replacedBy?.id)
        assertEquals(old.id, get(new.id)!!.replaces?.id)
        assertEquals(new.id, details.lastEvent?.relatedExtinguisherId)
    }

    @Test
    fun replace_refusesInvalidReplacements() {
        val old = created()
        val elsewhere = created(extinguisherInput(number = "01", serialNumber = "SN-1"), installationId = other.id)
        val removed = created(extinguisherInput(number = "02", serialNumber = "SN-2")).also { change.remove(actor, it.id, null) }

        assertEquals(ExtinguisherError.INVALID_REPLACEMENT, error(change.replace(actor, old.id, old.id)))
        assertEquals(ExtinguisherError.INVALID_REPLACEMENT, error(change.replace(actor, old.id, elsewhere.id)))
        assertEquals(ExtinguisherError.INVALID_REPLACEMENT, error(change.replace(actor, old.id, removed.id)))
        assertEquals(ExtinguisherError.INVALID_REPLACEMENT, error(change.replace(actor, old.id, UUID.randomUUID())))
    }

    @Test
    fun transfer_movesTheExtinguisherAndShowsItInTheOldInstallation() {
        val extinguisher = created()

        assertEquals(ChangeStatusResult.Changed, change.transfer(actor, extinguisher.id, other.id))

        assertEquals(other.id, extinguishers.findById(extinguisher.id)!!.installationId)
        val inNew = list(other.id, null, ExtinguisherFilter.ALL)!!.single()
        assertEquals(ExtinguisherStatus.ACTIVE, inNew.status)
        val inOld = list(installation.id, null, ExtinguisherFilter.ALL)!!.single()
        assertEquals(ExtinguisherStatus.TRANSFERRED, inOld.status)
        assertEquals(other.id, inOld.transferredTo)
        assertTrue(list(installation.id, null, ExtinguisherFilter.ACTIVE)!!.isEmpty())
        // Its number is free again in the old installation
        created(extinguisherInput(serialNumber = null))
    }

    @Test
    fun transfer_refusesInvalidDestinations() {
        val extinguisher = created()
        created(extinguisherInput(serialNumber = null), installationId = other.id)
        val inactive = newInstallation("Fechada").also { installations.update(it.copy(status = InstallationStatus.INACTIVE)) }

        assertEquals(ExtinguisherError.INVALID_DESTINATION, error(change.transfer(actor, extinguisher.id, installation.id)))
        assertEquals(ExtinguisherError.INVALID_DESTINATION, error(change.transfer(actor, extinguisher.id, inactive.id)))
        assertEquals(ExtinguisherError.INVALID_DESTINATION, error(change.transfer(actor, extinguisher.id, UUID.randomUUID())))
        assertEquals(ExtinguisherError.NUMBER_IN_USE, error(change.transfer(actor, extinguisher.id, other.id)))
    }

    @Test
    fun list_searchesAndFilters() {
        created(extinguisherInput(number = "10", serialNumber = "SN-10"))
        val removed = created(extinguisherInput(number = "2", serialNumber = "ABC-2"))
        change.remove(actor, removed.id, null)

        assertEquals(listOf("2", "10"), list(installation.id, null, ExtinguisherFilter.ALL)!!.map { it.extinguisher.number })
        assertEquals(listOf("2"), list(installation.id, "abc", ExtinguisherFilter.ALL)!!.map { it.extinguisher.number })
        assertEquals(listOf("2", "10"), list(installation.id, "sintex", ExtinguisherFilter.ALL)!!.map { it.extinguisher.number })
        assertEquals(listOf("10"), list(installation.id, null, ExtinguisherFilter.ACTIVE)!!.map { it.extinguisher.number })
        assertEquals(listOf("2"), list(installation.id, null, ExtinguisherFilter.OUT_OF_SERVICE)!!.map { it.extinguisher.number })
        assertNull(list(UUID.randomUUID(), null, ExtinguisherFilter.ALL))
    }

    @Test
    fun capacityUnitIsKeptForLitres() {
        assertEquals(CapacityUnit.LITRES, created(extinguisherInput(agent = ExtinguisherAgent.WATER, capacity = 9.0, capacityUnit = CapacityUnit.LITRES)).capacityUnit)
    }
}
