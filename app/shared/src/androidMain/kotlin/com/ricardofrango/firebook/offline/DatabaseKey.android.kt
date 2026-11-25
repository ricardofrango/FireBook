package com.ricardofrango.firebook.offline

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The passphrase of the encrypted offline database: 32 random bytes, generated once and kept in app-private
 * preferences wrapped by an AES-GCM key from the Android Keystore (like KeystoreTokenStorage).
 * The wrapping key never leaves the Keystore.
 *
 * A stored key that cannot be unwrapped (the Keystore key is gone or invalidated, or the stored value is damaged)
 * throws [DatabaseKeyLostException]; [openOfflineDatabase] then starts over with a new key.
 */
class DatabaseKey(context: Context) : DatabaseKeySource {

    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    override fun get(): ByteArray {
        read()?.let { return it }
        val fresh = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKeyOrNull() ?: generateWrappingKey())
        val wrapped = cipher.iv + cipher.doFinal(fresh)
        // commit(), not apply(): the key must be on disk before the database is created with it
        check(preferences.edit().putString(KEY_WRAPPED, Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit()) {
            "Could not store the offline database key"
        }
        return fresh
    }

    @Synchronized
    override fun delete() {
        check(preferences.edit().remove(KEY_WRAPPED).commit()) { "Could not remove the offline database key" }
        keyStore().deleteEntry(KEY_ALIAS)
    }

    private fun read(): ByteArray? {
        val stored = preferences.getString(KEY_WRAPPED, null) ?: return null
        try {
            val wrappingKey = wrappingKeyOrNull()
                ?: throw DatabaseKeyLostException("The Keystore key that wraps the offline database key is gone")
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        } catch (e: AEADBadTagException) {
            throw DatabaseKeyLostException("The offline database key does not unwrap", e)
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw DatabaseKeyLostException("The Keystore key was invalidated", e)
        } catch (e: UnrecoverableKeyException) {
            throw DatabaseKeyLostException("The Keystore key cannot be recovered", e)
        } catch (e: IllegalArgumentException) {
            // Damaged stored value: bad Base64, or too short for the IV and tag
            throw DatabaseKeyLostException("The stored offline database key is damaged", e)
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun wrappingKeyOrNull(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    private fun generateWrappingKey(): SecretKey {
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
        const val KEY_ALIAS = "firebook_offline_database"
        const val PREFERENCES = "firebook_offline_database"
        const val KEY_WRAPPED = "wrapped_key"
        const val KEY_BYTES = 32
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
