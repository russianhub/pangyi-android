package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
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
        get() = downloadUrl.takeIf { AppUpdateChecker.isTrustedUrl(it) }
            ?: releasePageUrl.takeIf { AppUpdateChecker.isTrustedUrl(it) }
            ?: ProLegalLinks.WEBSITE

    val safeReleasePageUrl: String?
        get() = releasePageUrl.takeIf { AppUpdateChecker.isTrustedUrl(it) }

    val normalizedSha256: String
        get() {
            val trimmed = sha256.trim().lowercase()
            return if (SHA256_REGEX.matches(trimmed)) trimmed else ""
        }

    val hasValidSha256: Boolean
        get() = normalizedSha256.isNotEmpty()

    val shortSha256: String
        get() = normalizedSha256.takeIf { it.isNotEmpty() }
            ?.let { "${it.take(8)}…${it.takeLast(8)}" }
            ?: ""

    val publishedDateLabel: String
        get() {
            val trimmed = publishedAt.trim()
            return if (DATE_PREFIX_REGEX.containsMatchIn(trimmed)) trimmed.take(10) else ""
        }

    companion object {
        private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
        private val DATE_PREFIX_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}")
    }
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
    private const val MAX_FEED_BYTES = 65_536

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Strict HTTPS host & repository path allowlist so a corrupted or redirected feed
     * can never send direct-download APK users to an untrusted third-party domain.
     */
    fun isTrustedUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.rawUserInfo.isNullOrEmpty()) return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.rawPath.orEmpty()
        return when (host) {
            "github.com" ->
                path.startsWith("/russianhub/pangyi-android/") ||
                    path.startsWith("/russianhub/pangyi-ios/")
            "russianhub.github.io" ->
                path == "/pangyi-ios" || path.startsWith("/pangyi-ios/")
            "objects.githubusercontent.com", "release-assets.githubusercontent.com" ->
                path.startsWith("/")
            else -> false
        }
    }

    fun parseFeed(rawJson: String): AndroidReleaseFeed {
        return json.decodeFromString<AndroidReleaseFeed>(rawJson.trim())
    }

    fun evaluate(
        feed: AndroidReleaseFeed,
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateCheckOutcome {
        val hasValidTarget = isTrustedUrl(feed.downloadUrl) || isTrustedUrl(feed.releasePageUrl)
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
            require(isTrustedUrl(feedUrl)) { "Untrusted update feed URL" }
            val conn = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val finalUrl = conn.url?.toString().orEmpty()
                if (finalUrl.isNotEmpty() && !isTrustedUrl(finalUrl)) {
                    throw SecurityException("Redirected to untrusted feed host")
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    val buf = CharArray(2048)
                    var total = 0
                    while (true) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_FEED_BYTES) {
                            throw IllegalStateException("Release feed exceeds size limit")
                        }
                        sb.append(buf, 0, n)
                    }
                    sb.toString()
                }
                val feed = parseFeed(body)
                evaluate(feed, currentVersionCode, currentVersionName)
            } finally {
                conn.disconnect()
            }
        }
    }
}
