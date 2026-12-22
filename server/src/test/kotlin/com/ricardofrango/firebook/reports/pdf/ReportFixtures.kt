package com.ricardofrango.firebook.reports.pdf

import com.ricardofrango.firebook.reports.domain.CompanyProfile
import com.ricardofrango.firebook.reports.domain.CompanySnapshot
import com.ricardofrango.firebook.reports.domain.CustomerSnapshot
import com.ricardofrango.firebook.reports.domain.ReportRow
import com.ricardofrango.firebook.reports.domain.ReportSnapshot
import com.ricardofrango.firebook.reports.domain.SignaturesSnapshot
import com.ricardofrango.firebook.reports.domain.SiteSnapshot
import com.ricardofrango.firebook.reports.domain.TechnicianInChargeSnapshot

/** A signature-like zigzag in the 600×200 box. */
const val SAMPLE_SIGNATURE = "M40 150 L90 60 L130 140 L180 50 L230 150 L280 70 M300 120 L420 110 L560 90"

const val LONG_OBSERVATION =
    "Extintor encontrado fora do suporte, no chão junto à porta de emergência do corredor norte; o selo estava partido " +
        "e o manómetro indicava pressão abaixo do mínimo. Foi recolocado no suporte, recarregado e selado de novo. " +
        "Recomenda-se ao cliente rever a sinalização e a fixação do suporte, que está solto da parede. Fim."

fun sampleRow(index: Int): ReportRow {
    val quick = listOf("NE", "IN", "RO", "SB")
    val result = when (index % 7) {
        3 -> quick[(index / 7) % quick.size]
        5 -> "REJ"
        else -> "APV"
    }
    val checked = result == "APV" || result == "REJ"
    fun check(code: Int) = if (!checked) "" else when ((index + code) % 9) {
        0 -> "N"
        1 -> "N/A"
        else -> "S"
    }
    return ReportRow(
        identification = "${index + 1}",
        registry = if (index % 4 == 1) "" else "C-${1000 + index}",
        manufacturedOn = "0${1 + index % 9}/03/2019",
        serial = "SN-${20190000 + index * 37}",
        brand = listOf("Eurofeu", "Extinmed", "Sicli", "Cofém").let { it[index % it.size] },
        type = listOf("Pó ABC", "CO2", "Água com aditivo", "Espuma").let { it[index % it.size] },
        capacity = if (index % 3 == 2) "6,0 L" else "6,0",
        lastHydraulicTest = if (index % 5 == 4) "" else "12/05/2021",
        lastCharge = "18/12/2026",
        powderBatch = if (index % 4 == 0) "L-2026-${index}A" else "",
        status = "Ativo",
        pressure = if (checked) "14,0" else "",
        cv = check(0), md = check(1), pq = check(2), vm = check(3), tp = check(4), su = check(5), `if` = check(6),
        ba = check(7), es = check(8), se = check(9), tc = check(10), ce = check(11), me = check(12),
        finalWeight = if (checked) "9,75" else "",
        replacedParts = if (index % 3 == 0) "Cavilha, selo, mangueira e difusor" else "",
        operation = if (checked) "Manutenção anual, Carga" else "",
        result = result,
        location = "Edifício A, Bloco 2, Piso ${index % 4}, Corredor norte junto à escada",
        observation = when (index % 6) {
            0 -> LONG_OBSERVATION
            2 -> "Sem observações."
            else -> ""
        },
    )
}

fun sampleSnapshot(rows: Int = 12, official: Boolean = false, coordinator: Boolean = true) = ReportSnapshot(
    number = if (official) "AL24 2026/0042" else "PROV 2026/0001",
    official = official,
    issuedAt = "2026-12-18T15:30:00Z",
    issueDate = "18/12/2026",
    visitDate = "17/12/2026",
    company = CompanySnapshot(
        CompanyProfile.NAME, CompanyProfile.NIF, CompanyProfile.HEAD_OFFICE, CompanyProfile.HEAD_OFFICE_PHONE,
        CompanyProfile.BRANCH, CompanyProfile.BRANCH_PHONE, CompanyProfile.ANEPC, CompanyProfile.STANDARD,
    ),
    technicianInCharge = TechnicianInChargeSnapshot("Maria Responsável", "123456789", SAMPLE_SIGNATURE),
    customer = CustomerSnapshot("Condomínio Edifício Conceição", "501234567", "1042"),
    site = SiteSnapshot("Edifício Conceição", "Rua da Conceição, nº 3 — 2.º, 6000-140 Castelo Branco"),
    workshop = "Oficina móvel 12-AB-34",
    rows = (0 until rows).map(::sampleRow),
    generalObservations = "",
    signatures = SignaturesSnapshot(
        technician = SAMPLE_SIGNATURE,
        technicianName = "João Técnico",
        coordinator = if (coordinator) SAMPLE_SIGNATURE else null,
        coordinatorName = if (coordinator) "Carla Coordenadora" else null,
        customer = SAMPLE_SIGNATURE,
        customerName = "Ana Cliente",
    ),
    templateCode = CompanyProfile.TEMPLATE_CODE,
)
