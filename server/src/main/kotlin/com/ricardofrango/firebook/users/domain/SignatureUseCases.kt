package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import java.time.Clock
import java.util.UUID

/**
 * A user saves their own signature (SVG path data, 600×200 box), or replaces it. Nobody else can set it. The same
 * rule as a visit's signatures: not blank once trimmed.
 */
class SaveOwnSignatureUseCase(private val users: UserRepository, private val clock: Clock) {
    sealed interface Result {
        data object Saved : Result
        data object Missing : Result
        data object NotFound : Result
    }

    operator fun invoke(userId: UUID, signature: String): Result {
        val cleaned = signature.trim()
        if (cleaned.isEmpty()) return Result.Missing
        val user = users.findById(userId) ?: return Result.NotFound
        users.update(user.copy(signature = cleaned), clock.instant())
        return Result.Saved
    }
}

/** Who can sign a visit as technician in charge and as coordinator: the active users of that profile with a saved signature. */
class ListSignersUseCase(private val users: UserRepository) {
    data class Signers(val techniciansInCharge: List<User>, val coordinators: List<User>)

    operator fun invoke(): Signers {
        val signers = users.findAll().filter { it.active && !it.signature.isNullOrBlank() }
        return Signers(
            techniciansInCharge = signers.filter { it.role == Role.TECHNICIAN_IN_CHARGE },
            coordinators = signers.filter { it.role == Role.COORDINATOR_TECHNICIAN },
        )
    }
}
