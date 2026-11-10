package com.ricardofrango.firebook.presentation.customers

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.CustomerSummary

/** State of the customer list. */
sealed interface CustomersUiState {
    data object Loading : CustomersUiState

    data class Error(val error: LoadError) : CustomersUiState

    /** @property filtered True when a search or status filter is applied, to tell "no results" from "no customers". */
    data class Content(val customers: List<CustomerSummary>, val filtered: Boolean) : CustomersUiState
}

/** Why something could not be loaded. */
enum class LoadError { NOT_FOUND, NO_CONNECTION, UNEXPECTED }

/** Search text (name, number, NIF, or city) and status filter; a null [status] shows every status. */
data class CustomersFilter(val query: String = "", val status: CustomerStatus? = null)
