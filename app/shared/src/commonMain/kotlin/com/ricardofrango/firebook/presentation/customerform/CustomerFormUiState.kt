package com.ricardofrango.firebook.presentation.customerform

import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.SaveError

/** State of the new customer and edit customer form. The typed values are in `CustomerFormViewModel.draft`. */
sealed interface CustomerFormUiState {
    data object Idle : CustomerFormUiState
    data object Saving : CustomerFormUiState
    data class Error(val error: SaveError) : CustomerFormUiState

    /** Saved; the form closes. */
    data class Saved(val customer: Customer) : CustomerFormUiState
}
