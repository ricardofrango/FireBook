package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitDetails
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.visits.domain.Workshop
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportSnapshotTest {
    private val issuedAt = Instant.parse("2026-12-18T23:30:00Z")
    private val number = ReportNumber("PROV", 2026, 1, "PROV 2026/0001")
    private val inCharge = User(UUID.randomUUID(), "r@x.pt", "Maria Responsável", Role.TECHNICIAN_IN_CHARGE, true, "h", nif = "123456789", signature = "M3 3L9 9")
    private val coordinator = User(UUID.randomUUID(), "c@x.pt", "Carlos Coordenador", Role.COORDINATOR_TECHNICIAN, true, "h", signature = "M4 4L8 8")
    private val audit = AuditInfo(Instant.EPOCH, UUID.randomUUID(), Instant.EPOCH, UUID.randomUUID())

    private val fullRecord = VisitRecord(
        pressureBar = 12.0,
        finalWeightKg = 9.75,
        powderBatch = "L-77",
        lastHydraulicTestOn = LocalDate.of(2020, 3, 4),
        lastChargeOn = LocalDate.of(2026, 12, 18),
        checks = CheckCode.entries.associateWith { CheckValue.YES } + (CheckCode.SE to CheckValue.NOT_APPLICABLE) + (CheckCode.TP to CheckValue.NO),
        operations = setOf(VisitOperation.ANNUAL_MAINTENANCE, VisitOperation.CHARGE),
        replacedParts = "Válvula",
        observations = "Sem pressão",
        result = VisitResult.APPROVED,
    )

    private fun extinguisher(number: String = "7", registry: String? = "C-9", serial: String? = "SN-1", batchless: Boolean = false) = Extinguisher(
        id = UUID.randomUUID(), installationId = UUID.randomUUID(), number = number, registryNumber = registry, serialNumber = serial,
        brand = "Marca", agent = ExtinguisherAgent.POWDER_ABC, agentDescription = null, capacity = 6.0, capacityUnit = CapacityUnit.KG,
        pressureBar = null, tareKg = null, nominalChargeKg = null, expectedWeightKg = null,
        manufacturedOn = LocalDate.of(2018, 5, 1), inServiceOn = null, lastHydraulicTestOn = null, lastChargeOn = null,
        building = "Edifício A", block = null, floor = "1", zone = "Entrada", locationDetail = if (batchless) null else "junto à porta", notes = null,
        status = RegistryStatus.ACTIVE, replacesId = null, replacedById = null, audit = audit,
    )

    private fun details(
        rows: List<Pair<VisitRecord, Extinguisher>> = listOf(fullRecord to extinguisher()),
        taxNumber: String? = "500100200",
        workshop: Workshop = Workshop(UUID.randomUUID(), WorkshopKind.FIXED, "Castelo Branco", "Quinta Dr. Beirão, 6000-140 Castelo Branco", null),
        signatures: VisitSignatures? = VisitSignatures("M0 0L10 10", "M1 1L5 5", "Carla Coordenadora", "M2 2L6 6", "Cliente Silva"),
        address: Address = Address("Rua A, 1", "6000-001", "Castelo Branco"),
        coordinatorId: UUID? = null,
    ): VisitDetails {
        val customer = Customer(
            UUID.randomUUID(), "1042", "Cliente SA", taxNumber, Address(), MainContact(), emptyList(), CustomerStatus.ACTIVE, null, false, false, audit,
        )
        val installation = Installation(
            UUID.randomUUID(), customer.id, "Escola", address, null, null, null, null, null, null, null, null, null,
            MaintenancePeriodicity.ANNUAL, null, null, InstallationStatus.ACTIVE, null, audit,
        )
        val visit = Visit(
            UUID.randomUUID(), installation.id, VisitStatus.SUBMITTED, workshop.id, UUID.randomUUID(), Instant.EPOCH, LocalDate.of(2026, 12, 17),
            true, signatures = signatures, coordinatorId = coordinatorId, updatedAt = Instant.EPOCH, updatedBy = UUID.randomUUID(),
        )
        val extinguishers = rows.mapIndexed { i, (record, e) -> VisitExtinguisher(visit.id, e.id, i, false, emptySet(), record) to e }
        return VisitDetails(visit, InstallationDetails(installation, customer), workshop, extinguishers, emptyMap(), emptyList())
    }

    private fun snapshot(details: VisitDetails, technicianInCharge: User? = inCharge, coordinator: User? = null) =
        reportSnapshot(details, number, official = false, issuedAt = issuedAt, technicianName = "Tiago Técnico", technicianInCharge = technicianInCharge, coordinator = coordinator)

    @Test
    fun snapshot_hasEveryColumn_inTemplateOrder() {
        val s = snapshot(details())
        assertEquals(
            ReportRow(
                identification = "7", registry = "C-9", manufacturedOn = "01/05/2018", serial = "SN-1", brand = "Marca", type = "Pó ABC",
                capacity = "6,0", lastHydraulicTest = "04/03/2020", lastCharge = "18/12/2026", powderBatch = "L-77", status = "Ativo",
                pressure = "12,0", cv = "S", md = "S", pq = "S", vm = "S", tp = "N", su = "S", `if` = "S", ba = "S", es = "S", se = "N/A",
                tc = "S", ce = "S", me = "S", finalWeight = "9,75", replacedParts = "Válvula", operation = "Manutenção anual, Carga",
                result = "APV", location = "Edifício A, 1, Entrada, junto à porta", observation = "Sem pressão",
            ),
            s.rows.single(),
        )
        assertEquals("PROV 2026/0001", s.number)
        assertFalse(s.official)
        assertEquals("2026-12-18T23:30:00Z", s.issuedAt)
        assertEquals("18/12/2026", s.issueDate)
        assertEquals("17/12/2026", s.visitDate)
        assertEquals("1042", s.customer.number)
        assertEquals("Cliente SA", s.customer.name)
        assertEquals("Rua A, 1, 6000-001 Castelo Branco", s.site.address)
        assertEquals("Quinta Dr. Beirão, 6000-140 Castelo Branco", s.workshop)
        assertEquals(TechnicianInChargeSnapshot("Maria Responsável", "123456789", "M3 3L9 9"), s.technicianInCharge)
        assertEquals(CompanyProfile.NAME, s.company.name)
        assertEquals("519 150 112", s.company.nif)
        assertEquals(CompanyProfile.TEMPLATE_CODE, s.templateCode)
        assertEquals(SignaturesSnapshot("M0 0L10 10", "Tiago Técnico", "M1 1L5 5", "Carla Coordenadora", "M2 2L6 6", "Cliente Silva"), s.signatures)
    }

    @Test
    fun snapshot_issueDate_isLisbonDate() {
        // 23:30 UTC in summer is already the next day in Lisbon
        val s = reportSnapshot(details(), number, true, Instant.parse("2026-07-01T23:30:00Z"), "T", null, null)
        assertEquals("02/07/2026", s.issueDate)
    }

    @Test
    fun snapshot_blankCells_forMissingValues() {
        val bare = extinguisher(registry = null, serial = null, batchless = true).copy(brand = null, capacity = null, manufacturedOn = null, building = null, floor = null, zone = null)
        val record = VisitRecord(result = VisitResult.REJECTED)
        val s = snapshot(
            details(rows = listOf(record to bare), taxNumber = null, address = Address()),
            technicianInCharge = null,
        )
        val row = s.rows.single()
        assertEquals("", row.registry)
        assertEquals("", row.serial)
        assertEquals("", row.brand)
        assertEquals("", row.capacity)
        assertEquals("", row.manufacturedOn)
        assertEquals("", row.powderBatch)
        assertEquals("", row.pressure)
        assertEquals("", row.finalWeight)
        assertEquals("", row.lastHydraulicTest)
        assertEquals("", row.cv)
        assertEquals("", row.location)
        assertEquals("", row.observation)
        assertEquals("", row.operation)
        assertEquals("REJ", row.result)
        assertEquals("", s.customer.nif)
        assertEquals("", s.site.address)
        assertEquals(TechnicianInChargeSnapshot("", "", ""), s.technicianInCharge)
        assertFalse(Json.encodeToString(ReportSnapshot.serializer(), s).contains("null"))
    }

    @Test
    fun snapshot_quickOutcome_inResultCell() {
        val record = VisitRecord(outcome = QuickOutcome.REMOVED_TO_WORKSHOP)
        val s = snapshot(details(rows = listOf(record to extinguisher())))
        assertEquals("RO", s.rows.single().result)
    }

    @Test
    fun snapshot_mobileWorkshop_showsLicensePlate() {
        val s = snapshot(details(workshop = Workshop(UUID.randomUUID(), WorkshopKind.MOBILE, "Carrinha", null, "70-LA-05")))
        assertEquals("Oficina móvel 70-LA-05", s.workshop)
    }

    @Test
    fun snapshot_withoutCoordinator_hasNullCoordinator() {
        val s = snapshot(details(signatures = VisitSignatures("M0 0L10 10", null, null, "M2 2L6 6", "Cliente Silva")))
        assertNull(s.signatures.coordinator)
        assertNull(s.signatures.coordinatorName)
    }

    @Test
    fun snapshot_coordinatorSignatureWithoutTypedName_hasNoName() {
        val s = snapshot(details(signatures = VisitSignatures("M0 0L10 10", "M1 1L5 5", null, "M2 2L6 6", "Cliente Silva")))
        assertEquals("M1 1L5 5", s.signatures.coordinator)
        assertNull(s.signatures.coordinatorName)
    }

    @Test
    fun snapshot_chosenCoordinator_replacesTheOnSiteSignature() {
        val s = snapshot(details(coordinatorId = coordinator.id), coordinator = coordinator)
        assertEquals("M4 4L8 8", s.signatures.coordinator)
        assertEquals("Carlos Coordenador", s.signatures.coordinatorName)
    }

    @Test
    fun snapshot_chosenCoordinatorGone_leavesTheLineBlank() {
        val s = snapshot(details(coordinatorId = UUID.randomUUID()), coordinator = null)
        assertNull(s.signatures.coordinator)
        assertNull(s.signatures.coordinatorName)
    }

    @Test
    fun snapshot_chosenSignerWithoutSignatureNow_keepsTheirNameOnly() {
        val s = snapshot(details(), technicianInCharge = inCharge.copy(signature = null, active = false))
        assertEquals(TechnicianInChargeSnapshot("Maria Responsável", "123456789", ""), s.technicianInCharge)
    }

    @Test
    fun olderSnapshots_withTheTechnicalLeadsHash_stillDecode() {
        val s = snapshot(details(), technicianInCharge = null).copy(technicianInCharge = TechnicianInChargeSnapshot("Rui Lopes", "123456789"))
        val old = Json.encodeToString(ReportSnapshot.serializer(), s)
            .replace("\"technicalLead\":{\"name\":\"Rui Lopes\",\"nif\":\"123456789\"}", "\"technicalLead\":{\"name\":\"Rui Lopes\",\"nif\":\"123456789\",\"signatureSha256\":\"abc\"}")
        assertTrue(old.contains("signatureSha256"))
        assertEquals(TechnicianInChargeSnapshot("Rui Lopes", "123456789", ""), ReportSnapshotJson.decodeFromString(ReportSnapshot.serializer(), old).technicianInCharge)
    }

    @Test
    fun snapshot_roundTripsThroughJson() {
        val s = snapshot(details())
        val decoded = Json.decodeFromString(ReportSnapshot.serializer(), Json.encodeToString(ReportSnapshot.serializer(), s))
        assertEquals(s, decoded)
        assertTrue(decoded.rows.isNotEmpty())
    }

    @Test
    fun fileName_followsTheRimePattern() {
        assertEquals("RIME_PROV2026-0001_1042_2026-12-18.pdf", snapshot(details()).fileName())
        val plain = reportSnapshot(details(), ReportNumber("PROV", 0, 1, "PROV 0001"), false, issuedAt, "T", null, null)
        assertEquals("RIME_PROV0001_1042_2026-12-18.pdf", plain.fileName())
    }

    @Test
    fun fileName_replacesUnsafeCharactersInTheCustomerNumber() {
        val s = snapshot(details())
        val unsafe = s.copy(customer = s.customer.copy(number = "10/42 a\\b.ç"))
        assertEquals("RIME_PROV2026-0001_10-42-a-b--_2026-12-18.pdf", unsafe.fileName())
    }
}
