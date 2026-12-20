package app.pangyi.android

import app.pangyi.android.core.PangyiRequestSigner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiRequestSignerTest {
    @Test
    fun matchesGoldenVectorFromWorkerAndIos() {
        val sig = PangyiRequestSigner.computeSignature(
            method = "POST",
            pathOrUrl = "/v1/arena/register",
            timestamp = "1766201600",
            nonce = "0123456789abcdef0123456789abcdef",
            rawBody = """{"username":"pangyi_vip"}"""
        )
        assertEquals(
            "765ed66932163d494381fa428b85f688d4b8ae885bdf983d36a37e7b15725153",
            sig
        )
    }

    @Test
    fun signHeadersGeneratesUniqueNoncesAndValidSignature() {
        val h1 = PangyiRequestSigner.signHeaders(
            method = "POST",
            pathOrUrl = "/v1/sync/push",
            rawBody = "{}",
            nowEpochSeconds = 1766201600L
        )
        val h2 = PangyiRequestSigner.signHeaders(
            method = "POST",
            pathOrUrl = "/v1/sync/push",
            rawBody = "{}",
            nowEpochSeconds = 1766201600L
        )
        assertEquals("1766201600", h1[PangyiRequestSigner.HEADER_TIMESTAMP])
        assertEquals(32, h1[PangyiRequestSigner.HEADER_NONCE]?.length)
        assertEquals(64, h1[PangyiRequestSigner.HEADER_SIGNATURE]?.length)
        assertNotEquals(h1[PangyiRequestSigner.HEADER_NONCE], h2[PangyiRequestSigner.HEADER_NONCE])
        assertTrue(h1[PangyiRequestSigner.HEADER_SIGNATURE] != h2[PangyiRequestSigner.HEADER_SIGNATURE])
    }
}
