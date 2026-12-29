package app.pangyi.android.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Pure Kotlin offline resilience, dynamic font scaling, bilingual a11y status copy,
 * and deterministic FNV-1a rollout bucketing (B04 / B06 / R2-B02..B04 / R2-I01).
 */
object PangyiOfflineResilienceHelper {
    data class FallbackState(val source: String, val staleWarning: Boolean, val canServe: Boolean)
    data class FontScaleResult(val fontPt: Double, val expandToFullPage: Boolean)

    fun resolveOfflineFallback(
        networkAvailable: Boolean,
        hasLocalCache: Boolean,
        cacheAgeMs: Long = 0L,
        maxStaleMs: Long = 7L * 86_400_000L
    ): FallbackState {
        if (networkAvailable) return FallbackState("network", false, true)
        if (hasLocalCache) return FallbackState("local_cache", cacheAgeMs > maxStaleMs, true)
        return FallbackState("none", false, false)
    }

    fun computeDynamicFontScale(
        basePt: Double = 16.0,
        scaleFactor: Double = 1.0,
        minPt: Double = 12.0,
        maxPt: Double = 32.0
    ): FontScaleResult {
        val scaled = round(basePt * scaleFactor * 10.0) / 10.0
        val clamped = max(minPt, min(maxPt, scaled))
        return FontScaleResult(clamped, clamped >= 24.0)
    }

    fun a11yStatusAnnouncement(status: String, errorCode: String? = null, locale: String = "zh"): String {
        if (status == "error") {
            val suffix = errorCode?.let { if (locale == "ru") ": $it" else "（$it）" } ?: ""
            return if (locale == "ru") {
                "Ошибка выполнения$suffix. Попробуйте снова."
            } else {
                "操作失败$suffix，请重试。"
            }
        }
        if (status == "completed") return if (locale == "ru") "Готово." else "已完成。"
        return if (locale == "ru") "Выполняется..." else "处理中…"
    }

    fun deterministicRolloutBucket(userId: String, salt: String = "pangyi-r2"): Int {
        val input = "$salt:$userId"
        var hash: UInt = 2166136261u
        for (byte in input.toByteArray(Charsets.UTF_8)) {
            hash = hash xor byte.toUByte().toUInt()
            hash *= 16777619u
        }
        return (hash % 100u).toInt()
    }

    fun isUserInRollout(userId: String, percentage: Int, salt: String = "pangyi-r2"): Boolean {
        val pct = percentage.coerceIn(0, 100)
        if (pct == 0) return false
        if (pct == 100) return true
        return deterministicRolloutBucket(userId, salt) < pct
    }
}
