package com.ricardofrango.firebook.visits.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.*

/** `GET /technician/offline-package`: what the Android app downloads before the technician leaves the office. */
class OfflinePackageRoutesTest {

    private class Fixture(
        val client: HttpClient,
        val admin: String,
        val technician: String,
        val technicianId: String,
        val otherTechnicianId: String,
        val customerId: String,
    )

    private fun packageTest(block: suspend Fixture.() -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf("firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL, "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD),
            )
        }
        application { module() }
        startApplication()
        val client = createClient { install(ContentNegotiation) { json() } }
        val admin = client.token()
        val (technician, technicianId) = client.user(admin, Role.MAINTENANCE_TECHNICIAN)
        val (_, otherId) = client.user(admin, Role.MAINTENANCE_TECHNICIAN)
        val customer = client.post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Padaria Sol Nascente", mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }.body<CustomerResponse>()
        Fixture(client, admin, technician, technicianId, otherId, customer.id).block()
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.body<AuthResponse>().accessToken

    /** A token and the ID of a new user. */
    private suspend fun HttpClient.user(admin: String, role: Role): Pair<String, String> {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, "Ana Mendes", role))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return token(email, "user-password-123") to created.user.id
    }

    private val lisbonToday get() = LocalDate.now(ZoneId.of("Europe/Lisbon"))

    /** An installation with a usual technician, planned for [plannedMonth] and last maintained on [lastMaintenanceOn]. */
    private suspend fun Fixture.installation(
        name: String, usualTechnicianId: String?, plannedMonth: Int?, lastMaintenanceOn: String? = null,
    ) = client.post("/customers/$customerId/installations") {
        bearerAuth(admin)
        contentType(ContentType.Application.Json)
        setBody(
            InstallationRequest(
                name = name, address = AddressDto(city = "Lisboa"), plannedMonth = plannedMonth,
                usualTechnicianId = usualTechnicianId, lastMaintenanceOn = lastMaintenanceOn,
            ),
        )
    }.body<InstallationResponse>().id

    private suspend fun Fixture.extinguisher(installationId: String, number: String) = client.post("/installations/$installationId/extinguishers") {
        bearerAuth(admin)
        contentType(ContentType.Application.Json)
        setBody(
            ExtinguisherRequest(
                number = number, serialNumber = "SN-$installationId-$number", agent = ExtinguisherAgent.POWDER_ABC, capacity = 6.0,
                capacityUnit = CapacityUnit.KG, manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12", lastChargeOn = "2025-01-01",
            ),
        )
    }.body<ExtinguisherResponse>().id

    private suspend fun Fixture.offlinePackage(token: String = technician) = client.get("/technician/offline-package") { bearerAuth(token) }

    private val thisMonth get() = lisbonToday.monthValue
    private val nextMonthButOneYear get() = lisbonToday.minusMonths(1).monthValue

    @Test
    fun package_hasTheTechniciansInstallationsDueOrOverdue() = packageTest {
        val due = installation("Due", technicianId, plannedMonth = thisMonth)
        val overdue = installation("Overdue", technicianId, plannedMonth = null, lastMaintenanceOn = lisbonToday.minusYears(2).toString())
        val scheduled = installation("Scheduled", technicianId, plannedMonth = nextMonthButOneYear)
        val others = installation("Others", otherTechnicianId, plannedMonth = thisMonth)
        listOf(due, overdue, scheduled, others).forEach { extinguisher(it, "01") }

        val response = offlinePackage()
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<OfflinePackageResponse>()
        assertEquals(setOf(due, overdue), body.installations.map { it.preparation.installation.id }.toSet())
        assertEquals(2, body.installations.size)
        assertTrue(body.workshops.isNotEmpty())
        assertTrue(body.rejectionReasons.any { it.code == "gauge_damaged" })
        assertTrue(body.downloadedAt.isNotBlank())
        assertTrue(body.installations.all { it.visitInProgress == null })
    }

    @Test
    fun package_extinguishersCarryThePreviousValues() = packageTest {
        val id = installation("Forno", technicianId, plannedMonth = thisMonth)
        val ids = listOf(extinguisher(id, "01"), extinguisher(id, "02"))
        val workshop = offlinePackage().body<OfflinePackageResponse>().workshops.first().id

        // Before any validated visit there is nothing to compare with
        val first = offlinePackage().body<OfflinePackageResponse>().installations.single()
        assertEquals(listOf("01", "02"), first.extinguishers.map { it.number })
        assertTrue(first.extinguishers.all { it.status == VisitExtinguisherStatus.PLANNED && it.previous == null && it.record == VisitRecordDto() })

        // One visit, validated
        val visit = client.post("/installations/$id/visits") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(OpenVisitRequest(workshop, contactsConfirmed = true))
        }.body<VisitResponse>()
        suspend fun save(extinguisherId: String, record: VisitRecordDto) = client.put("/visits/${visit.id}/extinguishers/$extinguisherId") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(record)
        }
        save(
            ids[0],
            VisitRecordDto(
                pressureBar = 12.1, finalWeightKg = 9.6, powderBatch = "L-2026-0312", checks = CheckCode.entries.associateWith { CheckValue.YES },
                operations = setOf(VisitOperation.ANNUAL_MAINTENANCE), result = VisitResult.APPROVED,
            ),
        )
        save(ids[1], VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE))
        client.post("/visits/${visit.id}/submit") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))
        }
        client.post("/visits/${visit.id}/validate") { bearerAuth(admin) }

        // A new cycle: due again
        client.put("/installations/$id") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(
                InstallationRequest(
                    name = "Forno", address = AddressDto(city = "Lisboa"), usualTechnicianId = technicianId,
                    lastMaintenanceOn = lisbonToday.minusYears(2).toString(),
                ),
            )
        }

        val again = offlinePackage().body<OfflinePackageResponse>().installations.single()
        val approved = again.extinguishers.first { it.id == ids[0] }
        val previous = assertNotNull(approved.previous)
        assertEquals(lisbonToday.toString(), previous.visitDate)
        assertEquals(VisitResult.APPROVED, previous.result)
        assertEquals(9.6, previous.finalWeightKg)
        assertEquals(12.1, previous.pressureBar)
        assertEquals("L-2026-0312", previous.powderBatch)
        assertEquals(VisitExtinguisherStatus.PLANNED, approved.status)
        assertEquals(VisitRecordDto(), approved.record)
        assertNotNull(again.extinguishers.first { it.id == ids[1] }.previous)
    }

    @Test
    fun package_includesTheVisitInProgress() = packageTest {
        val id = installation("Forno", technicianId, plannedMonth = thisMonth)
        val ids = listOf(extinguisher(id, "01"), extinguisher(id, "02"))
        val workshop = offlinePackage().body<OfflinePackageResponse>().workshops.first().id
        val visit = client.post("/installations/$id/visits") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(OpenVisitRequest(workshop, contactsConfirmed = true))
        }.body<VisitResponse>()
        client.put("/visits/${visit.id}/extinguishers/${ids[0]}") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE))
        }

        val entry = offlinePackage().body<OfflinePackageResponse>().installations.single()
        assertEquals(visit.id, entry.preparation.visitInProgressId)
        val inProgress = assertNotNull(entry.visitInProgress)
        assertEquals(visit.id, inProgress.id)
        assertEquals(QuickOutcome.INACCESSIBLE, inProgress.extinguishers.first { it.id == ids[0] }.record.outcome)
        assertEquals(1, inProgress.extinguishers.first { it.id == ids[0] }.version)
    }

    @Test
    fun package_includesTheSigners() = packageTest {
        val (coordinator, coordinatorId) = client.user(admin, Role.COORDINATOR_TECHNICIAN)
        client.put("/auth/me/signature") {
            bearerAuth(coordinator)
            contentType(ContentType.Application.Json)
            setBody(SaveSignatureRequest("M2 2 L3 3"))
        }

        val signers = offlinePackage().body<OfflinePackageResponse>().signers

        assertEquals(listOf(SignerResponse(coordinatorId, "Ana Mendes", "M2 2 L3 3")), signers.coordinators)
        assertEquals(emptyList(), signers.techniciansInCharge)
    }

    @Test
    fun package_isRefusedToAdministrativeStaff() = packageTest {
        val (office, _) = client.user(admin, Role.ADMINISTRATIVE)
        assertEquals(HttpStatusCode.Forbidden, offlinePackage(office).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/technician/offline-package").status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
