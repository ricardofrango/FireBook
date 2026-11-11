package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import java.util.UUID

// In-memory test double for extinguishers. The Postgres repository has its own tests.

class InMemoryExtinguisherRepository : ExtinguisherRepository {
    val extinguishers = mutableMapOf<UUID, Extinguisher>()
    val events = mutableListOf<ExtinguisherEvent>()

    override fun findById(id: UUID) = extinguishers[id]
    override fun findActive() = extinguishers.values.filter { it.status == RegistryStatus.ACTIVE }
    override fun findByInstallation(installationId: UUID) =
        extinguishers.values.filter { it.installationId == installationId }.sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }

    override fun findTransferredOut(installationId: UUID) = events
        .filter { it.type == ExtinguisherEventType.TRANSFERRED && it.fromInstallationId == installationId }
        .groupBy { it.extinguisherId }
        .mapNotNull { (id, transfers) ->
            extinguishers[id]?.takeIf { it.installationId != installationId }?.let { it to transfers.last() }
        }

    override fun numberInUse(installationId: UUID, number: String, exceptId: UUID?) = extinguishers.values.any {
        it.id != exceptId && it.installationId == installationId && it.status.inService && it.number.equals(number, ignoreCase = true)
    }

    override fun findBySerialNumber(serialNumber: String) = extinguishers.values.firstOrNull { it.serialNumber.equals(serialNumber, ignoreCase = true) }

    override fun serialNumberInUse(serialNumber: String, exceptId: UUID?) =
        extinguishers.values.any { it.id != exceptId && it.serialNumber.equals(serialNumber, ignoreCase = true) }

    override fun create(extinguisher: Extinguisher) {
        extinguishers[extinguisher.id] = extinguisher
    }

    override fun update(extinguisher: Extinguisher) {
        check(extinguisher.id in extinguishers)
        extinguishers[extinguisher.id] = extinguisher
    }

    override fun saveChange(changed: List<Extinguisher>, event: ExtinguisherEvent) {
        changed.forEach(::update)
        events += event
    }

    override fun lastEvent(extinguisherId: UUID, type: ExtinguisherEventType?) = events.lastOrNull { it.extinguisherId == extinguisherId && (type == null || it.type == type) }
}

fun extinguisherInput(
    number: String = "07",
    serialNumber: String? = "SN-447921",
    agent: ExtinguisherAgent = ExtinguisherAgent.POWDER_ABC,
    agentDescription: String? = null,
    capacity: Double? = 6.0,
    capacityUnit: CapacityUnit? = CapacityUnit.KG,
    tareKg: Double? = 9.8,
    manufacturedOn: String? = "2019-03-14",
    inServiceOn: String? = "2019-03-20",
    lastHydraulicTestOn: String? = "2022-01-12",
    lastChargeOn: String? = "2026-06-15",
) = ExtinguisherInput(
    number = number, registryNumber = "EX-2019-0457", serialNumber = serialNumber, brand = "Sintex",
    agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
    pressureBar = 12.0, tareKg = tareKg, nominalChargeKg = 6.0, expectedWeightKg = 15.8,
    manufacturedOn = manufacturedOn, inServiceOn = inServiceOn, lastHydraulicTestOn = lastHydraulicTestOn, lastChargeOn = lastChargeOn,
    building = "Armazém A", block = "Bloco 2", floor = "0", zone = "Zona de cargas",
    locationDetail = "À esquerda da porta de saída", notes = "Verificar o manómetro em cada visita.",
)
