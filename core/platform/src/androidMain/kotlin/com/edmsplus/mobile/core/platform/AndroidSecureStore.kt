package com.edmsplus.mobile.core.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64

/**
 * AES-256-GCM with a non-exportable Android Keystore key. The entry name is bound in as associated data,
 * so ciphertexts can't be swapped between keys. Stored as base64(iv + ciphertext) in private preferences.
 * Replaces the deprecated EncryptedSharedPreferences.
 */
internal class AndroidSecureStore(context: Context) : SecureStore {
    private val prefs = context.getSharedPreferences("edms_secure", Context.MODE_PRIVATE)
    private val lock = Any()

    override fun get(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try {
            decrypt(key, Base64.decode(stored))
        } catch (_: GeneralSecurityException) {
            discard(key)
        } catch (_: ProviderException) {
            discard(key)
        } catch (_: IllegalArgumentException) {
            discard(key)
        }
    }

    override fun put(key: String, value: String): SecureWrite = try {
        prefs.edit().putString(key, Base64.encode(encrypt(key, value))).apply()
        SecureWrite.Saved
    } catch (_: GeneralSecurityException) {
        SecureWrite.Failed
    } catch (_: ProviderException) {
        SecureWrite.Failed
    }

    override fun remove(key: String) = prefs.edit().remove(key).apply()

    override fun clear() = prefs.edit().clear().apply()

    /** The key was invalidated (lock screen removed, restore on another device): the entry can never be read again. */
    private fun discard(key: String): String? {
        remove(key)
        return null
    }

    private fun encrypt(key: String, value: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        cipher.updateAAD(key.toByteArray())
        return cipher.iv + cipher.doFinal(value.toByteArray())
    }

    private fun decrypt(key: String, data: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES))
        cipher.updateAAD(key.toByteArray())
        return String(cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES))
    }

    private fun secretKey(): SecretKey = synchronized(lock) {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "edms_secure_store_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
