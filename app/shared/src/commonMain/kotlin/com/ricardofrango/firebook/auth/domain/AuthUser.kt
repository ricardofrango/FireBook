package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role

/**
 * The signed-in user, as returned by the server.
 *
 * @property roles Every profile of the user (at least one). What the user may do is the union of what each allows.
 * @property email Empty for a user restored from the stored session after a restart, until the server answers.
 * @property mustChangePassword True while the user has a temporary password from an administrator. The app
 * shows only the change password screen until they choose their own.
 * @property hasSignature True when the user saved their own signature ("A minha assinatura").
 * @property signature The saved signature as SVG path data (600×200 box). Kept with the stored session, so it is known
 * after a restart with no connection.
 */
data class AuthUser(
    val id: String,
    val email: String,
    val name: String,
    val roles: Set<Role>,
    val mustChangePassword: Boolean = false,
    val hasSignature: Boolean = false,
    val signature: String? = null,
) {
    /** True when at least one of the user's profiles is in [profiles]. */
    fun holdsAny(profiles: Set<Role>): Boolean = roles.any { it in profiles }
}

/** Profiles that carry out maintenance visits, as the server allows (REQUIREMENTS section 7). */
val MAINTENANCE_PROFILES = setOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)

/** Profiles that correct and validate submitted visits, as the server allows (REQUIREMENTS sections 3.1 and 3.2). */
val VALIDATION_PROFILES = setOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)

/** Profiles whose users are technicians in the field (their own visits are shown by default). */
val TECHNICIAN_PROFILES = setOf(Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)
