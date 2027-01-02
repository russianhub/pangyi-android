package app.pangyi.android

import app.pangyi.android.core.SecureTokenVault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.KeyGenerator

class SecureTokenVaultTest {

    private fun generateAes256Key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun encryptAndDecryptRoundTripWithUniqueRandomIv() {
        val key = generateAes256Key()
        val token = "py_live_bearer_token_9f8a7b6c5d4e3f2a"

        val enc1 = requireNotNull(SecureTokenVault.encryptWithKey(key, token))
        val enc2 = requireNotNull(SecureTokenVault.encryptWithKey(key, token))

        assertTrue(SecureTokenVault.isEncrypted(enc1))
        assertTrue(SecureTokenVault.isEncrypted(enc2))
        assertFalse(enc1.contains(token))
        assertNotEquals("Each encryption must use a fresh randomized IV", enc1, enc2)

        assertEquals(token, SecureTokenVault.decryptWithKey(key, enc1))
        assertEquals(token, SecureTokenVault.decryptWithKey(key, enc2))
    }

    @Test
    fun tamperedCiphertextWrongKeyAndMalformedPayloadsFailClosed() {
        val key1 = generateAes256Key()
        val key2 = generateAes256Key()
        val encoded = requireNotNull(SecureTokenVault.encryptWithKey(key1, "secret_jwt_payload"))

        // Wrong key must fail closed
        assertNull(SecureTokenVault.decryptWithKey(key2, encoded))

        // Tampered byte in ciphertext/tag must fail GCM authentication
        val raw = Base64.getDecoder().decode(encoded.removePrefix(SecureTokenVault.PREFIX_V1))
        raw[raw.lastIndex] = (raw[raw.lastIndex].toInt() xor 0xFF).toByte()
        val tampered = SecureTokenVault.PREFIX_V1 + Base64.getEncoder().encodeToString(raw)
        assertNull(SecureTokenVault.decryptWithKey(key1, tampered))

        // Truncated payload or invalid Base64 or missing prefix must fail closed
        assertNull(SecureTokenVault.decryptWithKey(key1, SecureTokenVault.PREFIX_V1 + "AAAA"))
        assertNull(SecureTokenVault.decryptWithKey(key1, SecureTokenVault.PREFIX_V1 + "!!!not-base64!!!"))
        assertNull(SecureTokenVault.decryptWithKey(key1, "plain_unprefixed_token"))
    }

    @Test
    fun legacyPlaintextTokenPassesThroughOnDecryptForSeamlessUpgrade() {
        val legacy = "legacy_v395_bearer_token"
        assertFalse(SecureTokenVault.isEncrypted(legacy))
        assertEquals(legacy, SecureTokenVault.decryptToken(legacy))
        assertEquals("", SecureTokenVault.decryptToken("   "))
    }
}
