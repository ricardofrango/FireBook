package com.ricardofrango.firebook.presentation.customer

import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of a customer's details. */
sealed interface CustomerDetailsUiState {
    data object Loading : CustomerDetailsUiState
    data class Error(val error: LoadError) : CustomerDetailsUiState
    data class Content(val customer: Customer) : CustomerDetailsUiState
}
