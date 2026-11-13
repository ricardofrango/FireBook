package com.ricardofrango.firebook.extinguishers.data

import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.database.toUtc
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherEvent
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.math.BigDecimal
import java.util.UUID

class PostgresExtinguisherRepository(private val database: Database) : ExtinguisherRepository {

    override fun findById(id: UUID): Extinguisher? = transaction(database) {
        ExtinguishersTable.selectAll().where { ExtinguishersTable.id eq id }.singleOrNull()?.toExtinguisher()
    }

    override fun findActive(): List<Extinguisher> = transaction(database) {
        ExtinguishersTable.selectAll().where { ExtinguishersTable.registryStatus eq RegistryStatus.ACTIVE.id }.map { it.toExtinguisher() }
    }

    override fun findByInstallation(installationId: UUID): List<Extinguisher> = transaction(database) {
        ExtinguishersTable.selectAll()
            .where { ExtinguishersTable.installationId eq installationId }
            .map { it.toExtinguisher() }
            .sortedWith(byNumber)
    }

    override fun findTransferredOut(installationId: UUID): List<Pair<Extinguisher, ExtinguisherEvent>> = transaction(database) {
        val transfers = ExtinguisherEventsTable.selectAll()
            .where { (ExtinguisherEventsTable.type eq ExtinguisherEventType.TRANSFERRED.id) and (ExtinguisherEventsTable.fromInstallationId eq installationId) }
            .orderBy(ExtinguisherEventsTable.occurredAt to SortOrder.DESC)
            .map { it.toEvent() }
            .distinctBy { it.extinguisherId }
        if (transfers.isEmpty()) return@transaction emptyList()
        val moved = ExtinguishersTable.selectAll()
            .where { (ExtinguishersTable.id inList transfers.map { it.extinguisherId }) and (ExtinguishersTable.installationId neq installationId) }
            .associate { it[ExtinguishersTable.id] to it.toExtinguisher() }
        transfers.mapNotNull { event -> moved[event.extinguisherId]?.let { it to event } }.sortedWith(compareBy(byNumber) { it.first })
    }

    override fun numberInUse(installationId: UUID, number: String, exceptId: UUID?): Boolean = transaction(database) {
        var condition: Op<Boolean> = (ExtinguishersTable.installationId eq installationId) and
            (ExtinguishersTable.number.lowerCase() eq number.lowercase()) and
            (ExtinguishersTable.registryStatus inList RegistryStatus.entries.filter { it.inService }.map { it.id })
        if (exceptId != null) condition = condition and (ExtinguishersTable.id neq exceptId)
        ExtinguishersTable.selectAll().where(condition).count() > 0
    }

    override fun findBySerialNumber(serialNumber: String): Extinguisher? = transaction(database) {
        ExtinguishersTable.selectAll().where { ExtinguishersTable.serialNumber.lowerCase() eq serialNumber.lowercase() }.firstOrNull()?.toExtinguisher()
    }

    override fun serialNumberInUse(serialNumber: String, exceptId: UUID?): Boolean = transaction(database) {
        var condition: Op<Boolean> = ExtinguishersTable.serialNumber.lowerCase() eq serialNumber.lowercase()
        if (exceptId != null) condition = condition and (ExtinguishersTable.id neq exceptId)
        ExtinguishersTable.selectAll().where(condition).count() > 0
    }

    override fun create(extinguisher: Extinguisher) {
        transaction(database) { insert(extinguisher) }
    }

    override fun update(extinguisher: Extinguisher) {
        transaction(database) { updateRow(extinguisher) }
    }

    override fun saveChange(changed: List<Extinguisher>, event: ExtinguisherEvent) {
        transaction(database) {
            changed.forEach(::updateRow)
            ExtinguisherEventsTable.insert {
                it[id] = event.id
                it[extinguisherId] = event.extinguisherId
                it[type] = event.type.id
                it[reason] = event.reason
                it[fromInstallationId] = event.fromInstallationId
                it[toInstallationId] = event.toInstallationId
                it[relatedExtinguisherId] = event.relatedExtinguisherId
                it[occurredAt] = event.occurredAt.toUtc()
                it[occurredBy] = event.occurredBy
            }
        }
    }

    override fun lastEvent(extinguisherId: UUID, type: ExtinguisherEventType?): ExtinguisherEvent? = transaction(database) {
        var condition: Op<Boolean> = ExtinguisherEventsTable.extinguisherId eq extinguisherId
        if (type != null) condition = condition and (ExtinguisherEventsTable.type eq type.id)
        ExtinguisherEventsTable.selectAll()
            .where(condition)
            .orderBy(ExtinguisherEventsTable.occurredAt to SortOrder.DESC)
            .limit(1)
            .singleOrNull()
            ?.toEvent()
    }

    private fun insert(extinguisher: Extinguisher) {
        ExtinguishersTable.insert {
            it[id] = extinguisher.id
            it[createdAt] = extinguisher.audit.createdAt.toUtc()
            it[createdBy] = extinguisher.audit.createdBy
            write(it, extinguisher)
        }
    }

