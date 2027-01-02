package app.pangyi.android

import app.pangyi.android.core.AppUpdateCheckOutcome
import app.pangyi.android.core.AppUpdateChecker
import app.pangyi.android.core.ProLegalLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private val sampleFeedJson = """
        {
          "versionCode": 30,
          "versionName": "3.9.3",
          "publishedAt": "2026-12-25T00:00:00Z",
          "downloadUrl": "https://github.com/russianhub/pangyi-android/releases/latest/download/Pangyi-Android-Flagship.apk",
          "releasePageUrl": "https://github.com/russianhub/pangyi-android/releases/tag/v3.9.3",
          "sha256": "8B10F28402205AD2162838259E5CF6EB78BB1C09FF8510DF04994A3B8ACB13AD",
          "highlightsZh": ["零成本双层 AI 翻译缓存", "智能粘贴自动提取兑换码"],
          "highlightsRu": ["Двухуровневый кэш перевода", "Умная вставка кода активации"]
        }
    """.trimIndent()

    @Test
    fun detectsNewerVersionCodeAndFormatsNormalizedShaAndDate() {
        val feed = AppUpdateChecker.parseFeed(sampleFeedJson)
        val outcome = AppUpdateChecker.evaluate(feed, currentVersionCode = 29, currentVersionName = "3.9.2-pro-flagship")
        assertTrue(outcome is AppUpdateCheckOutcome.UpdateAvailable)
        val available = outcome as AppUpdateCheckOutcome.UpdateAvailable
        assertEquals("3.9.3", available.release.versionName)
        assertTrue(available.release.hasValidSha256)
        assertEquals("8b10f28402205ad2162838259e5cf6eb78bb1c09ff8510df04994a3b8acb13ad", available.release.normalizedSha256)
        assertEquals("8b10f284…8acb13ad", available.release.shortSha256)
        assertEquals("2026-12-25", available.release.publishedDateLabel)
        assertTrue(AppUpdateChecker.isTrustedUrl(available.release.safeDownloadUrl))
        assertEquals("https://github.com/russianhub/pangyi-android/releases/tag/v3.9.3", available.release.safeReleasePageUrl)
    }

    @Test
    fun reportsUpToDateWhenVersionCodeMatchesOrExceedsRemote() {
        val feed = AppUpdateChecker.parseFeed(sampleFeedJson)
        val same = AppUpdateChecker.evaluate(feed, currentVersionCode = 30, currentVersionName = "3.9.3")
        assertTrue(same is AppUpdateCheckOutcome.UpToDate)
        val newerLocal = AppUpdateChecker.evaluate(feed, currentVersionCode = 31, currentVersionName = "3.9.4")
        assertTrue(newerLocal is AppUpdateCheckOutcome.UpToDate)
    }

    @Test
    fun rejectsInsecureHttpAndUntrustedHttpsHosts() {
        val insecureJson = """
            {
              "versionCode": 99,
              "versionName": "9.9.9",
              "downloadUrl": "http://github.com/russianhub/pangyi-android/releases/latest/download/app.apk",
              "releasePageUrl": "https://evil.example.com/release"
            }
        """.trimIndent()
        val feed = AppUpdateChecker.parseFeed(insecureJson)
        val outcome = AppUpdateChecker.evaluate(feed, currentVersionCode = 29, currentVersionName = "3.9.2")
        assertTrue(outcome is AppUpdateCheckOutcome.UpToDate)
        assertEquals(ProLegalLinks.WEBSITE, feed.safeDownloadUrl)
        assertNull(feed.safeReleasePageUrl)
    }

    @Test
    fun rejectsForeignGitHubReposAndUserInfoSpoofing() {
        assertFalse(AppUpdateChecker.isTrustedUrl("https://github.com/other-org/pangyi-android/releases/download/v1/app.apk"))
        assertFalse(AppUpdateChecker.isTrustedUrl("https://github.com@evil.example.com/russianhub/pangyi-android/app.apk"))
        assertFalse(AppUpdateChecker.isTrustedUrl("https://russianhub.github.io/other-site/android-release.json"))
        assertTrue(AppUpdateChecker.isTrustedUrl(AppUpdateChecker.DEFAULT_FEED_URL))
        assertTrue(AppUpdateChecker.isTrustedUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
    }

    @Test
    fun ignoresMalformedSha256AndFallsBackToTrustedReleasePage() {
        val fallbackJson = """
            {
              "versionCode": 31,
              "versionName": "3.9.4",
              "publishedAt": "invalid-date",
              "downloadUrl": "https://evil.example.com/fake.apk",
              "releasePageUrl": "https://github.com/russianhub/pangyi-android/releases/tag/v3.9.4",
              "sha256": "not-valid-hex"
            }
        """.trimIndent()
        val feed = AppUpdateChecker.parseFeed(fallbackJson)
        val outcome = AppUpdateChecker.evaluate(feed, currentVersionCode = 29, currentVersionName = "3.9.2")
        assertTrue(outcome is AppUpdateCheckOutcome.UpdateAvailable)
        assertFalse(feed.hasValidSha256)
        assertEquals("", feed.shortSha256)
        assertEquals("", feed.publishedDateLabel)
        assertEquals("https://github.com/russianhub/pangyi-android/releases/tag/v3.9.4", feed.safeDownloadUrl)
    }

    @Test
    fun resolvesTrustedRedirectsAndBlocksUntrustedHopsBeforeConnecting() {
        assertEquals(
            "https://russianhub.github.io/pangyi-ios/v2/android-release.json",
            AppUpdateChecker.resolveTrustedRedirect(
                AppUpdateChecker.DEFAULT_FEED_URL,
                "/pangyi-ios/v2/android-release.json"
            )
        )
        assertEquals(
            "https://github.com/russianhub/pangyi-ios/releases/latest/download/android-release.json",
            AppUpdateChecker.resolveTrustedRedirect(
                AppUpdateChecker.DEFAULT_FEED_URL,
                "https://github.com/russianhub/pangyi-ios/releases/latest/download/android-release.json"
            )
        )
        assertNull(
            AppUpdateChecker.resolveTrustedRedirect(
                AppUpdateChecker.DEFAULT_FEED_URL,
                "https://evil.example.com/android-release.json"
            )
        )
        assertNull(
            AppUpdateChecker.resolveTrustedRedirect(
                AppUpdateChecker.DEFAULT_FEED_URL,
                "http://russianhub.github.io/pangyi-ios/android-release.json"
            )
        )
        assertNull(
            AppUpdateChecker.resolveTrustedRedirect(
                AppUpdateChecker.DEFAULT_FEED_URL,
                "https://github.com@evil.example.com/russianhub/pangyi-ios/feed.json"
            )
        )
        assertNull(AppUpdateChecker.resolveTrustedRedirect(AppUpdateChecker.DEFAULT_FEED_URL, "   "))
        assertNull(AppUpdateChecker.resolveTrustedRedirect(AppUpdateChecker.DEFAULT_FEED_URL, null))
    }
}
