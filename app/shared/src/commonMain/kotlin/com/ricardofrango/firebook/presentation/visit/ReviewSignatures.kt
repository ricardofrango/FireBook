package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.visits.domain.Visit

/** Whose signature a line of the review shows. */
enum class ReviewSigner { TECHNICIAN, TECHNICIAN_IN_CHARGE, COORDINATOR, ON_SITE_COORDINATOR, CUSTOMER }

/** A signature line of the review: who, their name, and the signature (SVG path data); null when blank. */
data class ReviewSignature(val who: ReviewSigner, val name: String?, val signature: String?)

/**
 * The signatures the coordinator sees before validating, as the report will print them: the maintenance technician,
 * the technician in charge and the coordinator chosen on submit (blank when no one could be chosen), and the customer.
 * The maintenance technician is who submitted the visit, whose signature it is. A visit concluded before the signers
 * were chosen, signed on site by a coordinator, shows that signature as the coordinator's; its technician in charge is
 * blank, as its Termo will be.
 */
fun Visit.reviewSignatures(): List<ReviewSignature> {
    val signed = signatures
    val onSite = technicianInCharge == null && coordinator == null && (signed?.coordinator != null || signed?.coordinatorName != null)
    return buildList {
        add(ReviewSignature(ReviewSigner.TECHNICIAN, (submittedBy ?: technician).name, signed?.technician))
        add(ReviewSignature(ReviewSigner.TECHNICIAN_IN_CHARGE, technicianInCharge?.name, technicianInCharge?.signature))
        if (onSite) {
            add(ReviewSignature(ReviewSigner.ON_SITE_COORDINATOR, signed.coordinatorName, signed.coordinator))
        } else {
            add(ReviewSignature(ReviewSigner.COORDINATOR, coordinator?.name, coordinator?.signature))
        }
        add(ReviewSignature(ReviewSigner.CUSTOMER, signed?.customerName, signed?.customer))
    }
}
