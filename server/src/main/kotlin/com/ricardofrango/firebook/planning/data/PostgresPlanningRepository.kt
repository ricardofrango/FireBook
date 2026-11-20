package com.ricardofrango.firebook.planning.data

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.data.CustomersTable
import com.ricardofrango.firebook.customers.data.InstallationsTable
import com.ricardofrango.firebook.customers.data.toInstallation
import com.ricardofrango.firebook.extinguishers.data.ExtinguishersTable
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import com.ricardofrango.firebook.planning.PlanningVisitStatus
import com.ricardofrango.firebook.planning.domain.PlannableInstallation
import com.ricardofrango.firebook.planning.domain.PlanningRepository
import com.ricardofrango.firebook.visits.data.VisitsTable
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import java.time.YearMonth
import java.util.UUID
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

    override fun visitStatuses(month: YearMonth): Map<UUID, PlanningVisitStatus> = transaction(database) {
        val rows = VisitsTable.selectAll().where {
            VisitsTable.status.inList(listOf(STATUS_IN_PROGRESS, STATUS_SUBMITTED)) or
                ((VisitsTable.status eq STATUS_VALIDATED) and (VisitsTable.visitDate greaterEq month.atDay(1)) and (VisitsTable.visitDate lessEq month.atEndOfMonth()))
        }
        val result = mutableMapOf<UUID, PlanningVisitStatus>()
        rows.forEach { row ->
            val status = when (row[VisitsTable.status]) {
                STATUS_IN_PROGRESS -> PlanningVisitStatus.IN_PROGRESS
                STATUS_SUBMITTED -> PlanningVisitStatus.AWAITING_VALIDATION
                else -> PlanningVisitStatus.VALIDATED
            }
            val installation = row[VisitsTable.installationId]
            val current = result[installation]
            if (current == null || status.precedence() < current.precedence()) result[installation] = status
        }
        result
    }

    private fun PlanningVisitStatus.precedence() = when (this) {
        PlanningVisitStatus.IN_PROGRESS -> 0
        PlanningVisitStatus.AWAITING_VALIDATION -> 1
        PlanningVisitStatus.VALIDATED -> 2
    }

    private companion object {
        const val STATUS_IN_PROGRESS = "in_progress"
        const val STATUS_SUBMITTED = "submitted"
        const val STATUS_VALIDATED = "validated"
    }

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
