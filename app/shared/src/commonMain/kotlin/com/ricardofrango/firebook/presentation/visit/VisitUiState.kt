package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.domain.ExtinguisherElsewhere
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher

/** The quick filters of the list: "Todos", "Por verificar", "Verificados", "Rejeitados". */
enum class VisitFilter { ALL, PENDING, DONE, REJECTED }

sealed interface VisitUiState {
    data object Loading : VisitUiState
    data class Error(val error: LoadError) : VisitUiState

    /** [status] is a filter by one status, from "Filtrar por estado"; it replaces [filter] while set. */
    data class Content(
        val visit: Visit,
        val query: String = "",
        val filter: VisitFilter = VisitFilter.ALL,
        val status: VisitExtinguisherStatus? = null,
    ) : VisitUiState {
        val shown: List<VisitExtinguisher>
            get() = visit.extinguishers.filter { e ->
                val text = query.trim()
                val matchesText = text.isEmpty() || listOfNotNull(e.number, e.serialNumber).any { it.contains(text, ignoreCase = true) }
                val matchesFilter = when {
                    status != null -> e.status == status
                    filter == VisitFilter.ALL -> true
                    filter == VisitFilter.PENDING -> e.status.pending
                    filter == VisitFilter.DONE -> !e.status.pending
                    else -> e.status == VisitExtinguisherStatus.REJECTED
                }
                matchesText && matchesFilter
            }

        /** How many extinguishers have each status, for "Filtrar por estado". */
        val counts: Map<VisitExtinguisherStatus, Int> get() = visit.extinguishers.groupingBy { it.status }.eachCount()
    }
}

/** "Adicionar extintor": an extinguisher missing from the registry, or the one found in another installation. */
data class AddExtinguisherState(
    val number: String = "",
    val serialNumber: String = "",
    val agent: ExtinguisherAgent = ExtinguisherAgent.POWDER_ABC,
    val capacity: String = "",
    val capacityUnit: CapacityUnit = CapacityUnit.KG,
    val floor: String = "",
    val locationDetail: String = "",
    val working: Boolean = false,
    val error: VisitError? = null,
    val capacityInvalid: Boolean = false,
    val elsewhere: ExtinguisherElsewhere? = null,
)
