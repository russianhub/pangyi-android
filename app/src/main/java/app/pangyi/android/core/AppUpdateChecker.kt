package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class AndroidReleaseFeed(
    val versionCode: Int = 0,
    val versionName: String = "",
    val publishedAt: String = "",
    val downloadUrl: String = "",
    val releasePageUrl: String = "",
    val sha256: String = "",
    val highlightsZh: List<String> = emptyList(),
    val highlightsRu: List<String> = emptyList()
) {
    val safeDownloadUrl: String
        get() = downloadUrl.takeIf { it.startsWith("https://") }
            ?: releasePageUrl.takeIf { it.startsWith("https://") }
            ?: ProLegalLinks.WEBSITE

    val shortSha256: String
        get() = if (sha256.length >= 16) "${sha256.take(8)}…${sha256.takeLast(8)}" else sha256
}

sealed class AppUpdateCheckOutcome {
    data class UpdateAvailable(val release: AndroidReleaseFeed) : AppUpdateCheckOutcome()
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : AppUpdateCheckOutcome()
}

/**
 * Zero-rate-limit static OTA update checker backed by Pangyi's GitHub Pages release feed.
 * Designed for direct-download APK users who do not install via Google Play.
 */
object AppUpdateChecker {
    const val DEFAULT_FEED_URL = "https://russianhub.github.io/pangyi-ios/android-release.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseFeed(rawJson: String): AndroidReleaseFeed {
        return json.decodeFromString<AndroidReleaseFeed>(rawJson.trim())
    }

    fun evaluate(
        feed: AndroidReleaseFeed,
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateCheckOutcome {
        val hasValidTarget = feed.downloadUrl.startsWith("https://") || feed.releasePageUrl.startsWith("https://")
        return if (feed.versionCode > currentVersionCode && hasValidTarget) {
            AppUpdateCheckOutcome.UpdateAvailable(feed)
        } else {
            AppUpdateCheckOutcome.UpToDate(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
        }
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        currentVersionName: String,
        feedUrl: String = DEFAULT_FEED_URL
    ): Result<AppUpdateCheckOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val feed = parseFeed(body)
                evaluate(feed, currentVersionCode, currentVersionName)
            } finally {
                conn.disconnect()
            }
        }
    }
}
