package com.ricardofrango.firebook.offline

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The passphrase of the encrypted offline database: 32 random bytes, generated once and kept in app-private
 * preferences wrapped by an AES-GCM key from the Android Keystore (like KeystoreTokenStorage).
 * The wrapping key never leaves the Keystore.
 *
 * Reading the stored key is tried [ATTEMPTS] times, since Keystore errors can pass (the service restarting at boot).
 * Only a Keystore that no longer has the wrapping key ([isKeyLost]) throws [DatabaseKeyLostException]; any other
 * failure is thrown as it is and deletes nothing. A key missing from the preferences while the database exists is
 * found by [openOfflineDatabase] through [isStored].
 */
class DatabaseKey(context: Context) : DatabaseKeySource {

    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    override fun get(): ByteArray {
        val stored = preferences.getString(KEY_WRAPPED, null)
        if (stored != null) return retrying(ATTEMPTS, BACKOFF_MILLIS, Thread::sleep) { unwrap(stored) }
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

    override fun isStored(): Boolean = preferences.contains(KEY_WRAPPED)

    @Synchronized
    override fun delete() {
        check(preferences.edit().remove(KEY_WRAPPED).commit()) { "Could not remove the offline database key" }
        keyStore().deleteEntry(KEY_ALIAS)
    }

    private fun unwrap(stored: String): ByteArray {
        val loaded = runCatching { keyStore().getKey(KEY_ALIAS, null) }
        if (isKeyLost(loaded)) throw DatabaseKeyLostException("The Keystore key that wraps the offline database key is gone")
        val wrappingKey = loaded.getOrThrow() as? SecretKey ?: error("The offline database wrapping key is not a secret key")
        val bytes = try {
            Base64.decode(stored, Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException("The stored offline database key is not valid Base64", e)
        }
        check(bytes.size > IV_BYTES + TAG_BYTES) { "The stored offline database key is too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(TAG_BYTES * 8, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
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
        const val TAG_BYTES = 16
        const val ATTEMPTS = 3
        const val BACKOFF_MILLIS = 100L
    }
}
