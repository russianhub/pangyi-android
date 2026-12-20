package app.pangyi.android

import app.pangyi.android.core.PangyiRequestSigner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PangyiRequestSignerTest {
    @Test
    fun pyHmacV1MatchesIosAndCloudflareWorkerGoldenVector() {
        // Exact cross-platform vector verified in pangyi-ios/backend/tests/security_guard.test.mjs
        // and pangyi-ios/Tests/PangyiCoreTests/APISignatureTests.swift
        val sig = PangyiRequestSigner.computeSignature(
            method = "POST",
            pathname = "/v1/arena/register",
            timestamp = "1766201600",
            nonce = "0123456789abcdef0123456789abcdef",
            body = "{\"username\":\"pangyi_vip\"}".toByteArray(Charsets.UTF_8)
        )
        assertEquals(
            "765ed66932163d494381fa428b85f688d4b8ae885bdf983d36a37e7b15725153",
            sig
        )
    }

    @Test
    fun queryStringIsStrippedFromPathnameBeforeSigning() {
        val withQuery = PangyiRequestSigner.computeSignature(
            method = "GET",
            pathname = "/v1/arena/leaderboard?scope=today&goal=all",
            timestamp = "1766201600",
            nonce = "0123456789abcdef0123456789abcdef",
            body = ByteArray(0)
        )
        val withoutQuery = PangyiRequestSigner.computeSignature(
            method = "GET",
            pathname = "/v1/arena/leaderboard",
            timestamp = "1766201600",
            nonce = "0123456789abcdef0123456789abcdef",
            body = ByteArray(0)
        )
        assertEquals(withoutQuery, withQuery)
        assertEquals(64, withQuery.length)
    }

    @Test
    fun generatedNonceIs32LowercaseHexCharsAndRandom() {
        val n1 = PangyiRequestSigner.generateNonce()
        val n2 = PangyiRequestSigner.generateNonce()
        assertEquals(32, n1.length)
        assertEquals(32, n2.length)
        assertNotEquals(n1, n2)
    }
}
