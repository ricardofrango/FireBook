package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VisitRecordTest {
    private val allYes = CheckCode.entries.associateWith { CheckValue.YES }

    @Test
    fun status_followsWhatWasRecorded() {
        assertEquals(VisitExtinguisherStatus.PLANNED, VisitRecord().status)
        assertEquals(VisitExtinguisherStatus.VERIFIED, VisitRecord(pressureBar = 12.0).status)
        assertEquals(VisitExtinguisherStatus.APPROVED, VisitRecord(result = VisitResult.APPROVED).status)
        assertEquals(VisitExtinguisherStatus.REJECTED, VisitRecord(result = VisitResult.REJECTED).status)
        assertEquals(VisitExtinguisherStatus.NOT_FOUND, VisitRecord(outcome = QuickOutcome.NOT_FOUND).status)
        assertEquals(VisitExtinguisherStatus.REMOVED_TO_WORKSHOP, VisitRecord(outcome = QuickOutcome.REMOVED_TO_WORKSHOP).status)
    }

    @Test
    fun blockers_untilEverythingIsAnswered() {
        assertEquals(listOf(VisitBlockerKind.UNVERIFIED to 1), VisitRecord(operations = setOf(VisitOperation.ANNUAL_MAINTENANCE)).blockers())
        assertTrue(VisitRecord(outcome = QuickOutcome.INACCESSIBLE).blockers().isEmpty())

        val twoMissing = allYes - CheckCode.TC - CheckCode.CE
        assertEquals(listOf(VisitBlockerKind.MISSING_CHECKS to 2), VisitRecord(result = VisitResult.APPROVED, checks = twoMissing).blockers())
        assertEquals(
            listOf(VisitBlockerKind.MISSING_REJECTION_REASON to 1),
            VisitRecord(result = VisitResult.REJECTED, checks = allYes).blockers(),
        )

        val signageMissing = VisitRecord(result = VisitResult.APPROVED, checks = allYes, conditions = mapOf(ConditionCode.SIGNAGE to CheckValue.NO))
        assertEquals(listOf(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1), signageMissing.blockers())
        assertTrue(signageMissing.copy(conditionsNote = "Sinalização ilegível").blockers().isEmpty())
        // For "location changed", yes is the finding
        val moved = VisitRecord(result = VisitResult.APPROVED, checks = allYes, conditions = mapOf(ConditionCode.LOCATION_CHANGED to CheckValue.YES))
        assertEquals(listOf(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1), moved.blockers())
    }
}
