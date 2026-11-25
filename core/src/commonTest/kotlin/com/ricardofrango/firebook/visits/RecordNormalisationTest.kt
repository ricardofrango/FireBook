package com.ricardofrango.firebook.visits

import com.ricardofrango.firebook.visits.api.RejectionDto
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordNormalisationTest {

    @Test
    fun measures_keepTwoDecimals_halfAwayFromZero() {
        assertEquals(5.12, storedMeasure(5.123))
        assertEquals(5.12, storedMeasure(5.124))
        assertEquals(5.13, storedMeasure(5.125))
        assertEquals(10.0, storedMeasure(9.995))
        assertEquals(-1.24, storedMeasure(-1.235))
        assertEquals(0.01, storedMeasure(0.005))
        assertEquals(0.0, storedMeasure(0.0001))
        assertEquals(0.0, storedMeasure(-0.0))
        assertEquals(12345678.0, storedMeasure(12345678.0))
        assertEquals(1.5, storedMeasure(1.5))
    }

    @Test
    fun record_isTrimmed_andKeepsOperationalOnlyWhenRejected() {
        val sent = VisitRecordDto(
            pressureBar = 5.123, powderBatch = " L1 ", conditionsNote = "  ", observations = "ok\n",
            rejections = listOf(RejectionDto("R1", component = " valve ", description = "")),
            result = VisitResult.APPROVED, operationalOnSite = true,
        )

        assertEquals(
            VisitRecordDto(
                pressureBar = 5.12, powderBatch = "L1", observations = "ok",
                rejections = listOf(RejectionDto("R1", component = "valve")), result = VisitResult.APPROVED,
            ),
            sent.normalised(),
        )
        assertEquals(false, sent.copy(result = VisitResult.REJECTED, operationalOnSite = false).normalised().operationalOnSite)
    }
}
