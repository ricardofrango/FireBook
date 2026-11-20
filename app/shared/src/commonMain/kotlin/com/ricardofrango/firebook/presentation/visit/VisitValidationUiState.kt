package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitSummary

/** "Validação de manutenções": the visits submitted and not yet validated. */
sealed interface VisitValidationUiState {
    data object Loading : VisitValidationUiState
    data class Error(val error: LoadError) : VisitValidationUiState
    data class Content(val visits: List<VisitSummary>) : VisitValidationUiState
}

/** One submitted visit being reviewed before it is validated. */
sealed interface VisitReviewUiState {
    data object Loading : VisitReviewUiState
    data class Error(val error: LoadError) : VisitReviewUiState

    /** [justValidated] right after "Validar manutenção", to say so. */
    data class Content(
        val visit: Visit,
        val validating: Boolean = false,
        val error: VisitError? = null,
        val justValidated: Boolean = false,
    ) : VisitReviewUiState {
        val canValidate: Boolean get() = visit.status == VisitStatus.SUBMITTED
    }
}
