package app.pangyi.android.core

import java.net.HttpURLConnection
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Signs outbound API requests using `PY-HMAC-V1` (HKDF-SHA256 derived key + HMAC-SHA256),
 * byte-for-byte identical to iOS `PangyiRequestSigner.swift` and Cloudflare Worker `security_guard.mjs`.
 *
 * Headers attached:
 * - `X-PY-Client`: `android-v2`
 * - `X-PY-Timestamp`: Unix epoch seconds
 * - `X-PY-Nonce`: 32 lowercase hex characters (16 random bytes)
 * - `X-PY-Signature`: HMAC-SHA256(key, "METHOD\nPATHNAME\nTIMESTAMP\nNONCE\nSHA256_HEX(BODY)")
 */
object PangyiRequestSigner {
    const val CLIENT_HEADER = "X-PY-Client"
    const val TIMESTAMP_HEADER = "X-PY-Timestamp"
    const val NONCE_HEADER = "X-PY-Nonce"
    const val SIGNATURE_HEADER = "X-PY-Signature"
    const val CLIENT_ID = "android-v2"

    private val SHARD_A = intArrayOf(0x9E, 0x69, 0xD7, 0xCA, 0x62, 0x39, 0x26, 0xEC)
    private val SHARD_B = intArrayOf(0x1C, 0xE7, 0xC6, 0x1E, 0xEC, 0x9F, 0x7A, 0x31)
    private val SHARD_C = intArrayOf(0x4D, 0xA8, 0x2B, 0x75, 0x9E, 0xD3, 0x64, 0x18)
    private val SHARD_D = intArrayOf(0xF1, 0x82, 0x3E, 0x5B, 0x20, 0x77, 0xC9, 0x4A)

    private val HKDF_SALT = "py.api.hmac.v1.salt".toByteArray(Charsets.UTF_8)
    private val HKDF_INFO = "com.pangyi.ios.api.hmac.v1".toByteArray(Charsets.UTF_8)
    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedDerivedKey: ByteArray? = null

    internal fun reconstructMasterSeed(): ByteArray {
        val shards = arrayOf(SHARD_A, SHARD_B, SHARD_C, SHARD_D)
        val out = ByteArray(32)
        var pos = 0
        for (s in shards.indices) {
            val shard = shards[s]
            for (o in shard.indices) {
                val globalIdx = s * 8 + o
                val mask = ((globalIdx * 0x5D) and 0xFF) xor ((0xA7 + s * 0x1F) and 0xFF)
                out[pos++] = ((shard[o] xor mask) and 0xFF).toByte()
            }
        }
        return out
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    /**
     * RFC 5869 HKDF-SHA256 (32-byte output).
     */
    internal fun deriveSigningKey(customSeed: ByteArray? = null): ByteArray {
        if (customSeed == null) {
            cachedDerivedKey?.let { return it }
        }
        val ikm = customSeed ?: reconstructMasterSeed()
        val prk = hmacSha256(HKDF_SALT, ikm)
        val infoWithCounter = ByteArray(HKDF_INFO.size + 1)
        System.arraycopy(HKDF_INFO, 0, infoWithCounter, 0, HKDF_INFO.size)
        infoWithCounter[HKDF_INFO.size] = 0x01
        val okm = hmacSha256(prk, infoWithCounter)
        if (customSeed == null) {
            cachedDerivedKey = okm
        }
        return okm
    }

    fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            if (v < 0x10) sb.append('0')
            sb.append(Integer.toHexString(v))
        }
        return sb.toString()
    }

    fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return bytesToHex(digest)
    }

    fun generateNonce(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytesToHex(bytes)
    }

    fun computeSignature(
        method: String,
        pathname: String,
        timestamp: String,
        nonce: String,
        body: ByteArray = ByteArray(0),
        customSeed: ByteArray? = null
    ): String {
        val cleanPath = pathname.substringBefore('?').ifEmpty { "/" }
        val bodyHash = sha256Hex(body)
        val canonical = "${method.uppercase()}\n$cleanPath\n$timestamp\n$nonce\n$bodyHash"
        val key = deriveSigningKey(customSeed)
        val mac = hmacSha256(key, canonical.toByteArray(Charsets.UTF_8))
        return bytesToHex(mac)
    }

    fun sign(
        connection: HttpURLConnection,
        bodyBytes: ByteArray = ByteArray(0),
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        nonce: String = generateNonce()
    ) {
        val method = (connection.requestMethod ?: "GET").uppercase()
        val pathname = connection.url.path.ifEmpty { "/" }
        val ts = nowEpochSeconds.toString()
        val sig = computeSignature(
            method = method,
            pathname = pathname,
            timestamp = ts,
            nonce = nonce,
            body = bodyBytes
        )
        connection.setRequestProperty(CLIENT_HEADER, CLIENT_ID)
        connection.setRequestProperty(TIMESTAMP_HEADER, ts)
        connection.setRequestProperty(NONCE_HEADER, nonce)
        connection.setRequestProperty(SIGNATURE_HEADER, sig)
    }
}
