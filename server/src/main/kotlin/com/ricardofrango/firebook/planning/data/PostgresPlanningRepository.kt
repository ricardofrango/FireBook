package com.ricardofrango.firebook.planning.data

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.data.CustomersTable
import com.ricardofrango.firebook.customers.data.InstallationsTable
import com.ricardofrango.firebook.customers.data.toInstallation
import com.ricardofrango.firebook.extinguishers.data.ExtinguishersTable
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import com.ricardofrango.firebook.planning.domain.PlannableInstallation
import com.ricardofrango.firebook.planning.domain.PlanningRepository
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class PostgresPlanningRepository(private val database: Database) : PlanningRepository {

    override fun plannable(): List<PlannableInstallation> = transaction(database) {
        val count = ExtinguishersTable.id.count()
        val active = ExtinguishersTable.select(ExtinguishersTable.installationId, count)
            .where { ExtinguishersTable.registryStatus eq RegistryStatus.ACTIVE.id }
            .groupBy(ExtinguishersTable.installationId)
            .associate { it[ExtinguishersTable.installationId] to it[count].toInt() }
        InstallationsTable.join(CustomersTable, JoinType.INNER, InstallationsTable.customerId, CustomersTable.id)
            .selectAll()
            .where { (InstallationsTable.status eq InstallationStatus.ACTIVE.id) and (CustomersTable.status neq CustomerStatus.INACTIVE.id) }
            .map { row ->
                val installation = row.toInstallation()
                PlannableInstallation(
                    installation = installation,
                    customerNumber = row[CustomersTable.number],
                    customerName = row[CustomersTable.name],
                    customerStatus = CustomerStatus.fromId(row[CustomersTable.status]),
                    activeExtinguishers = active[installation.id] ?: 0,
                )
            }
    }
}
