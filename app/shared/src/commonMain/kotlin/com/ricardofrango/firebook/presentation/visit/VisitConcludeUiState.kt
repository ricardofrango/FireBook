package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitError

/** The steps of concluding: the summary (or what still blocks it), the signatures, and the submitted state. */
enum class ConcludeStep { SUMMARY, SIGNATURES, SUBMITTED }

sealed interface VisitConcludeUiState {
    data object Loading : VisitConcludeUiState
    data class Error(val error: LoadError) : VisitConcludeUiState

    /** Signatures are SVG path data; empty until drawn. */
    data class Content(
        val visit: Visit,
        val step: ConcludeStep = ConcludeStep.SUMMARY,
        val technicianSignature: String = "",
        val coordinatorSignature: String = "",
        val coordinatorName: String = "",
        val customerSignature: String = "",
        val customerName: String = "",
        val submitting: Boolean = false,
        val error: VisitError? = null,
    ) : VisitConcludeUiState {
        val blocked: Boolean get() = visit.blockers.isNotEmpty()
        val canSubmit: Boolean get() = technicianSignature.isNotBlank() && customerSignature.isNotBlank() && customerName.isNotBlank()
    }
}
