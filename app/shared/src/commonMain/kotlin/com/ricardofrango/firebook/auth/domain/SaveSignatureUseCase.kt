package com.ricardofrango.firebook.auth.domain

/** Saves the signed-in user's own signature, once drawn; it is used on every maintenance they conclude. */
class SaveSignatureUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(signature: String): SaveSignatureResult {
        if (signature.isBlank()) return SaveSignatureResult.Missing
        return repository.saveSignature(signature)
    }
}
