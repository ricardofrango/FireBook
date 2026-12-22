package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitError

/** The steps of concluding: the summary (or what still blocks it), the signatures, and the submitted state. */
enum class ConcludeStep { SUMMARY, SIGNATURES, SUBMITTED }

sealed interface VisitConcludeUiState {
    data object Loading : VisitConcludeUiState
    data class Error(val error: LoadError) : VisitConcludeUiState

    /**
     * Signatures are SVG path data; empty until drawn.
     *
     * @property technicianName The signed-in user, who signs as maintenance technician; it can be someone other than who
     * opened the visit. Empty while the app cannot tell who is signed in.
     * @property savedTechnicianSignature The technician's saved signature ("A minha assinatura"), used instead of the
     * pad ([usesSavedSignature]); null when they have none, and [technicianSignature] is drawn.
     * @property technicianSigning The technician's pad is open.
     * @property techniciansInCharge Who can sign as technician in charge; with one, [technicianInChargeId] is that one,
     * with several the technician chooses, with none that line of the report stays blank.
     * @property coordinators As [techniciansInCharge], for the coordinator ([coordinatorId]).
     * @property signersLoading No signers are kept on the device and the server has not answered yet: only the signer
     * sections wait.
     * @property signersFailed No signers are kept on the device and the server could not give them: a retry is
     * offered, and concluding without them, which leaves both lines blank.
     */
    data class Content(
        val visit: Visit,
        val step: ConcludeStep = ConcludeStep.SUMMARY,
        val technicianName: String = "",
        val savedTechnicianSignature: String? = null,
        val technicianSignature: String = "",
        val technicianSigning: Boolean = false,
        val techniciansInCharge: List<Signer> = emptyList(),
        val technicianInChargeId: String? = null,
        val coordinators: List<Signer> = emptyList(),
        val coordinatorId: String? = null,
        val signersLoading: Boolean = false,
        val signersFailed: Boolean = false,
        val customerSignature: String = "",
        val customerName: String = "",
        val submitting: Boolean = false,
        val error: VisitError? = null,
    ) : VisitConcludeUiState {
        val blocked: Boolean get() = visit.blockers.isNotEmpty()

        /** The saved signature is used, unless the technician drew one, or is drawing, before it arrived. */
        val usesSavedSignature: Boolean
            get() = savedTechnicianSignature != null && technicianSignature.isBlank() && !technicianSigning

        /** The technician's signature sent: the saved one, or the one drawn. */
        val technicianSignatureUsed: String
            get() = savedTechnicianSignature?.takeIf { usesSavedSignature } ?: technicianSignature

        /** A signer must be chosen for each line that offers someone. */
        val signersChosen: Boolean
            get() = (techniciansInCharge.isEmpty() || technicianInChargeId != null) && (coordinators.isEmpty() || coordinatorId != null)

        val canSubmit: Boolean
            get() = technicianSignatureUsed.isNotBlank() && customerSignature.isNotBlank() && customerName.isNotBlank() &&
                !signersLoading && signersChosen
    }
}
