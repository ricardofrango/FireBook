package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.extinguishers.domain.parseDecimal
import com.ricardofrango.firebook.presentation.common.formatDecimal
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitRecord
import kotlin.time.Instant

/** The steps of one extinguisher on phones; wide screens show them all at once. */
enum class RecordStep { IDENTIFICATION, MEASURES, CHECKS_FIRST, CHECKS_SECOND, CONDITIONS, RESULT, REJECTIONS }

/** The 13 verifications in two blocks, as they fit a phone screen. */
val FIRST_CHECKS: List<CheckCode> = CheckCode.entries.take(7)
val SECOND_CHECKS: List<CheckCode> = CheckCode.entries.drop(7)

/** Measures typed as text until saved: decimals with a comma, dates as "dd/mm/aaaa". */
data class MeasureTexts(
    val pressureBar: String = "",
    val finalWeightKg: String = "",
    val powderBatch: String = "",
    val lastHydraulicTestOn: String = "",
    val lastChargeOn: String = "",
) {
    val pressureInvalid: Boolean get() = pressureBar.isNotBlank() && parseDecimal(pressureBar)?.takeIf { it >= 0 } == null
    val weightInvalid: Boolean get() = finalWeightKg.isNotBlank() && parseDecimal(finalWeightKg)?.takeIf { it >= 0 } == null
    val valid: Boolean get() = !pressureInvalid && !weightInvalid

    /** [record] with these measures. */
    fun applyTo(record: VisitRecord) = record.copy(
        pressureBar = parseDecimal(pressureBar),
        finalWeightKg = parseDecimal(finalWeightKg),
        powderBatch = powderBatch.trim().takeIf { it.isNotEmpty() },
        lastHydraulicTestOn = CalendarDate.parse(lastHydraulicTestOn),
        lastChargeOn = CalendarDate.parse(lastChargeOn),
    )

    companion object {
        fun of(record: VisitRecord) = MeasureTexts(
            pressureBar = record.pressureBar?.let(::formatDecimal).orEmpty(),
            finalWeightKg = record.finalWeightKg?.let(::formatDecimal).orEmpty(),
            powderBatch = record.powderBatch.orEmpty(),
            lastHydraulicTestOn = record.lastHydraulicTestOn?.format().orEmpty(),
            lastChargeOn = record.lastChargeOn?.format().orEmpty(),
        )
    }
}

sealed interface VisitRecordUiState {
    data object Loading : VisitRecordUiState
    data class Error(val error: LoadError) : VisitRecordUiState

    /**
     * One extinguisher of [visit] being filled in: [draft] and [measures] are what is on screen; [savedAt] when it was
     * last saved; [unsent] when the last save could not reach the server and the changes are only on this screen.
     * [canCorrect] is for coordinators and administrators, who correct a submitted visit before validating it.
     */
    data class Content(
        val visit: Visit,
        val extinguisherId: String,
        val draft: VisitRecord,
        val measures: MeasureTexts,
        val step: RecordStep = RecordStep.IDENTIFICATION,
        val saving: Boolean = false,
        val savedAt: Instant? = null,
        val unsent: Boolean = false,
        val error: VisitError? = null,
        val canCorrect: Boolean = false,
    ) : VisitRecordUiState {
        val extinguisher: VisitExtinguisher get() = visit.extinguishers.first { it.id == extinguisherId }

        /** The visit awaits validation and this user may correct it. */
        val correcting: Boolean get() = canCorrect && visit.status == VisitStatus.SUBMITTED

        /** A replacement changed the registry when it was recorded, so its record stays as it is. */
        val replaced: Boolean get() = extinguisher.record.outcome == QuickOutcome.REPLACED

        val editable: Boolean get() = visit.status == VisitStatus.IN_PROGRESS || (correcting && !replaced)

        /** What is on screen, as it would be saved. */
        val record: VisitRecord get() = measures.applyTo(draft)

        /** The steps for this extinguisher: the rejection reasons only after REJ. */
        val steps: List<RecordStep>
            get() = RecordStep.entries.filter { it != RecordStep.REJECTIONS || draft.result == VisitResult.REJECTED }

        val isLastStep: Boolean get() = step == steps.last()

        /** APV is unavailable while a blocking rejection reason is set. */
        val approveBlocked: Boolean
            get() = draft.rejections.any { r -> visit.rejectionReasons.firstOrNull { it.code == r.reasonCode }?.blocking == true }
    }
}

/** Where to go after the last step: the next extinguisher still to verify, or back to the list when none is left. */
sealed interface RecordDone {
    data class Next(val extinguisherId: String) : RecordDone
    data object BackToList : RecordDone
}
