package com.ricardofrango.firebook.presentation.extinguisherform

import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherField
import com.ricardofrango.firebook.extinguishers.domain.FieldError
import com.ricardofrango.firebook.extinguishers.domain.SaveFailure
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError

/** State of the new and edit extinguisher form. The typed values are in `ExtinguisherFormViewModel.draft`. */
sealed interface ExtinguisherFormUiState {
    data object Idle : ExtinguisherFormUiState
    data object Saving : ExtinguisherFormUiState

    /** Fields to correct, each with its message. */
    data class Invalid(val fields: Map<ExtinguisherField, FieldError>) : ExtinguisherFormUiState

    data class Error(val failure: SaveFailure) : ExtinguisherFormUiState

    /** The new extinguisher was saved but could not take the old one's place; saving again retries only that. */
    data class ReplaceFailed(val error: StatusChangeError) : ExtinguisherFormUiState

    /** Saved; the form closes. */
    data class Saved(val extinguisher: Extinguisher) : ExtinguisherFormUiState
}

/** The installation the extinguisher is in, shown at the top of the form. */
data class FormHeader(val installationName: String, val customerName: String)
