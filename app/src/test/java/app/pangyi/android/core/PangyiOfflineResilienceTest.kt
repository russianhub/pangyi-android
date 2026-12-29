package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiOfflineResilienceTest {
    @Test
    fun offlineFallbackFontAndA11yWork() {
        val stale = PangyiOfflineResilienceHelper.resolveOfflineFallback(
            networkAvailable = false,
            hasLocalCache = true,
            cacheAgeMs = 10L * 86_400_000L
        )
        assertEquals("local_cache", stale.source)
        assertTrue(stale.staleWarning)

        val font = PangyiOfflineResilienceHelper.computeDynamicFontScale(16.0, 1.6)
        assertTrue(font.expandToFullPage)

        val msg = PangyiOfflineResilienceHelper.a11yStatusAnnouncement("error", "E429", "ru")
        assertTrue(msg.contains("E429"))
    }

    @Test
    fun rolloutBucketingIsDeterministic() {
        val b1 = PangyiOfflineResilienceHelper.deterministicRolloutBucket("user-42")
        val b2 = PangyiOfflineResilienceHelper.deterministicRolloutBucket("user-42")
        assertEquals(b1, b2)
        assertFalse(PangyiOfflineResilienceHelper.isUserInRollout("user-42", 0))
        assertTrue(PangyiOfflineResilienceHelper.isUserInRollout("user-42", 100))
    }
}
