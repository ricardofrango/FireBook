package com.ricardofrango.firebook.visits

/**
 * The extinguisher's state in the visit (REQUIREMENTS section 7.6). [recordedAnything] is true when anything other
 * than the operations was recorded: those come pre-filled from the plan, so they alone do not make it verified.
 */
fun extinguisherStatus(result: VisitResult?, outcome: QuickOutcome?, recordedAnything: Boolean): VisitExtinguisherStatus = when {
    outcome == QuickOutcome.NOT_FOUND -> VisitExtinguisherStatus.NOT_FOUND
    outcome == QuickOutcome.INACCESSIBLE -> VisitExtinguisherStatus.INACCESSIBLE
    outcome == QuickOutcome.REMOVED_TO_WORKSHOP -> VisitExtinguisherStatus.REMOVED_TO_WORKSHOP
    outcome == QuickOutcome.REPLACED -> VisitExtinguisherStatus.REPLACED
    result == VisitResult.APPROVED -> VisitExtinguisherStatus.APPROVED
    result == VisitResult.REJECTED -> VisitExtinguisherStatus.REJECTED
    !recordedAnything -> VisitExtinguisherStatus.PLANNED
    else -> VisitExtinguisherStatus.VERIFIED
}

/** What still keeps an extinguisher from letting the visit conclude, with how many verifications are missing. */
fun recordBlockers(
    result: VisitResult?,
    outcome: QuickOutcome?,
    answeredChecks: Set<CheckCode>,
    conditions: Map<ConditionCode, CheckValue>,
    conditionsNote: String?,
    rejectionCount: Int,
): List<Pair<VisitBlockerKind, Int>> = buildList {
    if (outcome != null) return@buildList
    if (result == null) {
        add(VisitBlockerKind.UNVERIFIED to 1)
        return@buildList
    }
    val missing = CheckCode.entries.count { it !in answeredChecks }
    if (missing > 0) add(VisitBlockerKind.MISSING_CHECKS to missing)
    if (result == VisitResult.REJECTED && rejectionCount == 0) add(VisitBlockerKind.MISSING_REJECTION_REASON to 1)
    if (conditions.any { (code, value) -> code.isNonConforming(value) } && conditionsNote.isNullOrBlank()) {
        add(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1)
    }
}
