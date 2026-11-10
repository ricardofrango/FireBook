package com.ricardofrango.firebook.presentation.extinguishers

import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of an installation's extinguisher list. */
sealed interface ExtinguishersUiState {
    data object Loading : ExtinguishersUiState

    data class Error(val error: LoadError) : ExtinguishersUiState

    /** @property filtered True when a search or filter is applied, to tell "no results" from "no extinguishers". */
    data class Content(val extinguishers: List<ExtinguisherSummary>, val filtered: Boolean) : ExtinguishersUiState
}

/** Search text (number, serial number, or brand) and status filter. */
data class ExtinguishersFilter(val query: String = "", val filter: ExtinguisherFilter = ExtinguisherFilter.ALL)

/** The installation the list belongs to, for the title. */
data class ListHeader(val installationName: String, val customerName: String)
