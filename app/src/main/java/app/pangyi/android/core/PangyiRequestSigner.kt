package app.pangyi.android.core

import java.net.HttpURLConnection
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 1:1 Android cryptographic port of iOS `PangyiRequestSigner.swift`
 * and Cloudflare Worker `backend/src/security_guard.mjs` (`PY-HMAC-V1`).
 *
 * Canonical signing string:
 *   METHOD\nPATHNAME\nTIMESTAMP\nNONCE\nSHA256_HEX(RAW_BODY)
 *
 * Key derivation:
 *   RFC 5869 HKDF-SHA256(ikm = reconstructMasterSeed(), salt = "py.api.hmac.v1.salt",
 *                        info = "com.pangyi.ios.api.hmac.v1", length = 32 bytes)
 */
object PangyiRequestSigner {
    const val HEADER_TIMESTAMP = "X-PY-Timestamp"
    const val HEADER_NONCE = "X-PY-Nonce"
    const val HEADER_SIGNATURE = "X-PY-Signature"

    private val SHARD_A = intArrayOf(0x9E, 0x69, 0xD7, 0xCA, 0x62, 0x39, 0x26, 0xEC)
    private val SHARD_B = intArrayOf(0x1C, 0xE7, 0xC6, 0x1E, 0xEC, 0x9F, 0x7A, 0x31)
    private val SHARD_C = intArrayOf(0x4D, 0xA8, 0x2B, 0x75, 0x9E, 0xD3, 0x64, 0x18)
    private val SHARD_D = intArrayOf(0xF1, 0x82, 0x3E, 0x5B, 0x20, 0x77, 0xC9, 0x4A)

    private val HKDF_SALT = "py.api.hmac.v1.salt".toByteArray(Charsets.UTF_8)
    private val HKDF_INFO = "com.pangyi.ios.api.hmac.v1".toByteArray(Charsets.UTF_8)

    private val secureRandom = SecureRandom()

    private val derivedKeyBytes: ByteArray by lazy {
        hkdfSha256(
            ikm = reconstructMasterSeed(),
            salt = HKDF_SALT,
            info = HKDF_INFO,
            outputLength = 32
        )
    }

    internal fun reconstructMasterSeed(): ByteArray {
        val shards = arrayOf(SHARD_A, SHARD_B, SHARD_C, SHARD_D)
        val out = ByteArray(32)
        var pos = 0
        for (s in shards.indices) {
            for (o in shards[s].indices) {
                val globalIdx = s * 8 + o
                val mask = ((globalIdx * 0x5D) and 0xFF) xor ((0xA7 + s * 0x1F) and 0xFF)
                out[pos++] = (shards[s][o] xor mask).toByte()
            }
        }
        return out
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, outputLength: Int): ByteArray {
        val prk = hmacSha256(salt, ikm)
        val out = ByteArray(outputLength)
        var t = ByteArray(0)
        var offset = 0
        var counter: Byte = 1
        while (offset < outputLength) {
            val input = ByteArray(t.size + info.size + 1)
            System.arraycopy(t, 0, input, 0, t.size)
            System.arraycopy(info, 0, input, t.size, info.size)
            input[input.size - 1] = counter
            t = hmacSha256(prk, input)
            val copyLen = minOf(t.size, outputLength - offset)
            System.arraycopy(t, 0, out, offset, copyLen)
            offset += copyLen
            counter++
        }
        return out
    }

    fun sha256Hex(rawBody: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawBody.toByteArray(Charsets.UTF_8))
        return bytesToHex(digest)
    }

    fun computeSignature(
        method: String,
        pathOrUrl: String,
        timestamp: String,
        nonce: String,
        rawBody: String = ""
    ): String {
        val pathname = pathOrUrl.substringBefore('?').ifBlank { "/" }
        val bodyHash = sha256Hex(rawBody)
        val canonical = "${method.uppercase()}\n$pathname\n$timestamp\n$nonce\n$bodyHash"
        val sig = hmacSha256(derivedKeyBytes, canonical.toByteArray(Charsets.UTF_8))
        return bytesToHex(sig)
    }

    fun signHeaders(
        method: String,
        pathOrUrl: String,
        rawBody: String = "",
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Map<String, String> {
        val timestamp = nowEpochSeconds.toString()
        val nonceBytes = ByteArray(16)
        secureRandom.nextBytes(nonceBytes)
        val nonce = bytesToHex(nonceBytes)
        val signature = computeSignature(
            method = method,
            pathOrUrl = pathOrUrl,
            timestamp = timestamp,
            nonce = nonce,
            rawBody = rawBody
        )
        return mapOf(
            HEADER_TIMESTAMP to timestamp,
            HEADER_NONCE to nonce,
            HEADER_SIGNATURE to signature
        )
    }

    fun sign(conn: HttpURLConnection, bodyBytes: ByteArray = ByteArray(0)) {
        val rawBody = String(bodyBytes, Charsets.UTF_8)
        val pathname = conn.url?.path?.ifBlank { "/" } ?: "/"
        val method = conn.requestMethod ?: "POST"
        for ((k, v) in signHeaders(method = method, pathOrUrl = pathname, rawBody = rawBody)) {
            conn.setRequestProperty(k, v)
        }
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(hexChars[v ushr 4])
            sb.append(hexChars[v and 0x0F])
        }
        return sb.toString()
    }
}
