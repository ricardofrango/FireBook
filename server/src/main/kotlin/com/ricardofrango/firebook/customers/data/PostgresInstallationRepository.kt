package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationRepository
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.util.UUID

class PostgresInstallationRepository(private val database: Database) : InstallationRepository {

    override fun findById(id: UUID): Installation? = transaction(database) {
        InstallationsTable.selectAll().where { InstallationsTable.id eq id }.singleOrNull()?.toInstallation()
    }

    override fun findByCustomer(customerId: UUID): List<Installation> = transaction(database) {
        InstallationsTable.selectAll()
            .where { InstallationsTable.customerId eq customerId }
            .orderBy(InstallationsTable.name.lowerCase() to SortOrder.ASC)
            .map { it.toInstallation() }
    }

    override fun searchActive(query: String, limit: Int): List<Installation> = transaction(database) {
        // The value is a bound parameter; % and _ typed by the user are matched literally
        val pattern = "%" + query.lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        InstallationsTable.join(CustomersTable, JoinType.INNER, InstallationsTable.customerId, CustomersTable.id)
            .selectAll()
            .where {
                (InstallationsTable.status eq InstallationStatus.ACTIVE.id) and (
                    (InstallationsTable.name.lowerCase() like pattern) or
                        (CustomersTable.name.lowerCase() like pattern) or
                        (CustomersTable.number.lowerCase() like pattern)
                    )
            }
            .orderBy(CustomersTable.name.lowerCase() to SortOrder.ASC, InstallationsTable.name.lowerCase() to SortOrder.ASC)
            .limit(limit)
            .map { it.toInstallation() }
    }

    override fun create(installation: Installation) {
        transaction(database) {
            InstallationsTable.insert {
                it[id] = installation.id
                it[customerId] = installation.customerId
                it[createdAt] = installation.audit.createdAt.toUtc()
                it[createdBy] = installation.audit.createdBy
                write(it, installation)
            }
        }
    }

    override fun update(installation: Installation) {
        transaction(database) {
            InstallationsTable.update({ InstallationsTable.id eq installation.id }) { write(it, installation) }
        }
    }

    /** The fields that both create and update write. */
    private fun write(statement: UpdateBuilder<*>, installation: Installation) = with(InstallationsTable) {
        statement[name] = installation.name
        statement[address] = installation.address.street
        statement[postalCode] = installation.address.postalCode
        statement[city] = installation.address.city
        statement[municipality] = installation.address.municipality
        statement[district] = installation.address.district
        statement[building] = installation.building
        statement[block] = installation.block
        statement[floor] = installation.floor
        statement[zone] = installation.zone
        statement[latitude] = installation.latitude
        statement[longitude] = installation.longitude
        statement[accessInstructions] = installation.accessInstructions
        statement[siteContactName] = installation.siteContactName
        statement[siteContactPhone] = installation.siteContactPhone
        statement[periodicity] = installation.periodicity.id
        statement[plannedMonth] = installation.plannedMonth
        statement[usualTechnicianId] = installation.usualTechnicianId
        statement[status] = installation.status.id
        statement[technicalNotes] = installation.technicalNotes
        statement[lastMaintenanceOn] = installation.lastMaintenanceOn
        statement[updatedAt] = installation.audit.updatedAt.toUtc()
        statement[updatedBy] = installation.audit.updatedBy
    }
}

/** An installation from a row of [InstallationsTable] (alone or joined). */
internal fun ResultRow.toInstallation() = Installation(
    id = this[InstallationsTable.id],
    customerId = this[InstallationsTable.customerId],
    name = this[InstallationsTable.name],
    address = Address(
        street = this[InstallationsTable.address],
        postalCode = this[InstallationsTable.postalCode],
        city = this[InstallationsTable.city],
        municipality = this[InstallationsTable.municipality],
        district = this[InstallationsTable.district],
    ),
    building = this[InstallationsTable.building],
    block = this[InstallationsTable.block],
    floor = this[InstallationsTable.floor],
    zone = this[InstallationsTable.zone],
    latitude = this[InstallationsTable.latitude],
    longitude = this[InstallationsTable.longitude],
    accessInstructions = this[InstallationsTable.accessInstructions],
    siteContactName = this[InstallationsTable.siteContactName],
    siteContactPhone = this[InstallationsTable.siteContactPhone],
    periodicity = MaintenancePeriodicity.fromId(this[InstallationsTable.periodicity]),
    plannedMonth = this[InstallationsTable.plannedMonth],
    usualTechnicianId = this[InstallationsTable.usualTechnicianId],
    status = InstallationStatus.fromId(this[InstallationsTable.status]),
    technicalNotes = this[InstallationsTable.technicalNotes],
    lastMaintenanceOn = this[InstallationsTable.lastMaintenanceOn],
    audit = AuditInfo(
        createdAt = this[InstallationsTable.createdAt].toInstant(),
        createdBy = this[InstallationsTable.createdBy],
        updatedAt = this[InstallationsTable.updatedAt].toInstant(),
        updatedBy = this[InstallationsTable.updatedBy],
    ),
)
