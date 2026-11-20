package com.ricardofrango.firebook.visits

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Where a maintenance visit is in its life (REQUIREMENTS section 7). */
@Serializable
enum class VisitStatus {
    /** Open: the technician is verifying the extinguishers. */
    @SerialName("in_progress") IN_PROGRESS,

    /** Concluded and signed on site; a coordinator or an administrator validates it next. */
    @SerialName("submitted") SUBMITTED,

    /** Validated: the registry follows it, and nothing in it can change. */
    @SerialName("validated") VALIDATED,
}

@Serializable
enum class WorkshopKind {
    @SerialName("fixed") FIXED,
    @SerialName("mobile") MOBILE,
}

/** An answer to a verification (REQUIREMENTS section 7.3). Unanswered is "por verificar". */
@Serializable
enum class CheckValue {
    @SerialName("yes") YES,
    @SerialName("no") NO,
    @SerialName("not_applicable") NOT_APPLICABLE,
}

/** The 13 verifications of the company's report, in its order (REQUIREMENTS section 7.4). */
@Serializable
enum class CheckCode {
    @SerialName("CV") CV,
    @SerialName("MD") MD,
    @SerialName("PQ") PQ,
    @SerialName("VM") VM,
    @SerialName("TP") TP,
    @SerialName("SU") SU,
    @SerialName("IF") IF,
    @SerialName("BA") BA,
    @SerialName("ES") ES,
    @SerialName("SE") SE,
    @SerialName("TC") TC,
    @SerialName("CE") CE,
    @SerialName("ME") ME,
}

/** Installation conditions of an extinguisher, separate from its maintenance (REQUIREMENTS section 7.5.2). */
@Serializable
enum class ConditionCode {
    @SerialName("in_registered_place") IN_REGISTERED_PLACE,
    @SerialName("visible_and_accessible") VISIBLE_AND_ACCESSIBLE,
    @SerialName("unobstructed") UNOBSTRUCTED,
    @SerialName("signage") SIGNAGE,
    @SerialName("support") SUPPORT,
    @SerialName("installation_height") INSTALLATION_HEIGHT,
    @SerialName("suits_risk") SUITS_RISK,
    @SerialName("undamaged") UNDAMAGED,

    /** The one where "yes" is the finding: the location changed since the last visit. */
    @SerialName("location_changed") LOCATION_CHANGED;

    /** Whether [value] is a non-conformity, which needs an observation. */
    fun isNonConforming(value: CheckValue): Boolean =
        if (this == LOCATION_CHANGED) value == CheckValue.YES else value == CheckValue.NO
}

/** Operations done to an extinguisher (REQUIREMENTS section 7.5). */
@Serializable
enum class VisitOperation {
    @SerialName("annual_maintenance") ANNUAL_MAINTENANCE,
    @SerialName("charge") CHARGE,
    @SerialName("hydraulic_test") HYDRAULIC_TEST,
    @SerialName("parts_replaced") PARTS_REPLACED,
    @SerialName("recharge") RECHARGE,
    @SerialName("other") OTHER,
}

/** APV or REJ. */
@Serializable
enum class VisitResult {
    @SerialName("approved") APPROVED,
    @SerialName("rejected") REJECTED,
}

/** Ways to account for an extinguisher without verifying it ("Saídas rápidas"). */
@Serializable
enum class QuickOutcome {
    @SerialName("not_found") NOT_FOUND,
    @SerialName("inaccessible") INACCESSIBLE,
    @SerialName("removed_to_workshop") REMOVED_TO_WORKSHOP,

    /** Replaced by another extinguisher of the visit, linking both in the registry. */
    @SerialName("replaced") REPLACED,
}

/** What to do about a rejection reason. */
@Serializable
enum class RecommendedAction {
    @SerialName("repair") REPAIR,
    @SerialName("charge") CHARGE,
    @SerialName("hydraulic_test") HYDRAULIC_TEST,
    @SerialName("replace") REPLACE,
    @SerialName("scrap") SCRAP,
}

/** An extinguisher's state in a visit (REQUIREMENTS section 7.6), worked out from what was recorded. */
@Serializable
enum class VisitExtinguisherStatus {
    /** Nothing recorded yet. */
    @SerialName("planned") PLANNED,

    /** Something recorded, but no result or outcome yet. */
    @SerialName("verified") VERIFIED,
    @SerialName("approved") APPROVED,
    @SerialName("rejected") REJECTED,
    @SerialName("not_found") NOT_FOUND,
    @SerialName("inaccessible") INACCESSIBLE,
    @SerialName("removed_to_workshop") REMOVED_TO_WORKSHOP,
    @SerialName("replaced") REPLACED;

    /** Still to verify: concluding is blocked while any extinguisher is. */
    val pending: Boolean get() = this == PLANNED || this == VERIFIED
}

/** Why a visit cannot be concluded yet, per extinguisher. */
@Serializable
enum class VisitBlockerKind {
    /** No result and no quick outcome. */
    @SerialName("unverified") UNVERIFIED,

    /** A result with verifications still "por verificar". */
    @SerialName("missing_checks") MISSING_CHECKS,

    /** REJ without a rejection reason. */
    @SerialName("missing_rejection_reason") MISSING_REJECTION_REASON,

    /** A non-conforming installation condition without an observation. */
    @SerialName("missing_conditions_note") MISSING_CONDITIONS_NOTE,
}
