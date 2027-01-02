package app.pangyi.android.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for persisting cloud Bearer tokens
 * inside DataStore without writing plaintext credentials to disk.
 *
 * Legacy plaintext tokens from earlier app versions are accepted transparently on read
 * and lazily upgraded to encrypted `enc:v1:` form on startup or next login.
 */
object SecureTokenVault {
    const val PREFIX_V1 = "enc:v1:"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "pangyi_cloud_auth_token_aes256_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8

    private val keyLock = Any()

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX_V1)

    /**
     * Encrypts [plaintext] using the Android Keystore AES-256-GCM key.
     * Returns an empty string for blank inputs, or the existing payload if already encrypted.
     */
    fun encryptToken(plaintext: String): String {
        val clean = plaintext.trim()
        if (clean.isEmpty()) return ""
        if (isEncrypted(clean)) return clean
        val key = getOrCreateAndroidKeystoreKey() ?: return clean
        return encryptWithKey(key, clean) ?: clean
    }

    /**
     * Decrypts an `enc:v1:` payload using the Android Keystore key.
     * - Encrypted payloads fail closed to `""` on tampering, corruption, or missing key.
     * - Legacy plaintext tokens are returned as-is for seamless upgrade migration.
     */
    fun decryptToken(stored: String): String {
        val clean = stored.trim()
        if (clean.isEmpty()) return ""
        if (!isEncrypted(clean)) return clean
        val key = loadExistingAndroidKeystoreKey() ?: return ""
        return decryptWithKey(key, clean) ?: ""
    }

    /**
     * Pure AES-GCM encryption helper (JVM-testable without AndroidKeyStore).
     * Relies on the JCA provider's randomized IV generation so it is compatible with
     * AndroidKeyStore's `setRandomizedEncryptionRequired(true)`.
     */
    internal fun encryptWithKey(secretKey: SecretKey, plaintext: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        if (iv == null || iv.size != GCM_IV_BYTES) return null
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        PREFIX_V1 + Base64.getEncoder().encodeToString(combined)
    }.getOrNull()

    /**
     * Pure AES-GCM authenticated decryption helper (fail-closed: returns `null` on any
     * malformed prefix, invalid Base64, truncated IV/tag, wrong key, or AEAD mismatch).
     */
    internal fun decryptWithKey(secretKey: SecretKey, encoded: String): String? = runCatching {
        if (!encoded.startsWith(PREFIX_V1)) return null
        val payloadB64 = encoded.removePrefix(PREFIX_V1)
        if (payloadB64.isEmpty()) return null
        val combined = Base64.getDecoder().decode(payloadB64)
        if (combined.size < GCM_IV_BYTES + GCM_TAG_BYTES) return null
        val iv = combined.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    private fun loadExistingAndroidKeystoreKey(): SecretKey? = synchronized(keyLock) {
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER)
            ks.load(null)
            ks.getKey(KEY_ALIAS, null) as? SecretKey
        }.getOrNull()
    }

    private fun getOrCreateAndroidKeystoreKey(): SecretKey? = synchronized(keyLock) {
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER)
            ks.load(null)
            (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }
}
