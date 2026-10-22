package com.ricardofrango.firebook.auth.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.ricardofrango.firebook.network.ApiJson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the session tokens encrypted with an AES-GCM key kept in the Android Keystore.
 * The key never leaves the Keystore; only the encrypted tokens are written to app-private preferences.
 */
class KeystoreTokenStorage(context: Context) : TokenStorage {

    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun read(): SessionTokens? {
        val stored = preferences.getString(KEY_TOKENS, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            val json = cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
            ApiJson.decodeFromString<SessionTokens>(json)
        } catch (e: Exception) {
            // Key removed or data damaged (for example after a backup restore): sign in again
            clear()
            null
        }
    }

    override fun write(tokens: SessionTokens) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(ApiJson.encodeToString(tokens).encodeToByteArray())
        preferences.edit().putString(KEY_TOKENS, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    override fun clear() {
        preferences.edit().remove(KEY_TOKENS).apply()
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "firebook_session_tokens"
        const val PREFERENCES = "firebook_session"
        const val KEY_TOKENS = "tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
