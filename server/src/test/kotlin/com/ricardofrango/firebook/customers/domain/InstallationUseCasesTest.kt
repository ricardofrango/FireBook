package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.InMemoryUserRepository
import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.auth.domain.testUser
import java.time.Duration
import java.util.UUID
import kotlin.test.*

class InstallationUseCasesTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val customers = InMemoryCustomerRepository()
    private val installations = InMemoryInstallationRepository()
    private val create = CreateInstallationUseCase(installations, customers, users, clock)
    private val update = UpdateInstallationUseCase(installations, users, clock)
    private val actor = UUID.randomUUID()
    private val customer = assertIs<SaveCustomerResult.Saved>(CreateCustomerUseCase(customers, clock)(actor, customerInput())).customer
    private val technician = testUser(email = "tec@alarmes24.pt", role = Role.MAINTENANCE_TECHNICIAN, name = "Bruno").also { users.create(it, clock.now) }

    private fun created(input: InstallationInput = installationInput()) =
        assertIs<SaveInstallationResult.Saved>(create(actor, customer.id, input)).installation

    @Test
    fun create_storesTheInstallationForTheCustomer() {
        val installation = created(installationInput(name = "  Armazém  ", latitude = 41.1, longitude = -8.6, usualTechnicianId = technician.id))

        assertEquals(customer.id, installation.customerId)
        assertEquals("Armazém", installation.name)
        assertEquals(41.1, installation.latitude)
        assertEquals(technician.id, installation.usualTechnicianId)
        assertEquals(AuditInfo(clock.now, actor, clock.now, actor), installation.audit)
        assertEquals(InstallationDetails(installation, customer), GetInstallationUseCase(installations, customers)(installation.id))
    }

    @Test
    fun create_forUnknownCustomer_isNotFound() {
        assertEquals(SaveInstallationResult.NotFound, create(actor, UUID.randomUUID(), installationInput()))
    }

    @Test
    fun create_validatesFields() {
        fun error(input: InstallationInput) = assertIs<SaveInstallationResult.Invalid>(create(actor, customer.id, input)).error

        assertEquals(InputError.INVALID_NAME, error(installationInput(name = " ")))
        assertEquals(InputError.INVALID_COORDINATES, error(installationInput(latitude = 41.0)))
        assertEquals(InputError.INVALID_COORDINATES, error(installationInput(latitude = 91.0, longitude = 0.0)))
        assertEquals(InputError.INVALID_COORDINATES, error(installationInput(latitude = 0.0, longitude = 181.0)))
        assertEquals(InputError.INVALID_MONTH, error(installationInput(plannedMonth = 13)))
        assertEquals(InputError.INVALID_TECHNICIAN, error(installationInput(usualTechnicianId = UUID.randomUUID())))
        val administrative = testUser(email = "adm@alarmes24.pt", role = Role.ADMINISTRATIVE).also { users.create(it, clock.now) }
        assertEquals(InputError.INVALID_TECHNICIAN, error(installationInput(usualTechnicianId = administrative.id)))
        val inactive = testUser(email = "old@alarmes24.pt", active = false).also { users.create(it, clock.now) }
        assertEquals(InputError.INVALID_TECHNICIAN, error(installationInput(usualTechnicianId = inactive.id)))
    }

    @Test
    fun update_keepsCustomerAndCreation_andAllowsTheCurrentTechnicianAfterDeactivation() {
        val installation = created(installationInput(usualTechnicianId = technician.id))
        users.deactivate(technician.id)
        clock.advance(Duration.ofMinutes(5))
        val editor = UUID.randomUUID()

        val updated = assertIs<SaveInstallationResult.Saved>(
            update(editor, installation.id, installationInput(name = "Armazém Norte", usualTechnicianId = technician.id)),
        ).installation

        assertEquals("Armazém Norte", updated.name)
        assertEquals(customer.id, updated.customerId)
        assertEquals(installation.audit.createdAt, updated.audit.createdAt)
        assertEquals(editor, updated.audit.updatedBy)
        assertEquals(SaveInstallationResult.NotFound, update(editor, UUID.randomUUID(), installationInput()))
    }

    @Test
    fun technicians_areActiveCoordinatorsAndMaintenanceTechnicians() {
        users.create(testUser(email = "coord@alarmes24.pt", role = Role.COORDINATOR_TECHNICIAN, name = "Ana"), clock.now)
        users.create(testUser(email = "adm@alarmes24.pt", role = Role.ADMINISTRATIVE, name = "Carla"), clock.now)
        users.create(testUser(email = "old@alarmes24.pt", active = false, name = "Diogo"), clock.now)

        assertEquals(listOf("Ana", "Bruno"), ListTechniciansUseCase(users)().map { it.name })
    }
}
