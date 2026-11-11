package com.ricardofrango.firebook.presentation.dueextinguishers

import com.ricardofrango.firebook.planning.domain.DueExtinguishersPage
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of "Extintores a vencer". */
sealed interface DueExtinguishersUiState {
    data object Loading : DueExtinguishersUiState
    data class Error(val error: LoadError) : DueExtinguishersUiState
    data class Content(val page: DueExtinguishersPage, val refreshing: Boolean = false) : DueExtinguishersUiState
}

/**
 * Which extinguishers to show: due soon or [overdue], and with [mine] only those of the user's installations.
 * [canChooseMine] is for technicians.
 */
data class DueExtinguishersQuery(val overdue: Boolean = false, val mine: Boolean = false, val canChooseMine: Boolean = false)
