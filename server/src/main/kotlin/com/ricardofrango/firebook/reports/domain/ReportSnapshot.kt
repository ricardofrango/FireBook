package com.ricardofrango.firebook.reports.domain

import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.domain.VisitDetails
import com.ricardofrango.firebook.visits.domain.VisitRecord
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Everything printed on a report, as display-ready text, so drawing it never reads the clock or the database and the
 * same snapshot always gives the same document. Missing values are empty strings.
 */
@Serializable
data class ReportSnapshot(
    val number: String,
    val official: Boolean,
    /** ISO instant. */
    val issuedAt: String,
    val issueDate: String,
    val visitDate: String,
    val company: CompanySnapshot,
    /** Kept under its first name, so reports issued before the technician in charge was chosen still read. */
    @SerialName("technicalLead")
    val technicianInCharge: TechnicianInChargeSnapshot,
    val customer: CustomerSnapshot,
    val site: SiteSnapshot,
    val workshop: String,
    val rows: List<ReportRow>,
    val generalObservations: String,
    val signatures: SignaturesSnapshot,
    val templateCode: String,
)

@Serializable
data class CompanySnapshot(
    val name: String,
    val nif: String,
    val headOffice: String,
    val headOfficePhone: String,
    val branch: String,
    val branchPhone: String,
    val anepc: String,
    val standard: String,
)

/**
 * Who signs the Termo. [signature] is SVG path data (600×200 box). Reports issued before the technician in charge was
 * chosen have the configured technical lead's name and NIF and no signature.
 */
@Serializable
data class TechnicianInChargeSnapshot(
    val name: String,
    val nif: String,
    val signature: String = "",
)

@Serializable
data class CustomerSnapshot(val name: String, val nif: String, val number: String)

@Serializable
data class SiteSnapshot(val name: String, val address: String)

/**
 * Signatures are SVG path data (`M`/`L`); the coordinator's is optional: the chosen coordinator's saved one, or the one
 * signed on site before the coordinator was chosen.
 */
@Serializable
data class SignaturesSnapshot(
    val technician: String,
    val technicianName: String,
    val coordinator: String?,
    val coordinatorName: String?,
    val customer: String,
    val customerName: String,
)

/** One extinguisher: a cell per column of the template, in its order, then the two lines under the row. */
@Serializable
data class ReportRow(
    val identification: String,
    val registry: String,
    val manufacturedOn: String,
    val serial: String,
    val brand: String,
    val type: String,
    val capacity: String,
    val lastHydraulicTest: String,
    val lastCharge: String,
    val powderBatch: String,
    val status: String,
    val pressure: String,
    val cv: String,
    val md: String,
    val pq: String,
    val vm: String,
    val tp: String,
    val su: String,
    val `if`: String,
    val ba: String,
    val es: String,
    val se: String,
    val tc: String,
    val ce: String,
    val me: String,
    val finalWeight: String,
    val replacedParts: String,
    val operation: String,
    /** `APV`, `REJ`, or the code of the quick outcome. */
    val result: String,
    val location: String,
    val observation: String,
)

private val LISBON = ZoneId.of("Europe/Lisbon")
private val DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")

/**
 * Reads stored snapshots. Unknown keys are skipped: reports issued before a field was removed (the technical lead's
 * `signatureSha256`) still read.
 */
val ReportSnapshotJson = Json { ignoreUnknownKeys = true }

/**
 * Freezes the report of a validated visit. [technicianInCharge] and [coordinator] are the users chosen at submission,
 * as they are now; null if none was chosen (or they no longer exist), which leaves their line blank, or for the
 * coordinator falls back to the signature made on site by older visits.
 */
fun reportSnapshot(
    details: VisitDetails,
    number: ReportNumber,
    official: Boolean,
    issuedAt: Instant,
    technicianName: String,
    technicianInCharge: User?,
    coordinator: User?,
): ReportSnapshot {
    val installation = details.installation.installation
    val customer = details.installation.customer
    val signed = details.visit.signatures
    val chosenCoordinator = details.visit.coordinatorId != null
    return ReportSnapshot(
        number = number.display,
        official = official,
        issuedAt = issuedAt.toString(),
        issueDate = issuedAt.atZone(LISBON).toLocalDate().display(),
        visitDate = details.visit.visitDate.display(),
        company = CompanySnapshot(
            CompanyProfile.NAME, CompanyProfile.NIF, CompanyProfile.HEAD_OFFICE, CompanyProfile.HEAD_OFFICE_PHONE,
            CompanyProfile.BRANCH, CompanyProfile.BRANCH_PHONE, CompanyProfile.ANEPC, CompanyProfile.STANDARD,
        ),
        technicianInCharge = TechnicianInChargeSnapshot(
            name = technicianInCharge?.name.orEmpty(),
            nif = technicianInCharge?.nif.orEmpty(),
            signature = technicianInCharge?.signature.orEmpty(),
        ),
        customer = CustomerSnapshot(customer.name, customer.taxNumber.orEmpty(), customer.number),
        site = SiteSnapshot(installation.name, installation.address.display()),
        workshop = when (details.workshop.kind) {
            WorkshopKind.FIXED -> details.workshop.address.orEmpty()
            WorkshopKind.MOBILE -> "Oficina móvel ${details.workshop.licensePlate.orEmpty()}".trim()
        },
        rows = details.extinguishers.map { (row, extinguisher) -> reportRow(row.record, extinguisher) },
        // The visit has no general remarks yet
        generalObservations = "",
        signatures = SignaturesSnapshot(
            technician = signed?.technician.orEmpty(),
            technicianName = technicianName,
            coordinator = if (chosenCoordinator) coordinator?.signature else signed?.coordinator,
            coordinatorName = if (chosenCoordinator) coordinator?.name else signed?.coordinator?.let { signed.coordinatorName },
            customer = signed?.customer.orEmpty(),
            customerName = signed?.customerName.orEmpty(),
        ),
        templateCode = CompanyProfile.TEMPLATE_CODE,
    )
}