    private fun updateRow(extinguisher: Extinguisher) {
        ExtinguishersTable.update({ ExtinguishersTable.id eq extinguisher.id }) { write(it, extinguisher) }
    }

    /** The fields that both create and update write. */
    private fun write(statement: UpdateBuilder<*>, e: Extinguisher) = with(ExtinguishersTable) {
        statement[installationId] = e.installationId
        statement[number] = e.number
        statement[registryNumber] = e.registryNumber
        statement[serialNumber] = e.serialNumber
        statement[brand] = e.brand
        statement[agent] = e.agent.id
        statement[agentDescription] = e.agentDescription
        statement[capacity] = e.capacity?.toBigDecimal()
        statement[capacityUnit] = e.capacityUnit?.id
        statement[pressureBar] = e.pressureBar?.toBigDecimal()
        statement[tareKg] = e.tareKg?.toBigDecimal()
        statement[nominalChargeKg] = e.nominalChargeKg?.toBigDecimal()
        statement[expectedWeightKg] = e.expectedWeightKg?.toBigDecimal()
        statement[manufacturedOn] = e.manufacturedOn
        statement[inServiceOn] = e.inServiceOn
        statement[lastHydraulicTestOn] = e.lastHydraulicTestOn
        statement[lastChargeOn] = e.lastChargeOn
        statement[building] = e.building
        statement[block] = e.block
        statement[floor] = e.floor
        statement[zone] = e.zone
        statement[locationDetail] = e.locationDetail
        statement[notes] = e.notes
        statement[registryStatus] = e.status.id
        statement[replacesId] = e.replacesId
        statement[replacedById] = e.replacedById
        statement[updatedAt] = e.audit.updatedAt.toUtc()
        statement[updatedBy] = e.audit.updatedBy
    }

    private fun ResultRow.toExtinguisher() = Extinguisher(
        id = this[ExtinguishersTable.id],
        installationId = this[ExtinguishersTable.installationId],
        number = this[ExtinguishersTable.number],
        registryNumber = this[ExtinguishersTable.registryNumber],
        serialNumber = this[ExtinguishersTable.serialNumber],
        brand = this[ExtinguishersTable.brand],
        agent = ExtinguisherAgent.fromId(this[ExtinguishersTable.agent]),
        agentDescription = this[ExtinguishersTable.agentDescription],
        capacity = this[ExtinguishersTable.capacity]?.toDouble(),
        capacityUnit = this[ExtinguishersTable.capacityUnit]?.let(CapacityUnit::fromId),
        pressureBar = this[ExtinguishersTable.pressureBar]?.toDouble(),
        tareKg = this[ExtinguishersTable.tareKg]?.toDouble(),
        nominalChargeKg = this[ExtinguishersTable.nominalChargeKg]?.toDouble(),
        expectedWeightKg = this[ExtinguishersTable.expectedWeightKg]?.toDouble(),
        manufacturedOn = this[ExtinguishersTable.manufacturedOn],
        inServiceOn = this[ExtinguishersTable.inServiceOn],
        lastHydraulicTestOn = this[ExtinguishersTable.lastHydraulicTestOn],
        lastChargeOn = this[ExtinguishersTable.lastChargeOn],
        building = this[ExtinguishersTable.building],
        block = this[ExtinguishersTable.block],
        floor = this[ExtinguishersTable.floor],
        zone = this[ExtinguishersTable.zone],
        locationDetail = this[ExtinguishersTable.locationDetail],
        notes = this[ExtinguishersTable.notes],
        status = RegistryStatus.fromId(this[ExtinguishersTable.registryStatus]),
        replacesId = this[ExtinguishersTable.replacesId],
        replacedById = this[ExtinguishersTable.replacedById],
        audit = AuditInfo(
            createdAt = this[ExtinguishersTable.createdAt].toInstant(),
            createdBy = this[ExtinguishersTable.createdBy],
            updatedAt = this[ExtinguishersTable.updatedAt].toInstant(),
            updatedBy = this[ExtinguishersTable.updatedBy],
        ),
    )

    private fun ResultRow.toEvent() = ExtinguisherEvent(
        id = this[ExtinguisherEventsTable.id],
        extinguisherId = this[ExtinguisherEventsTable.extinguisherId],
        type = ExtinguisherEventType.fromId(this[ExtinguisherEventsTable.type]),
        reason = this[ExtinguisherEventsTable.reason],
        fromInstallationId = this[ExtinguisherEventsTable.fromInstallationId],
        toInstallationId = this[ExtinguisherEventsTable.toInstallationId],
        relatedExtinguisherId = this[ExtinguisherEventsTable.relatedExtinguisherId],
        occurredAt = this[ExtinguisherEventsTable.occurredAt].toInstant(),
        occurredBy = this[ExtinguisherEventsTable.occurredBy],
    )

    private companion object {
        /** "2" before "10": numbers in numeric order, text after them, ignoring case. */
        val byNumber: Comparator<Extinguisher> = compareBy<Extinguisher>({ it.number.toIntOrNull() == null }, { it.number.toIntOrNull() }, { it.number.lowercase() })
    }
}

private fun Double.toBigDecimal(): BigDecimal = BigDecimal.valueOf(this)
