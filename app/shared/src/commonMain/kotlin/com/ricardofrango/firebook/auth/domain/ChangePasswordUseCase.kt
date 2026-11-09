package com.ricardofrango.firebook.auth.domain

/** Validates the change password form and replaces the signed-in user's password. */
class ChangePasswordUseCase(private val repository: AuthRepository) {

    suspend operator fun invoke(currentPassword: String, newPassword: String, confirmation: String): ChangePasswordResult {
        if (newPassword.length < PASSWORD_MIN_LENGTH) return ChangePasswordResult.TooShort
        if (newPassword != confirmation) return ChangePasswordResult.Mismatch
        if (newPassword == currentPassword) return ChangePasswordResult.SameAsCurrent
        return repository.changePassword(currentPassword, newPassword)
    }
}
