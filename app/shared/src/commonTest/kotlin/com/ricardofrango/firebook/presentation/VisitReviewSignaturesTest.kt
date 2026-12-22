package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.presentation.visit.ReviewSignature
import com.ricardofrango.firebook.presentation.visit.ReviewSigner
import com.ricardofrango.firebook.presentation.visit.reviewSignatures
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.visits.domain.VisitSigner
import com.ricardofrango.firebook.visits.testVisit
import kotlin.test.Test
import kotlin.test.assertEquals

class VisitReviewSignaturesTest {
    private val submitted = testVisit(status = VisitStatus.SUBMITTED, blockers = emptyList())

    @Test
    fun aVisitWithChosenSigners_showsTheTechnicianInChargeAndTheCoordinator() {
        val visit = submitted.copy(
            signatures = VisitSignatures("M1 1", null, null, "M2 2", "Sofia Silva"),
            technicianInCharge = VisitSigner("t1", "Rita Responsável", "M3 3"),
            coordinator = VisitSigner("c1", "Carla Coordenadora", "M4 4"),
        )

        assertEquals(
            listOf(
                ReviewSignature(ReviewSigner.TECHNICIAN, "Ana Mendes", "M1 1"),
                ReviewSignature(ReviewSigner.TECHNICIAN_IN_CHARGE, "Rita Responsável", "M3 3"),
                ReviewSignature(ReviewSigner.COORDINATOR, "Carla Coordenadora", "M4 4"),
                ReviewSignature(ReviewSigner.CUSTOMER, "Sofia Silva", "M2 2"),
            ),
            visit.reviewSignatures(),
        )
    }

    @Test
    fun aVisitSubmittedByAnotherTechnician_namesWhoSigned_notWhoOpened() {
        val visit = submitted.copy(
            submittedBy = UserRef("u2", "Bruno Dias"), signatures = VisitSignatures("M1 1", null, null, "M2 2", "Sofia Silva"),
        )

        assertEquals(ReviewSignature(ReviewSigner.TECHNICIAN, "Bruno Dias", "M1 1"), visit.reviewSignatures().first())
    }

    @Test
    fun aVisitWithNoOneToChoose_showsThoseLinesBlank() {
        val visit = submitted.copy(signatures = VisitSignatures("M1 1", null, null, "M2 2", "Sofia Silva"))

        assertEquals(
            listOf(
                ReviewSignature(ReviewSigner.TECHNICIAN, "Ana Mendes", "M1 1"),
                ReviewSignature(ReviewSigner.TECHNICIAN_IN_CHARGE, null, null),
                ReviewSignature(ReviewSigner.COORDINATOR, null, null),
                ReviewSignature(ReviewSigner.CUSTOMER, "Sofia Silva", "M2 2"),
            ),
            visit.reviewSignatures(),
        )
    }

    @Test
    fun aVisitSignedOnSiteByTheCoordinator_keepsThatSignature() {
        val visit = submitted.copy(signatures = VisitSignatures("M1 1", "M3 3", "Rui Costa", "M2 2", "Sofia Silva"))

        assertEquals(
            listOf(
                ReviewSignature(ReviewSigner.TECHNICIAN, "Ana Mendes", "M1 1"),
                // The Termo of these visits is blank: the validator sees it
                ReviewSignature(ReviewSigner.TECHNICIAN_IN_CHARGE, null, null),
                ReviewSignature(ReviewSigner.ON_SITE_COORDINATOR, "Rui Costa", "M3 3"),
                ReviewSignature(ReviewSigner.CUSTOMER, "Sofia Silva", "M2 2"),
            ),
            visit.reviewSignatures(),
        )
    }
}
