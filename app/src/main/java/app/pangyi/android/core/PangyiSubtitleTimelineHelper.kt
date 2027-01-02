package app.pangyi.android.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin offline subtitle timeline & storage guard (H03 / R2-H03 / R2-H04 / I03).
 */
object PangyiSubtitleTimelineHelper {
    data class Cue(val id: Int, val startMs: Int, val endMs: Int, val text: String)
    data class Overlap(val prevId: Int, val currId: Int, val overlapStartMs: Int, val overlapEndMs: Int)
    data class ValidationResult(val cues: List<Cue>, val clampedCount: Int, val overlaps: List<Overlap>)
    data class StorageCheck(
        val allowed: Boolean,
        val neededBytes: Long,
        val shortfallBytes: Long,
        val shouldCleanupPartialFiles: Boolean
    )

    fun validateTimeline(input: List<Cue>): ValidationResult {
        var clamped = 0
        val normalized = input.map { c ->
            val s = max(0, c.startMs)
            val e = max(s + 200, c.endMs)
            if (c.endMs < c.startMs) clamped += 1
            Cue(c.id, s, e, c.text)
        }.sortedBy { it.startMs }

        val overlaps = mutableListOf<Overlap>()
        for (i in 1 until normalized.size) {
            val prev = normalized[i - 1]
            val curr = normalized[i]
            if (curr.startMs < prev.endMs) {
                overlaps.add(Overlap(prev.id, curr.id, curr.startMs, min(prev.endMs, curr.endMs)))
            }
        }
        return ValidationResult(normalized, clamped, overlaps)
    }

    fun isBilingualAligned(ruCues: List<Cue>, zhCues: List<Cue>, maxDriftMs: Int = 300): Boolean {
        if (ruCues.size != zhCues.size) return false
        for (i in ruCues.indices) {
            if (abs(ruCues[i].startMs - zhCues[i].startMs) > maxDriftMs) return false
        }
        return true
    }

    fun checkStorage(requiredBytes: Long, availableBytes: Long, interrupted: Boolean = false): StorageCheck {
        val needed = ceil(max(0L, requiredBytes).toDouble() * 1.15).toLong()
        val hasEnough = availableBytes >= needed
        return StorageCheck(
            allowed = hasEnough && !interrupted,
            neededBytes = needed,
            shortfallBytes = if (hasEnough) 0L else (needed - availableBytes),
            shouldCleanupPartialFiles = interrupted || !hasEnough
        )
    }
}
