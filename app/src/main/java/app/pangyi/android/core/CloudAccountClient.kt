package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

const val DEFAULT_CLOUD_API_BASE_URL = "https://pangyi-ios-api.knm376870.workers.dev"

@Serializable
data class CloudUser(
    val id: String,
    val username: String,
    val displayName: String,
    val platform: String,
    val createdAt: String
)

@Serializable
data class CloudAuthResponse(
    val token: String,
    val user: CloudUser
)

@Serializable
data class CloudLeaderboardEntry(
    val rank: Int,
    val userId: String,
    val displayName: String,
    val platform: String,
    val score: Int,
    val savedWords: Int,
    val checkInDays: Int,
    val streakDays: Int,
    val updatedAt: String,
    val isCurrentUser: Boolean = false
)

@Serializable
data class CloudLeaderboardResponse(
    val entries: List<CloudLeaderboardEntry> = emptyList(),
    val myRank: CloudLeaderboardEntry? = null
)

@Serializable
data class CloudLeaderboardSubmitResponse(
    val ok: Boolean,
    val rank: Int,
    val score: Int,
    val savedWords: Int,
    val checkInDays: Int,
    val streakDays: Int,
    val updatedAt: String
)

@Serializable
data class CloudSyncPushResponse(
    val ok: Boolean,
    val updatedAt: String,
    val schemaVersion: Int
)

@Serializable
data class CloudSyncPullResponse(
    val found: Boolean,
    val payloadJson: String? = null,
    val schemaVersion: Int? = null,
    val platform: String? = null,
    val updatedAt: String? = null
)

@Serializable
private data class CloudRegisterRequest(
    val username: String,
    val password: String,
    val displayName: String,
    val platform: String = "android"
)

@Serializable
private data class CloudLoginRequest(
    val username: String,
    val password: String,
    val platform: String = "android"
)

@Serializable
private data class CloudLeaderboardSubmitRequest(
    val score: Int,
    val savedWords: Int,
    val checkInDays: Int,
    val streakDays: Int,
    val displayName: String,
    val platform: String = "android"
)

@Serializable
private data class CloudLeaderboardTopRequest(
    val limit: Int = 50
)

@Serializable
private data class CloudSyncPushRequest(
    val payloadJson: String,
    val schemaVersion: Int = 1,
    val platform: String = "android"
)

@Serializable
private data class CloudErrorBody(
    val error: String? = null,
    val message: String? = null
)

data class LocalScoreSummary(
    val score: Int,
    val savedWords: Int,
    val checkInDays: Int,
    val streakDays: Int,
    val weekActivities: Int
)

object CloudScoreCalculator {
    /**
     * Cross-platform unified scoring formula (matches iOS LocalCommunityViews.swift):
     * score = savedWords * 10 + checkInDays * 25 + weekActivities * 5
     */
    fun compute(
        prefs: AppPreferences,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): LocalScoreSummary {
        val stats = EbbinghausEngine.computeDashboardStats(
            vocab = prefs.savedVocab,
            heatmap = prefs.studyHeatmap,
            todayEpochDay = todayEpochDay
        )
        val savedWords = prefs.savedVocab.size
        val checkInDays = prefs.studyHeatmap.count { it.value > 0 }
        val weekActivities = prefs.studyHeatmap
            .filterKeys { it in (todayEpochDay - 6L)..todayEpochDay }
            .values
            .sum()
        val score = savedWords * 10 + checkInDays * 25 + weekActivities * 5
        return LocalScoreSummary(
            score = score,
            savedWords = savedWords,
            checkInDays = checkInDays,
            streakDays = stats.streakDays,
            weekActivities = weekActivities
        )
    }
}

class CloudAccountClient(
    private val baseUrl: String = DEFAULT_CLOUD_API_BASE_URL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun register(
        username: String,
        password: String,
        displayName: String
    ): Result<CloudAuthResponse> = postJson(
        path = "/v1/auth/register",
        body = json.encodeToString(
            CloudRegisterRequest(
                username = username.trim(),
                password = password,
                displayName = displayName.trim().ifBlank { username.trim() },
                platform = "android"
            )
        ),
        bearerToken = null
    ) { json.decodeFromString<CloudAuthResponse>(it) }

    suspend fun login(
        username: String,
        password: String
    ): Result<CloudAuthResponse> = postJson(
        path = "/v1/auth/login",
        body = json.encodeToString(
            CloudLoginRequest(
                username = username.trim(),
                password = password,
                platform = "android"
            )
        ),
        bearerToken = null
    ) { json.decodeFromString<CloudAuthResponse>(it) }

    suspend fun logout(token: String): Result<Unit> = postJson(
        path = "/v1/auth/logout",
        body = "{}",
        bearerToken = token
    ) { Unit }

    suspend fun submitLeaderboard(
        token: String,
        summary: LocalScoreSummary,
        displayName: String
    ): Result<CloudLeaderboardSubmitResponse> = postJson(
        path = "/v1/leaderboard/submit",
        body = json.encodeToString(
            CloudLeaderboardSubmitRequest(
                score = summary.score,
                savedWords = summary.savedWords,
                checkInDays = summary.checkInDays,
                streakDays = summary.streakDays,
                displayName = displayName,
                platform = "android"
            )
        ),
        bearerToken = token
    ) { json.decodeFromString<CloudLeaderboardSubmitResponse>(it) }

    suspend fun fetchLeaderboardTop(
        token: String?,
        limit: Int = 50
    ): Result<CloudLeaderboardResponse> = postJson(
        path = "/v1/leaderboard/top",
        body = json.encodeToString(CloudLeaderboardTopRequest(limit = limit)),
        bearerToken = token?.takeIf { it.isNotBlank() }
    ) { json.decodeFromString<CloudLeaderboardResponse>(it) }

    suspend fun pushSyncSnapshot(
        token: String,
        payloadJson: String,
        schemaVersion: Int = 1
    ): Result<CloudSyncPushResponse> = postJson(
        path = "/v1/sync/push",
        body = json.encodeToString(
            CloudSyncPushRequest(
                payloadJson = payloadJson,
                schemaVersion = schemaVersion,
                platform = "android"
            )
        ),
        bearerToken = token
    ) { json.decodeFromString<CloudSyncPushResponse>(it) }

    suspend fun pullSyncSnapshot(token: String): Result<CloudSyncPullResponse> = postJson(
        path = "/v1/sync/pull",
        body = "{}",
        bearerToken = token
    ) { json.decodeFromString<CloudSyncPullResponse>(it) }

    private suspend fun <T> postJson(
        path: String,
        body: String,
        bearerToken: String?,
        decode: (String) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedBase = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_CLOUD_API_BASE_URL }
            val url = URL("$normalizedBase$path")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.let { s ->
                    BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
                }.orEmpty()

                if (code in 200..299) {
                    decode(raw)
                } else {
                    val errMsg = runCatching { json.decodeFromString<CloudErrorBody>(raw) }.getOrNull()
                    val readable = when {
                        code == 404 -> "云端接口尚未部署（HTTP 404），请先部署新版 Cloudflare Worker 后端"
                        code == 401 -> "登录状态已失效或账号密码不正确"
                        code == 409 -> "该用户名已被注册，请换一个或直接登录"
                        !errMsg?.message.isNullOrBlank() -> errMsg!!.message!!
                        !errMsg?.error.isNullOrBlank() -> errMsg!!.error!!
                        else -> "云端服务响应异常（HTTP $code）"
                    }
                    throw IllegalStateException(readable)
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}
