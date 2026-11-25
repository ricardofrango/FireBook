package com.ricardofrango.firebook.visits

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VisitRulesTest {
    private val allYes: Set<CheckCode> = CheckCode.entries.toSet()

    private fun blockers(
        result: VisitResult? = null,
        outcome: QuickOutcome? = null,
        answered: Set<CheckCode> = emptySet(),
        conditions: Map<ConditionCode, CheckValue> = emptyMap(),
        note: String? = null,
        rejections: Int = 0,
    ) = recordBlockers(result, outcome, answered, conditions, note, rejections)

    @Test
    fun status_followsWhatWasRecorded() {
        assertEquals(VisitExtinguisherStatus.PLANNED, extinguisherStatus(null, null, recordedAnything = false))
        assertEquals(VisitExtinguisherStatus.VERIFIED, extinguisherStatus(null, null, recordedAnything = true))
        assertEquals(VisitExtinguisherStatus.APPROVED, extinguisherStatus(VisitResult.APPROVED, null, false))
        assertEquals(VisitExtinguisherStatus.REJECTED, extinguisherStatus(VisitResult.REJECTED, null, false))
        assertEquals(VisitExtinguisherStatus.NOT_FOUND, extinguisherStatus(null, QuickOutcome.NOT_FOUND, false))
        assertEquals(VisitExtinguisherStatus.INACCESSIBLE, extinguisherStatus(null, QuickOutcome.INACCESSIBLE, false))
        assertEquals(VisitExtinguisherStatus.REMOVED_TO_WORKSHOP, extinguisherStatus(null, QuickOutcome.REMOVED_TO_WORKSHOP, false))
        assertEquals(VisitExtinguisherStatus.REPLACED, extinguisherStatus(null, QuickOutcome.REPLACED, false))
        // An outcome wins over a result
        assertEquals(VisitExtinguisherStatus.NOT_FOUND, extinguisherStatus(VisitResult.APPROVED, QuickOutcome.NOT_FOUND, true))
    }

    @Test
    fun blockers_untilEverythingIsAnswered() {
        assertEquals(listOf(VisitBlockerKind.UNVERIFIED to 1), blockers())
        assertTrue(blockers(outcome = QuickOutcome.INACCESSIBLE).isEmpty())
        assertTrue(blockers(result = VisitResult.REJECTED, outcome = QuickOutcome.REPLACED).isEmpty())

        assertEquals(
            listOf(VisitBlockerKind.MISSING_CHECKS to 2),
            blockers(result = VisitResult.APPROVED, answered = allYes - CheckCode.TC - CheckCode.CE),
        )
        assertEquals(
            listOf(VisitBlockerKind.MISSING_REJECTION_REASON to 1),
            blockers(result = VisitResult.REJECTED, answered = allYes),
        )
        assertTrue(blockers(result = VisitResult.REJECTED, answered = allYes, rejections = 1).isEmpty())

        val signage = mapOf(ConditionCode.SIGNAGE to CheckValue.NO)
        assertEquals(
            listOf(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1),
            blockers(result = VisitResult.APPROVED, answered = allYes, conditions = signage),
        )
        assertTrue(blockers(result = VisitResult.APPROVED, answered = allYes, conditions = signage, note = "Sinalização ilegível").isEmpty())
        assertEquals(
            listOf(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1),
            blockers(result = VisitResult.APPROVED, answered = allYes, conditions = signage, note = "  "),
        )
        // For "location changed", yes is the finding
        assertEquals(
            listOf(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1),
            blockers(result = VisitResult.APPROVED, answered = allYes, conditions = mapOf(ConditionCode.LOCATION_CHANGED to CheckValue.YES)),
        )
        assertTrue(
            blockers(result = VisitResult.APPROVED, answered = allYes, conditions = mapOf(ConditionCode.LOCATION_CHANGED to CheckValue.NO)).isEmpty(),
        )
    }
}
