package com.ricardofrango.firebook.visits.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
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
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.api.ExtinguisherElsewhereResponse
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
import com.ricardofrango.firebook.visits.api.CorrectVisitRecordRequest
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.VisitListResponse
import com.ricardofrango.firebook.visits.api.RejectionDto
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignerDto
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.*

class VisitsRoutesTest {

    private fun visitsTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf("firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL, "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.token(email: String = ADMIN_EMAIL, password: String = ADMIN_PASSWORD) = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(email, password))
    }.body<AuthResponse>().accessToken

    private suspend fun HttpClient.userToken(admin: String, role: Role): String = userToken(admin, setOf(role))

    private suspend fun HttpClient.userToken(admin: String, roles: Set<Role>): String = user(admin, roles).token

    private class SignedInUser(val token: String, val id: String, val email: String)

    private suspend fun HttpClient.user(admin: String, roles: Set<Role>, name: String = "Ana Mendes"): SignedInUser {
        val email = "${UUID.randomUUID()}@alarmes24.pt"
        val created = post("/users") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, name, roles = roles, nif = "501964843".takeIf { Role.TECHNICIAN_IN_CHARGE in roles }))
        }.body<TemporaryPasswordResponse>()
        val token = token(email, created.temporaryPassword)
        post("/auth/change-password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(created.temporaryPassword, "user-password-123"))
        }
        return SignedInUser(token(email, "user-password-123"), created.user.id, email)
    }

    private suspend fun HttpClient.saveSignature(token: String, signature: String) = put("/auth/me/signature") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(SaveSignatureRequest(signature))
    }

    /** A visit whose extinguishers are all accounted for, ready to submit. */
    private suspend fun HttpClient.readyVisit(admin: String, technician: String): String {
        val (forno, _, ids) = setUp(admin)
        val workshop = get("/installations/$forno/visit-preparation") { bearerAuth(admin) }.body<VisitPreparationResponse>().workshops[0].id
        val visit = open(technician, forno, workshop).body<VisitResponse>()
        ids.forEach { save(technician, visit.id, it, VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)) }
        return visit.id
    }

    private suspend fun HttpClient.submit(token: String, visitId: String, request: SubmitVisitRequest) = post("/visits/$visitId/submit") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(request)
    }

    /** A bakery with two installations; the first has two extinguishers, the first of them due for a charge. */
    private suspend fun HttpClient.setUp(admin: String): Triple<String, String, List<String>> {
        val customer = post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Padaria Sol Nascente", mainContact = MainContactDto("Sofia Silva", "+351 229 000 000")))
        }.body<CustomerResponse>()
        suspend fun installation(name: String) = post("/customers/${customer.id}/installations") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(InstallationRequest(name = name, address = AddressDto(city = "Lisboa")))
        }.body<InstallationResponse>().id
        val forno = installation("Padaria — Forno")
        val armazem = installation("Armazém")
        suspend fun extinguisher(installationId: String, number: String, serial: String, lastCharge: String) = post("/installations/$installationId/extinguishers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(
                ExtinguisherRequest(
                    number = number, serialNumber = serial, agent = ExtinguisherAgent.POWDER_ABC, capacity = 6.0, capacityUnit = CapacityUnit.KG,
                    manufacturedOn = "2019-03-14", lastHydraulicTestOn = "2022-01-12", lastChargeOn = lastCharge,
                ),
            )
        }.body<ExtinguisherResponse>().id
        val ids = listOf(extinguisher(forno, "01", "SN-1", "2020-01-01"), extinguisher(forno, "02", "SN-2", LocalDate.now().minusYears(1).toString()))
        extinguisher(armazem, "09", "SN-9", "2025-01-01")
        return Triple(forno, armazem, ids)
    }

    private suspend fun HttpClient.open(token: String, installationId: String, workshopId: String, charges: List<String> = emptyList()) =
        post("/installations/$installationId/visits") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(OpenVisitRequest(workshopId, contactsConfirmed = true, charges = charges))
        }

    private suspend fun HttpClient.save(token: String, visitId: String, extinguisherId: String, record: VisitRecordDto) =
        put("/visits/$visitId/extinguishers/$extinguisherId") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(record)
        }

    private suspend fun HttpResponse.errorCode() = body<ErrorResponse>().code

    private val allYes = CheckCode.entries.associateWith { CheckValue.YES }

    @Test
    fun visit_prepareOpenRecordAndSubmit() = visitsTest { client ->
        val admin = client.token()
        val technician = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN)
        val (forno, _, ids) = client.setUp(admin)

        val preparation = client.get("/installations/$forno/visit-preparation") { bearerAuth(technician) }.body<VisitPreparationResponse>()
        assertEquals(2, preparation.extinguisherCount)
        assertEquals(listOf(ids[0]), preparation.charges.map { it.id })
        assertEquals("2020-01-01", preparation.charges.single().lastOn)
        assertEquals(listOf("Oficina fixa", "Oficina móvel"), preparation.workshops.map { it.name })
        assertEquals("70-LA-05", preparation.workshops[1].licensePlate)
        assertEquals("Sofia Silva", preparation.contacts.single().name)
        assertNull(preparation.visitInProgressId)

        val opened = client.open(technician, forno, preparation.workshops[0].id, charges = listOf(ids[0]))
        assertEquals(HttpStatusCode.Created, opened.status)
        val visit = opened.body<VisitResponse>()
        assertEquals(VisitStatus.IN_PROGRESS, visit.status)
        assertEquals("Ana Mendes", visit.technician.name)
        assertEquals(setOf(VisitOperation.ANNUAL_MAINTENANCE, VisitOperation.CHARGE), visit.extinguishers[0].plannedOperations)
        assertEquals(setOf(VisitOperation.ANNUAL_MAINTENANCE, VisitOperation.CHARGE), visit.extinguishers[0].record.operations)
        assertTrue(visit.extinguishers.all { it.status == VisitExtinguisherStatus.PLANNED })
        assertEquals(2, visit.blockers.size)
        assertTrue(visit.rejectionReasons.any { it.code == "gauge_damaged" })

        // One visit at a time per installation
        assertEquals(ErrorCodes.VISIT_IN_PROGRESS, client.open(technician, forno, preparation.workshops[0].id).errorCode())
        assertEquals(visit.id, client.get("/installations/$forno/visit-preparation") { bearerAuth(admin) }.body<VisitPreparationResponse>().visitInProgressId)
        assertEquals(visit.id, client.get("/installations/$forno/visit") { bearerAuth(admin) }.body<VisitResponse>().id)

        // APV with a blocking reason is refused
        val rejection = RejectionDto("gauge_damaged", "Manómetro", "Ponteiro partido", RecommendedAction.REPLACE)
        val contradictory = VisitRecordDto(result = VisitResult.APPROVED, rejections = listOf(rejection))
        assertEquals(ErrorCodes.INVALID_VISIT_RECORD, client.save(technician, visit.id, ids[0], contradictory).errorCode())

        val first = client.save(
            technician, visit.id, ids[0],
            VisitRecordDto(
                pressureBar = 12.1, finalWeightKg = 9.6, powderBatch = " L-2026-0312 ", checks = allYes,
                operations = setOf(VisitOperation.ANNUAL_MAINTENANCE, VisitOperation.CHARGE), result = VisitResult.REJECTED,
                rejections = listOf(rejection), operationalOnSite = false,
            ),
        ).body<VisitResponse>()
        val row = first.extinguishers[0]
        assertEquals(VisitExtinguisherStatus.REJECTED, row.status)
        assertEquals("L-2026-0312", row.record.powderBatch)
        assertEquals(listOf(rejection), row.record.rejections)
        assertEquals(1, first.blockers.size)

        // Not submittable while the second one is unverified
        val signatures = SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva"))
        suspend fun submit(body: SubmitVisitRequest = signatures) = client.post("/visits/${visit.id}/submit") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        assertEquals(ErrorCodes.VISIT_INCOMPLETE, submit().errorCode())

        client.save(technician, visit.id, ids[1], VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE))
        assertEquals(ErrorCodes.MISSING_SIGNATURE, submit(SubmitVisitRequest(signatures.signatures.copy(customerName = " "))).errorCode())
        assertEquals(ErrorCodes.SIGNATURE_TOO_LONG, submit(SubmitVisitRequest(signatures.signatures.copy(customer = "M" + "0".repeat(200_000)))).errorCode())
        val submitted = submit().body<VisitResponse>()
        assertEquals(VisitStatus.SUBMITTED, submitted.status)
        assertNotNull(submitted.submittedAt)
        assertEquals(ErrorCodes.VISIT_NOT_IN_PROGRESS, client.save(technician, visit.id, ids[1], VisitRecordDto()).errorCode())
        assertEquals(HttpStatusCode.NotFound, client.get("/installations/$forno/visit") { bearerAuth(admin) }.status)

        // Nothing reaches the registry until the visit is validated
        val today = LocalDate.now(ZoneId.of("Europe/Lisbon")).toString()
        assertEquals("2020-01-01", client.get("/extinguishers/${ids[0]}") { bearerAuth(admin) }.body<ExtinguisherResponse>().lastChargeOn)
        assertNull(client.get("/installations/$forno") { bearerAuth(admin) }.body<InstallationResponse>().lastMaintenanceOn)

        // Technicians neither list, correct, nor validate
        val coordinator = client.userToken(admin, Role.COORDINATOR_TECHNICIAN)
        suspend fun awaiting(token: String) = client.get("/visits?status=submitted") { bearerAuth(token) }
        suspend fun correct(token: String, extinguisherId: String, record: VisitRecordDto, reason: String) =
            client.put("/visits/${visit.id}/extinguishers/$extinguisherId/correction") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(CorrectVisitRecordRequest(record, reason))
            }
        suspend fun validate(token: String) = client.post("/visits/${visit.id}/validate") { bearerAuth(token) }
        assertEquals(HttpStatusCode.Forbidden, awaiting(technician).status)
        assertEquals(HttpStatusCode.Forbidden, validate(technician).status)
        assertEquals(HttpStatusCode.Forbidden, correct(technician, ids[0], row.record, "Engano").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/visits") { bearerAuth(coordinator) }.status)

        val listed = awaiting(coordinator).body<VisitListResponse>().items.single()
        assertEquals(visit.id, listed.id)
        assertEquals("Padaria — Forno", listed.installation.name)
        assertEquals("Ana Mendes", listed.technician.name)
        assertEquals(listOf(2, 0, 1, 1, 0), listOf(listed.extinguisherCount, listed.approved, listed.rejected, listed.notVerified, listed.corrections))
        assertEquals(1, client.get("/planning/summary") { bearerAuth(coordinator) }.body<PlanningSummaryResponse>().visitsAwaitingValidation)
        // The installation is in whichever view its plan puts it in
        // The installation is in whichever view its plan puts it in: unscheduled, then month once validated
        suspend fun planningStatus(token: String) = listOf("month", "overdue", "unscheduled").firstNotNullOf { view ->
            client.get("/planning?view=$view") { bearerAuth(token) }.body<PlanningListResponse>().items.firstOrNull { it.installationId == forno }
        }.visitStatus
        assertEquals(PlanningVisitStatus.AWAITING_VALIDATION, planningStatus(admin))
        assertEquals(0, client.get("/planning/summary") { bearerAuth(technician) }.body<PlanningSummaryResponse>().visitsAwaitingValidation)

        // The coordinator sees the signatures and corrects the weight, with a reason
        assertEquals("Sofia Silva", submitted.signatures?.customerName)
        val fixed = row.record.copy(finalWeightKg = 9.8)
        assertEquals(ErrorCodes.MISSING_REASON, correct(coordinator, ids[0], fixed, "  ").errorCode())
        assertEquals(ErrorCodes.VISIT_INCOMPLETE, correct(coordinator, ids[0], fixed.copy(checks = emptyMap()), "Engano").errorCode())
        assertEquals(ErrorCodes.INVALID_VISIT_RECORD, correct(coordinator, ids[0], fixed.copy(result = VisitResult.APPROVED), "Engano").errorCode())
        val corrected = correct(coordinator, ids[0], fixed, " Peso trocado com o do nº 02 ").body<VisitResponse>()
        assertEquals(9.8, corrected.extinguishers[0].record.finalWeightKg)
        val correction = corrected.corrections.single()
        assertEquals(listOf(ids[0], "01", "Peso trocado com o do nº 02"), listOf(correction.extinguisherId, correction.extinguisherNumber, correction.reason))
        assertEquals("Ana Mendes", correction.correctedBy.name)
        // Sending the same record again is not another correction
        assertEquals(1, correct(coordinator, ids[0], fixed, "Outra vez").body<VisitResponse>().corrections.size)

        // Validating: the registry follows, with the charge date and the installation's last maintenance
        val validated = validate(coordinator).body<VisitResponse>()
        assertEquals(VisitStatus.VALIDATED, validated.status)
        assertNotNull(validated.validatedAt)
        assertEquals("Ana Mendes", validated.validatedBy?.name)
        assertEquals(today, client.get("/extinguishers/${ids[0]}") { bearerAuth(admin) }.body<ExtinguisherResponse>().lastChargeOn)
        assertEquals(today, client.get("/installations/$forno") { bearerAuth(admin) }.body<InstallationResponse>().lastMaintenanceOn)
        assertEquals(ErrorCodes.VISIT_NOT_SUBMITTED, validate(coordinator).errorCode())
        assertEquals(PlanningVisitStatus.VALIDATED, planningStatus(admin))
        assertEquals(ErrorCodes.VISIT_NOT_SUBMITTED, correct(coordinator, ids[0], fixed.copy(finalWeightKg = 9.9), "Engano").errorCode())
        assertTrue(awaiting(admin).body<VisitListResponse>().items.isEmpty())

        // The next visit shows this one's values as the reference, and forecasts a new extinguisher for the rejected one
        val next = client.get("/installations/$forno/visit-preparation") { bearerAuth(technician) }.body<VisitPreparationResponse>()
        assertEquals(listOf(ids[0]), next.newForecast.map { it.id })
        val second = client.open(technician, forno, preparation.workshops[1].id).body<VisitResponse>()
        val previous = assertNotNull(second.extinguishers[0].previous)
        assertEquals(today, previous.visitDate)
        assertEquals(9.8, previous.finalWeightKg)
        assertEquals(VisitResult.REJECTED, previous.result)

        // The history has the validated visits only: the one open now does not count yet
        suspend fun history(extinguisherId: String) = client.get("/extinguishers/$extinguisherId/history") { bearerAuth(technician) }
            .body<ExtinguisherHistoryResponse>().items
        val validatedOnce = history(ids[0]).single()
        assertEquals(today, validatedOnce.visitDate)
        assertEquals(VisitExtinguisherStatus.REJECTED, validatedOnce.status)
        assertEquals(9.8, validatedOnce.record.finalWeightKg)
        assertEquals("Padaria — Forno", validatedOnce.installation.name)
        assertEquals("Ana Mendes", validatedOnce.technician.name)
        assertEquals(listOf("Peso trocado com o do nº 02"), validatedOnce.corrections.map { it.reason })
        assertEquals(VisitExtinguisherStatus.INACCESSIBLE, history(ids[1]).single().status)
        assertEquals(emptyList(), client.get("/extinguishers/${UUID.randomUUID()}/history") { bearerAuth(technician) }.body<ExtinguisherHistoryResponse>().items)
    }

    @Test
    fun technicianInCharge_hasTheCoordinatorsPermissions() = visitsTest { client ->
        val admin = client.token()
        val technician = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN)
        val inCharge = client.userToken(admin, Role.TECHNICIAN_IN_CHARGE)
        val (forno, _, ids) = client.setUp(admin)
        val workshop = client.get("/installations/$forno/visit-preparation") { bearerAuth(inCharge) }.body<VisitPreparationResponse>().workshops[0].id
        val visit = client.open(technician, forno, workshop).body<VisitResponse>()
        ids.forEach { client.save(technician, visit.id, it, VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)) }
        client.post("/visits/${visit.id}/submit") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))
        }

        assertEquals(1, client.get("/visits?status=submitted") { bearerAuth(inCharge) }.body<VisitListResponse>().items.size)
        assertEquals(HttpStatusCode.OK, client.post("/visits/${visit.id}/validate") { bearerAuth(inCharge) }.status)
        assertEquals(VisitStatus.VALIDATED, client.get("/visits/${visit.id}") { bearerAuth(inCharge) }.body<VisitResponse>().status)
    }

    @Test
    fun technicianInChargeWhoIsAlsoATechnician_doesVisitsAndValidatesThem() = visitsTest { client ->
        val admin = client.token()
        val both = client.userToken(admin, setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN))
        val (forno, _, ids) = client.setUp(admin)
        val workshop = client.get("/installations/$forno/visit-preparation") { bearerAuth(both) }.body<VisitPreparationResponse>().workshops[0].id
        val visit = client.open(both, forno, workshop).body<VisitResponse>()
        ids.forEach { assertEquals(HttpStatusCode.OK, client.save(both, visit.id, it, VisitRecordDto(outcome = QuickOutcome.INACCESSIBLE)).status) }
        val submitted = client.post("/visits/${visit.id}/submit") {
            bearerAuth(both)
            contentType(ContentType.Application.Json)
            setBody(SubmitVisitRequest(VisitSignaturesDto(technician = "M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))
        }
        assertEquals(HttpStatusCode.OK, submitted.status)

        assertEquals(HttpStatusCode.OK, client.post("/visits/${visit.id}/validate") { bearerAuth(both) }.status)
    }

    @Test
    fun submit_withoutTheTechniciansSignature_usesTheirSavedOne() = visitsTest { client ->
        val admin = client.token()
        val technician = client.user(admin, setOf(Role.MAINTENANCE_TECHNICIAN))
        val visitId = client.readyVisit(admin, technician.token)
        val onSite = SubmitVisitRequest(VisitSignaturesDto(customer = "M5 5 L20 20", customerName = "Sofia Silva"))

        // Neither drawn nor saved
        assertEquals(ErrorCodes.MISSING_SIGNATURE, client.submit(technician.token, visitId, onSite).errorCode())

        client.saveSignature(technician.token, "M1 1 L9 9")
        val submitted = client.submit(technician.token, visitId, onSite)
        assertEquals(HttpStatusCode.OK, submitted.status)
        assertEquals("M1 1 L9 9", submitted.body<VisitResponse>().signatures?.technician)
        // The device did not hear back and sends it again, after a new signature was saved
        client.saveSignature(technician.token, "M2 2 L8 8")
        assertEquals(HttpStatusCode.OK, client.submit(technician.token, visitId, onSite).status)
    }

    @Test
    fun submit_aDrawnSignature_winsOverTheSavedOne() = visitsTest { client ->
        val admin = client.token()
        val technician = client.user(admin, setOf(Role.MAINTENANCE_TECHNICIAN))
        client.saveSignature(technician.token, "M1 1 L9 9")
        val visitId = client.readyVisit(admin, technician.token)

        val submitted = client.submit(technician.token, visitId, SubmitVisitRequest(VisitSignaturesDto("M0 0 L10 10", customer = "M5 5 L20 20", customerName = "Sofia Silva")))

        assertEquals("M0 0 L10 10", submitted.body<VisitResponse>().signatures?.technician)
    }

    @Test
    fun submit_checksTheChosenSigners() = visitsTest { client ->
        val admin = client.token()
        val technician = client.user(admin, setOf(Role.MAINTENANCE_TECHNICIAN))
        client.saveSignature(technician.token, "M1 1 L9 9")
        val inCharge = client.user(admin, setOf(Role.TECHNICIAN_IN_CHARGE), "Rita Responsável")
        client.saveSignature(inCharge.token, "M3 3 L7 7")
        val coordinator = client.user(admin, setOf(Role.COORDINATOR_TECHNICIAN), "Carla Coordenadora")
        client.saveSignature(coordinator.token, "M4 4 L6 6")
        val unsigned = client.user(admin, setOf(Role.TECHNICIAN_IN_CHARGE))
        val inactive = client.user(admin, setOf(Role.COORDINATOR_TECHNICIAN), "Gil Inativo")
        client.saveSignature(inactive.token, "M4 4 L6 6")
        client.put("/users/${inactive.id}") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(UpdateUserRequest(inactive.email, "Gil Inativo", active = false, roles = setOf(Role.COORDINATOR_TECHNICIAN)))
        }
        val visitId = client.readyVisit(admin, technician.token)
        val signatures = VisitSignaturesDto(customer = "M5 5 L20 20", customerName = "Sofia Silva")
        suspend fun submit(inChargeId: String?, coordinatorId: String?) =
            client.submit(technician.token, visitId, SubmitVisitRequest(signatures, technicianInChargeId = inChargeId, coordinatorId = coordinatorId))

        listOf(
            unsigned.id to null, // no saved signature
            coordinator.id to null, // not a technician in charge
            null to inCharge.id, // not a coordinator
            null to inactive.id, // no longer active
            UUID.randomUUID().toString() to null, // nobody
            "not-an-id" to null,
            null to "not-an-id",
        ).forEach { (inChargeId, coordinatorId) ->
            assertEquals(ErrorCodes.INVALID_SIGNER, submit(inChargeId, coordinatorId).errorCode(), "$inChargeId / $coordinatorId")
        }
        assertEquals(VisitStatus.IN_PROGRESS, client.get("/visits/$visitId") { bearerAuth(admin) }.body<VisitResponse>().status)

        val submitted = submit(inCharge.id, coordinator.id)
        assertEquals(HttpStatusCode.OK, submitted.status)
        // The visit says who was chosen, so the app can tell a resend of this submission from another
        assertEquals(inCharge.id, submitted.body<VisitResponse>().technicianInChargeId)
        assertEquals(coordinator.id, submitted.body<VisitResponse>().coordinatorId)
        // And who they are, for the coordinator reviewing the visit before validating it
        val read = client.get("/visits/$visitId") { bearerAuth(admin) }.body<VisitResponse>()
        assertEquals(VisitSignerDto(inCharge.id, "Rita Responsável", "M3 3 L7 7"), read.technicianInCharge)
        assertEquals(VisitSignerDto(coordinator.id, "Carla Coordenadora", "M4 4 L6 6"), read.coordinator)
        // A resend of the same submission is accepted; one choosing someone else is not
        assertEquals(HttpStatusCode.OK, submit(inCharge.id, coordinator.id).status)
        assertEquals(ErrorCodes.VISIT_NOT_IN_PROGRESS, submit(inCharge.id, null).errorCode())
    }

    @Test
    fun visit_extinguishersAddedOnSite_replacementsAndOtherInstallations() = visitsTest { client ->
        val admin = client.token()
        val technician = client.userToken(admin, Role.MAINTENANCE_TECHNICIAN)
        val (forno, _, ids) = client.setUp(admin)
        val workshop = client.get("/installations/$forno/visit-preparation") { bearerAuth(technician) }.body<VisitPreparationResponse>().workshops[0].id
        val visit = client.open(technician, forno, workshop).body<VisitResponse>()
        suspend fun add(request: ExtinguisherRequest) = client.post("/visits/${visit.id}/extinguishers") {
            bearerAuth(technician)
            contentType(ContentType.Application.Json)
            setBody(request)
        }

        // Technicians register extinguishers on site, unlike in the registry
        val added = add(ExtinguisherRequest(number = "13", agent = ExtinguisherAgent.CO2, capacity = 5.0, capacityUnit = CapacityUnit.KG, floor = "0"))
        assertEquals(HttpStatusCode.OK, added.status)
        val newOne = added.body<VisitResponse>().extinguishers.last()
        assertEquals("13", newOne.number)
        assertTrue(newOne.addedOnSite)

        // A serial number registered in another installation offers to move that extinguisher here
        val elsewhere = add(ExtinguisherRequest(number = "14", serialNumber = "sn-9", agent = ExtinguisherAgent.POWDER_ABC))
        assertEquals(HttpStatusCode.Conflict, elsewhere.status)
        val found = elsewhere.body<ExtinguisherElsewhereResponse>()
        assertEquals(ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION, found.code)
        assertEquals("Armazém", found.installationName)
        val moved = client.post("/visits/${visit.id}/extinguishers/${found.extinguisherId}/move") { bearerAuth(technician) }.body<VisitResponse>()
        assertEquals("09", moved.extinguishers.last().number)

        // Replacing links both in the registry, and is final
        val replaced = client.save(technician, visit.id, ids[1], VisitRecordDto(outcome = QuickOutcome.REPLACED, replacedById = newOne.id))
        assertEquals(VisitExtinguisherStatus.REPLACED, replaced.body<VisitResponse>().extinguishers[1].status)
        assertEquals(ExtinguisherStatus.REPLACED, client.get("/extinguishers/${ids[1]}") { bearerAuth(admin) }.body<ExtinguisherResponse>().status)
        assertEquals(ErrorCodes.INVALID_VISIT_RECORD, client.save(technician, visit.id, ids[1], VisitRecordDto()).errorCode())
        assertEquals(
            ErrorCodes.INVALID_REPLACEMENT,
            client.save(technician, visit.id, ids[0], VisitRecordDto(outcome = QuickOutcome.REPLACED, replacedById = UUID.randomUUID().toString())).errorCode(),
        )

        // The office reads visits but does not carry them out
        val office = client.userToken(admin, Role.ADMINISTRATIVE)
        assertEquals(HttpStatusCode.OK, client.get("/visits/${visit.id}") { bearerAuth(office) }.status)
        assertEquals(HttpStatusCode.Forbidden, client.save(office, visit.id, ids[0], VisitRecordDto(pressureBar = 1.0)).status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
