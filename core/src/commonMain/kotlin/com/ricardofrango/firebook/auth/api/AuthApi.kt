package com.ricardofrango.firebook.auth.api

import com.ricardofrango.firebook.auth.Role
import kotlinx.serialization.Serializable

// Request and response bodies of the /auth endpoints, shared by the server and the apps.

/** Body of `POST /auth/login`. */
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/** Body of `POST /auth/refresh`. */
@Serializable
data class RefreshRequest(
    val refreshToken: String,
)

/**
 * Tokens returned by login and refresh.
 *
 * The access token goes in the `Authorization: Bearer` header of every request. The refresh token
 * is used once to get a new pair; it is replaced on every refresh.
 */
@Serializable
data class AuthResponse(
    val accessToken: String,
    val accessTokenExpiresInSeconds: Long,
    val refreshToken: String,
    val refreshTokenExpiresInSeconds: Long,
    val user: UserResponse,
)

/**
 * The signed-in user, returned by login, refresh, and `GET /auth/me`.
 *
 * While [mustChangePassword] is true the user has a temporary password: the app must ask for a new one
 * (`POST /auth/change-password`), and other protected routes answer `403 password_change_required`.
 */
@Serializable
data class UserResponse(
    val id: String,
    val email: String,
    val name: String,
    /**
     * One profile, for app versions that know a single one: the first in the order of [Role], with technician in charge
     * sent as coordinator (the same permissions), because those versions cannot read it. Read [roles] instead.
     */
    val role: Role,
    val mustChangePassword: Boolean = false,
    /** True when the user saved their own signature. */
    val hasSignature: Boolean = false,
    /** The user's saved signature as SVG path data (600×200 box), or null. */
    val signature: String? = null,
    /** Every profile of the user; empty only in a response from a server older than the several-profiles change. */
    val roles: Set<Role> = emptySet(),
)

/**
 * Body of `PUT /auth/me/signature`: the user's own signature as SVG path data, drawn in a 600×200 box. Refused with
 * `403 password_change_required` while the user has a temporary password, which an administrator knows.
 */
@Serializable
data class SaveSignatureRequest(
    val signature: String,
)

/** Body of `POST /auth/change-password`. */
@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
) {
    override fun toString() = "ChangePasswordRequest(***)"
}

/** Body of every error response. [code] is stable and meant for the apps; [message] is for people. */
@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
)

/** Values of [ErrorResponse.code]. */
object ErrorCodes {
    const val INVALID_REQUEST = "invalid_request"
    const val INVALID_CREDENTIALS = "invalid_credentials"
    const val TOO_MANY_ATTEMPTS = "too_many_attempts"
    const val INVALID_REFRESH_TOKEN = "invalid_refresh_token"
    const val UNAUTHORIZED = "unauthorized"
    const val FORBIDDEN = "forbidden"

    /** The user still has a temporary password; only `GET /auth/me`, `/auth/change-password`, and `/auth/logout` work. */
    const val PASSWORD_CHANGE_REQUIRED = "password_change_required"
    const val WRONG_PASSWORD = "wrong_password"

    /** The new password does not have 12 to 256 characters. */
    const val INVALID_PASSWORD = "invalid_password"
    const val SAME_PASSWORD = "same_password"

    // User management (/users)
    const val NOT_FOUND = "not_found"
    const val INVALID_EMAIL = "invalid_email"
    const val INVALID_NAME = "invalid_name"
    const val EMAIL_IN_USE = "email_in_use"

    /** Administrators cannot change their own profile, deactivate themselves, or reset their own password. */
    const val OWN_ACCOUNT = "own_account"
    const val LAST_ADMINISTRATOR = "last_administrator"

    // Customers and installations
    const val CUSTOMER_NUMBER_IN_USE = "customer_number_in_use"
    const val INVALID_CUSTOMER_NUMBER = "invalid_customer_number"
    const val INVALID_TAX_NUMBER = "invalid_tax_number"
    const val INVALID_POSTAL_CODE = "invalid_postal_code"
    const val INVALID_CONTACT = "invalid_contact"
    const val INVALID_COORDINATES = "invalid_coordinates"
    const val INVALID_MONTH = "invalid_month"
    const val INVALID_TECHNICIAN = "invalid_technician"

    /** A text field is longer than allowed. */
    const val TEXT_TOO_LONG = "text_too_long"

    // Extinguishers
    const val INVALID_EXTINGUISHER_NUMBER = "invalid_extinguisher_number"
    const val EXTINGUISHER_NUMBER_IN_USE = "extinguisher_number_in_use"
    const val SERIAL_NUMBER_IN_USE = "serial_number_in_use"
    const val MISSING_AGENT_DESCRIPTION = "missing_agent_description"

    /** A number (capacity, pressure, weight) is out of range, or a capacity has no unit. */
    const val INVALID_MEASURE = "invalid_measure"

    /** A date is in the future, or not a date. */
    const val INVALID_DATE = "invalid_date"

    /** The last hydraulic test or charge is before the manufacturing date. */
    const val DATE_BEFORE_MANUFACTURE = "date_before_manufacture"
    const val MISSING_REASON = "missing_reason"

    /** The registry change does not apply to the extinguisher's status (for example reactivating a scrapped one). */
    const val INVALID_STATUS_CHANGE = "invalid_status_change"
    const val INVALID_REPLACEMENT = "invalid_replacement"
    const val INVALID_DESTINATION = "invalid_destination"

    // Photos and files
    /** Larger than allowed (10 MB for photos). */
    const val FILE_TOO_LARGE = "file_too_large"

    /** Not a JPEG, PNG, or WebP image. */
    const val UNSUPPORTED_FILE_TYPE = "unsupported_file_type"

    /** The file storage could not be reached; try again. */
    const val STORAGE_UNAVAILABLE = "storage_unavailable"

    // Maintenance visits
    /** The installation already has a visit in progress. */
    const val VISIT_IN_PROGRESS = "visit_in_progress"

    /** The visit was already submitted and can no longer change. */
    const val VISIT_NOT_IN_PROGRESS = "visit_not_in_progress"

    /** The workshop does not exist or is not active. */
    const val INVALID_WORKSHOP = "invalid_workshop"

    /** What was recorded for an extinguisher contradicts itself (for example APV with a blocking rejection reason). */
    const val INVALID_VISIT_RECORD = "invalid_visit_record"

    /** Extinguishers are still to verify; the visit's `blockers` say which. */
    const val VISIT_INCOMPLETE = "visit_incomplete"

    /** The maintenance technician's or the customer's signature, or the customer's name, is missing. */
    const val MISSING_SIGNATURE = "missing_signature"

    /** A saved signature is longer than allowed. */
    const val SIGNATURE_TOO_LONG = "signature_too_long"

    /** A chosen technician in charge or coordinator is not an active user of that profile with a saved signature. */
    const val INVALID_SIGNER = "invalid_signer"

    /** Validating or correcting a visit that is not awaiting validation. */
    const val VISIT_NOT_SUBMITTED = "visit_not_submitted"

    /** The extinguisher's record changed since the version sent in `If-Match`. */
    const val VISIT_CHANGED = "visit_changed"

    /** The extinguisher is registered in another installation (see ExtinguisherElsewhereResponse). */
    const val EXTINGUISHER_IN_OTHER_INSTALLATION = "extinguisher_in_other_installation"
}
