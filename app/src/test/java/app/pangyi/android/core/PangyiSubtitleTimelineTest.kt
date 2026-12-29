package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiSubtitleTimelineTest {
    @Test
    fun timelineClampsNegativeAndDetectsOverlap() {
        val res = PangyiSubtitleTimelineHelper.validateTimeline(
            listOf(
                PangyiSubtitleTimelineHelper.Cue(1, 1000, 800, "neg"),
                PangyiSubtitleTimelineHelper.Cue(2, 1100, 2500, "overlap")
            )
        )
        assertEquals(1, res.clampedCount)
        assertEquals(1, res.overlaps.size)
        assertEquals(1, res.overlaps[0].prevId)
    }

    @Test
    fun bilingualAlignmentAndStorageGuardWork() {
        val ru = listOf(PangyiSubtitleTimelineHelper.Cue(1, 1000, 2000, "Привет"))
        val zhOk = listOf(PangyiSubtitleTimelineHelper.Cue(1, 1150, 2100, "你好"))
        val zhBad = listOf(PangyiSubtitleTimelineHelper.Cue(1, 1600, 2500, "你好"))
        assertTrue(PangyiSubtitleTimelineHelper.isBilingualAligned(ru, zhOk))
        assertFalse(PangyiSubtitleTimelineHelper.isBilingualAligned(ru, zhBad))

        val storage = PangyiSubtitleTimelineHelper.checkStorage(100_000_000L, 90_000_000L, interrupted = true)
        assertFalse(storage.allowed)
        assertTrue(storage.shouldCleanupPartialFiles)
        assertTrue(storage.shortfallBytes > 0L)
    }
}
