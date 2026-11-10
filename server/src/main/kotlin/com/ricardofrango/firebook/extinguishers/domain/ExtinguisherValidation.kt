package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Why an extinguisher form or registry change was refused. Each value maps to an API error code. */
enum class ExtinguisherError {
    INVALID_NUMBER,
    NUMBER_IN_USE,
    SERIAL_NUMBER_IN_USE,
    MISSING_AGENT_DESCRIPTION,
    INVALID_MEASURE,
    INVALID_DATE,
    DATE_BEFORE_MANUFACTURE,
    TEXT_TOO_LONG,
    MISSING_REASON,
    INVALID_STATUS_CHANGE,
    INVALID_REPLACEMENT,
    INVALID_DESTINATION,
}

/** What the office types for an extinguisher, before checks. Dates are ISO strings ("2026-11-10") as received. */
data class ExtinguisherInput(
    val number: String,
    val registryNumber: String?,
    val serialNumber: String?,
    val brand: String?,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val pressureBar: Double?,
    val tareKg: Double?,
    val nominalChargeKg: Double?,
    val expectedWeightKg: Double?,
    val manufacturedOn: String?,
    val inServiceOn: String?,
    val lastHydraulicTestOn: String?,
    val lastChargeOn: String?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val notes: String?,
)

/** The checked values of an [ExtinguisherInput]. */
internal data class ExtinguisherFields(
    val number: String,
    val registryNumber: String?,
    val serialNumber: String?,
    val brand: String?,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val pressureBar: Double?,
    val tareKg: Double?,
    val nominalChargeKg: Double?,
    val expectedWeightKg: Double?,
    val manufacturedOn: LocalDate?,
    val inServiceOn: LocalDate?,
    val lastHydraulicTestOn: LocalDate?,
    val lastChargeOn: LocalDate?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val notes: String?,
)

internal class InvalidExtinguisher(val error: ExtinguisherError) : Exception(error.name)

private const val MAX_NUMBER_LENGTH = 20
private const val MAX_FIELD_LENGTH = 200
private const val MAX_NOTES_LENGTH = 4000
private const val MAX_WEIGHT = 1000.0
private const val MAX_PRESSURE_BAR = 500.0

private fun String?.clean(max: Int = MAX_FIELD_LENGTH): String? {
    val trimmed = this?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (trimmed.length > max) throw InvalidExtinguisher(ExtinguisherError.TEXT_TOO_LONG)
    return trimmed
}

private fun Double?.measure(max: Double): Double? {
    if (this == null) return null
    if (isNaN() || this <= 0.0 || this > max) throw InvalidExtinguisher(ExtinguisherError.INVALID_MEASURE)
    return this
}

private fun String?.date(today: LocalDate): LocalDate? {
    val text = this?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val date = try {
        LocalDate.parse(text)
    } catch (e: DateTimeParseException) {
        throw InvalidExtinguisher(ExtinguisherError.INVALID_DATE)
    }
    // Registry dates are past events (REQUIREMENTS section 13)
    if (date.isAfter(today)) throw InvalidExtinguisher(ExtinguisherError.INVALID_DATE)
    return date
}

/** Checks [this] like REQUIREMENTS sections 4.4 and 13 say; throws [InvalidExtinguisher]. */
internal fun ExtinguisherInput.validated(today: LocalDate): ExtinguisherFields {
    val number = number.clean(MAX_NUMBER_LENGTH) ?: throw InvalidExtinguisher(ExtinguisherError.INVALID_NUMBER)
    val description = if (agent == ExtinguisherAgent.OTHER) {
        agentDescription.clean() ?: throw InvalidExtinguisher(ExtinguisherError.MISSING_AGENT_DESCRIPTION)
    } else {
        null
    }
    if ((capacity == null) != (capacityUnit == null)) throw InvalidExtinguisher(ExtinguisherError.INVALID_MEASURE)
    val manufactured = manufacturedOn.date(today)
    val lastHydraulicTest = lastHydraulicTestOn.date(today)
    val lastCharge = lastChargeOn.date(today)
    if (manufactured != null && listOfNotNull(lastHydraulicTest, lastCharge).any { it.isBefore(manufactured) }) {
        throw InvalidExtinguisher(ExtinguisherError.DATE_BEFORE_MANUFACTURE)
    }
    return ExtinguisherFields(
        number = number,
        registryNumber = registryNumber.clean(),
        serialNumber = serialNumber.clean(),
        brand = brand.clean(),
        agent = agent,
        agentDescription = description,
        capacity = capacity.measure(MAX_WEIGHT),
        capacityUnit = capacityUnit,
        pressureBar = pressureBar.measure(MAX_PRESSURE_BAR),
        tareKg = tareKg.measure(MAX_WEIGHT),
        nominalChargeKg = nominalChargeKg.measure(MAX_WEIGHT),
        expectedWeightKg = expectedWeightKg.measure(MAX_WEIGHT),
        manufacturedOn = manufactured,
        inServiceOn = inServiceOn.date(today),
        lastHydraulicTestOn = lastHydraulicTest,
        lastChargeOn = lastCharge,
        building = building.clean(),
        block = block.clean(),
        floor = floor.clean(),
        zone = zone.clean(),
        locationDetail = locationDetail.clean(),
        notes = notes.clean(MAX_NOTES_LENGTH),
    )
}

internal fun String?.cleanReason(): String? = this?.trim()?.takeIf { it.isNotEmpty() }?.also {
    if (it.length > MAX_NOTES_LENGTH) throw InvalidExtinguisher(ExtinguisherError.TEXT_TOO_LONG)
}