/** `RIME_<number><customer number>_<issue date>.pdf`, for example `RIME_PROV2026-0001_1042_2026-12-18.pdf`. */
fun ReportSnapshot.fileName(): String {
    val numberPart = number.replace(" ", "").replace('/', '-')
    val date = Instant.parse(issuedAt).atZone(LISBON).toLocalDate().format(FILE_DATE)
    // The customer number is typed by people; only letters, digits and hyphens are safe in a file name and a bucket key
    val customerPart = customer.number.replace(Regex("[^A-Za-z0-9-]"), "-")
    return "RIME_${numberPart}_${customerPart}_$date.pdf"
}

private fun reportRow(record: VisitRecord, e: Extinguisher) = ReportRow(
    identification = e.number,
    registry = e.registryNumber.orEmpty(),
    manufacturedOn = e.manufacturedOn.display(),
    serial = e.serialNumber.orEmpty(),
    brand = e.brand.orEmpty(),
    type = e.typeLabel(),
    capacity = e.capacity?.let { measure(it) + if (e.capacityUnit == CapacityUnit.LITRES) " L" else "" }.orEmpty(),
    lastHydraulicTest = (record.lastHydraulicTestOn ?: e.lastHydraulicTestOn).display(),
    lastCharge = (record.lastChargeOn ?: e.lastChargeOn).display(),
    powderBatch = record.powderBatch.orEmpty(),
    status = e.status.label(),
    pressure = record.pressureBar?.let(::measure).orEmpty(),
    cv = record.check(CheckCode.CV), md = record.check(CheckCode.MD), pq = record.check(CheckCode.PQ), vm = record.check(CheckCode.VM),
    tp = record.check(CheckCode.TP), su = record.check(CheckCode.SU), `if` = record.check(CheckCode.IF), ba = record.check(CheckCode.BA),
    es = record.check(CheckCode.ES), se = record.check(CheckCode.SE), tc = record.check(CheckCode.TC), ce = record.check(CheckCode.CE),
    me = record.check(CheckCode.ME),
    finalWeight = record.finalWeightKg?.let(::measure).orEmpty(),
    replacedParts = record.replacedParts.orEmpty(),
    operation = VisitOperation.entries.filter { it in record.operations }.joinToString(", ") { it.label() },
    result = when {
        record.result == VisitResult.APPROVED -> "APV"
        record.result == VisitResult.REJECTED -> "REJ"
        else -> record.outcome?.code().orEmpty()
    },
    location = listOfNotNull(e.building, e.block, e.floor, e.zone, e.locationDetail).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "),
    observation = record.observations.orEmpty(),
)

private fun VisitRecord.check(code: CheckCode) = when (checks[code]) {
    CheckValue.YES -> "S"
    CheckValue.NO -> "N"
    CheckValue.NOT_APPLICABLE -> "N/A"
    null -> ""
}

/** Comma decimal with at least one decimal digit: `6,0`, `9,75`. */
private fun measure(value: Double): String {
    val decimal = BigDecimal.valueOf(value).stripTrailingZeros().let { if (it.scale() < 1) it.setScale(1) else it }
    return decimal.toPlainString().replace('.', ',')
}

private fun LocalDate?.display() = this?.format(DISPLAY_DATE).orEmpty()

private fun Address.display(): String {
    val town = listOfNotNull(postalCode, city).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
    return listOfNotNull(street?.trim(), town).filter { it.isNotEmpty() }.joinToString(", ")
}

private fun Extinguisher.typeLabel() = when (agent) {
    ExtinguisherAgent.POWDER_ABC -> "Pó ABC"
    ExtinguisherAgent.POWDER_BC -> "Pó BC"
    ExtinguisherAgent.CO2 -> "CO2"
    ExtinguisherAgent.WATER -> "Água"
    ExtinguisherAgent.WATER_ADDITIVE -> "Água com aditivo"
    ExtinguisherAgent.FOAM -> "Espuma"
    ExtinguisherAgent.OTHER -> agentDescription?.takeIf { it.isNotBlank() } ?: "Outro"
}

private fun RegistryStatus.label() = when (this) {
    RegistryStatus.ACTIVE -> "Ativo"
    RegistryStatus.REMOVED -> "Retirado"
    RegistryStatus.REPLACED -> "Substituído"
    RegistryStatus.SCRAPPED -> "Abatido"
}

private fun VisitOperation.label() = when (this) {
    VisitOperation.ANNUAL_MAINTENANCE -> "Manutenção anual"
    VisitOperation.CHARGE -> "Carga"
    VisitOperation.HYDRAULIC_TEST -> "Prova hidráulica"
    VisitOperation.PARTS_REPLACED -> "Substituição de peças"
    VisitOperation.RECHARGE -> "Recarga"
    VisitOperation.OTHER -> "Outra"
}

/** The short code in the result cell for an extinguisher accounted for without verifying it; the legend explains them. */
private fun QuickOutcome.code() = when (this) {
    QuickOutcome.NOT_FOUND -> "NE"
    QuickOutcome.INACCESSIBLE -> "IN"
    QuickOutcome.REMOVED_TO_WORKSHOP -> "RO"
    QuickOutcome.REPLACED -> "SB"
}
