package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import java.time.Clock
import java.util.UUID

/** Longest saved signature, in characters of path data; a hand-drawn one is a few thousand. */
const val MAX_SIGNATURE_LENGTH = 200_000

/**
 * A user saves their own signature (SVG path data, 600×200 box), or replaces it. Nobody else can set it. The same
 * rule as a visit's signatures: not blank once trimmed.
 */
class SaveOwnSignatureUseCase(private val users: UserRepository, private val clock: Clock) {
    sealed interface Result {
        data object Saved : Result
        data object Missing : Result
        data object TooLong : Result
        data object NotFound : Result
    }

    operator fun invoke(userId: UUID, signature: String): Result {
        val cleaned = signature.trim()
        if (cleaned.isEmpty()) return Result.Missing
        if (cleaned.length > MAX_SIGNATURE_LENGTH) return Result.TooLong
        if (users.findById(userId) == null) return Result.NotFound
        // Only the signature changes, so this never undoes an administrator's edit made at the same time
        users.updateSignature(userId, cleaned, clock.instant())
        return Result.Saved
    }
}

/** Whether this user can be chosen to sign a visit as [role]: active, holding that profile, with a saved signature. */
fun User.canSignAs(role: Role): Boolean = active && role in roles && !signature.isNullOrBlank()

/** Who can sign a visit as technician in charge and as coordinator: the active users of that profile with a saved signature. */
class ListSignersUseCase(private val users: UserRepository) {
    data class Signers(val techniciansInCharge: List<User>, val coordinators: List<User>)

    operator fun invoke(): Signers {
        val all = users.findAll()
        return Signers(
            techniciansInCharge = all.filter { it.canSignAs(Role.TECHNICIAN_IN_CHARGE) },
            coordinators = all.filter { it.canSignAs(Role.COORDINATOR_TECHNICIAN) },
        )
    }
}
