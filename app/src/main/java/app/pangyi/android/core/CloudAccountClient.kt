package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

const val DEFAULT_CLOUD_API_BASE_URL = "https://pangyi-ios-api.knm376870.workers.dev"

object CloudApiSecurityGuard {
    const val DEFAULT_MAX_RESPONSE_BYTES = 2 * 1024 * 1024 // 2 MiB safety ceiling

    /**
     * Enforces strict HTTPS base URL parity with iOS `APIClient.isConfigured`:
     * rejects plaintext http://, file://, embedded userInfo, query strings, and fragments.
     */
    fun normalizeSecureBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        val candidate = trimmed.ifBlank { DEFAULT_CLOUD_API_BASE_URL }
        if (candidate.any { it.isWhitespace() }) return null
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        if (scheme != "https") return null
        if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        return candidate
    }

    fun readUtf8Bounded(stream: InputStream?, maxBytes: Int = DEFAULT_MAX_RESPONSE_BYTES): String {
        if (stream == null) return ""
        val cap = maxBytes.coerceAtLeast(1)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        stream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > cap) {
                    throw IllegalStateException("Response payload exceeds safety limit ($cap bytes)")
                }
                out.write(buf, 0, n)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

enum class LeaderboardPlatformFilter(val labelZh: String) {
    ALL("全服双端"),
    IOS("🍎 苹果榜"),
    ANDROID("🤖 安卓榜")
}

@Serializable
data class CloudUser(
    val id: String,
    val username: String,
    val displayName: String,
    val platform: String,
    val createdAt: String,
    val leaderboardPublic: Boolean? = null,
    val isAnonymousOnBoard: Boolean? = null
) {
    val isLeaderboardPublic: Boolean
        get() = leaderboardPublic == true
}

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
    val isCurrentUser: Boolean = false,
    val isPro: Boolean = false
)

@Serializable
data class CloudLeaderboardResponse(
    val entries: List<CloudLeaderboardEntry> = emptyList(),
    val myRank: CloudLeaderboardEntry? = null,
    val totalLearners: Int? = null
)

@Serializable
data class CloudLeaderboardSubmitResponse(
    val ok: Boolean,
    val leaderboardPublic: Boolean? = null,
    val rank: Int? = null,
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
    val schemaVersion: Int,
    val revision: Int = 1,
    val deduplicated: Boolean = false
)

@Serializable
data class CloudSyncPullResponse(
    val found: Boolean,
    val payloadJson: String? = null,
    val schemaVersion: Int? = null,
    val platform: String? = null,
    val updatedAt: String? = null,
    val revision: Int = 0,
    val deviceId: String? = null
)

@Serializable
data class CloudSyncConflictBody(
    val error: String = "sync_conflict",
    val serverRevision: Int = 0,
    val payloadJson: String? = null,
    val schemaVersion: Int? = null,
    val platform: String? = null,
    val updatedAt: String? = null
)

class CloudSyncConflictException(val conflict: CloudSyncConflictBody) :
    IllegalStateException("云端已有更新版本（rev=${conflict.serverRevision}），正在自动合并重试")

@Serializable
data class OnlineTranslateQuota(
    val tier: String? = null,
    val used: Int? = null,
    val limit: Int? = null,
    val remaining: Int? = null
)

@Serializable
data class OnlineTranslateResponse(
    val translation: String = "",
    val quota: OnlineTranslateQuota? = null
)

@Serializable
data class CloudHealthResponse(
    val ok: Boolean = false,
    val service: String = "",
    val apiVersion: String = "",
    val environment: String = "",
    val translateEnabled: Boolean = false,
    val requireClientSignature: Boolean = false,
    val syncProtocolVersion: Int = 1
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
    val schemaVersion: Int = 2,
    val platform: String = "android",
    val baseRevision: Int? = null,
    val idempotencyKey: String? = null,
    val deviceId: String? = null,
    val clientUpdatedAt: String? = null
)

@Serializable
private data class OnlineTranslateRequest(
    val text: String,
    val source: String,
    val target: String
)

@Serializable
private data class CloudErrorBody(
    val error: String? = null,
    val message: String? = null,
    val retryAfterSeconds: Int? = null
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

    fun filterLeaderboard(
        entries: List<CloudLeaderboardEntry>,
        filter: LeaderboardPlatformFilter
    ): List<CloudLeaderboardEntry> = when (filter) {
        LeaderboardPlatformFilter.ALL -> entries
        LeaderboardPlatformFilter.IOS -> entries.filter { it.platform.equals("ios", ignoreCase = true) }
        LeaderboardPlatformFilter.ANDROID -> entries.filter { it.platform.equals("android", ignoreCase = true) }
    }

    fun buildShareAchievementText(
        displayName: String,
        summary: LocalScoreSummary,
        globalRank: Int?
    ): String {
        val name = displayName.ifBlank { "旁译俄语学习者" }
        val rankLine = if (globalRank != null && globalRank > 0) {
            "全服双端排名：第 $globalRank 名（🍎 iOS + 🤖 Android 互通）"
        } else {
            "平台：🤖 Android（支持与 🍎 iOS 实时互通）"
        }
        return buildString {
            appendLine("🏆 旁译俄语 · Pangyi 双端战绩卡")
            appendLine("学习者：$name")
            appendLine(rankLine)
            appendLine("综合战力：${summary.score} 分")
            appendLine("累计生词：${summary.savedWords} 词 · 累计打卡：${summary.checkInDays} 天 · 连续：${summary.streakDays} 天")
            append("Учу русский каждый день с Pangyi!")
        }
    }
}

object PangyiErrorMapper {
    fun toUserMessage(httpCode: Int, serverCode: String?, serverMessage: String? = null, ru: Boolean = false): String {
        return when (serverCode) {
            "invalid_client_signature", "signature_expired", "signature_replayed" ->
                if (ru) "Ошибка подписи запроса (проверьте системное время)." else "请求签名校验未通过，请确认设备时间准确后重试。"
            "rate_limited" ->
                if (ru) "Слишком много запросов. Повторите через минуту." else "请求过于频繁，请稍候一分钟后再试。"
            "unauthorized" ->
                if (ru) "Сессия истекла. Войдите снова." else "登录状态已失效，请重新登录。"
            "invalid_credentials" ->
                if (ru) "Неверный логин или пароль." else "用户名/邮箱或密码不正确，请核对后重试。"
            "username_taken" ->
                if (ru) "Имя пользователя уже занято." else "该用户名已被注册，请换一个或直接登录。"
            "email_taken" ->
                if (ru) "Эта почта уже зарегистрирована." else "该邮箱已被注册，请直接登录。"
            "translate_disabled" ->
                if (ru) "Онлайн-перевод временно отключён на сервере; доступен оффлайн-разбор." else "在线翻译当前未开启，已为你保留离线拆解与词典对照。"
            "quota_exceeded" ->
                if (ru) "Дневной лимит онлайн-запросов исчерпан." else "今日在线额度已达上限，请明天再试，离线功能不受影响。"
            "user_quota_exceeded" ->
                if (ru) "Ваш дневной лимит переводов исчерпан. Откройте Pangyi Pro для 100 переводов/день." else "你今日的在线翻译配额已用完，升级旁译 Pro 可立即提升至 100 次/天。"
            "invalid_redeem_code_format" ->
                if (ru) "Неверный формат кода (пример: PY-XXXX-XXXX-XXXX)." else "兑换码格式不正确（示例：PY-XXXX-XXXX-XXXX）。"
            "invalid_redeem_code" ->
                if (ru) "Код активации не найден." else "兑换码不存在，请核对是否输入有误。"
            "redeem_code_revoked", "redeem_code_expired" ->
                if (ru) "Код активации истёк или аннулирован." else "该兑换码已过期或已作废。"
            "redeem_code_exhausted", "redeem_code_already_used_by_user", "redeem_code_already_used" ->
                if (ru) "Этот код уже был использован." else "该兑换码已被使用或达到兑换次数上限。"
            "billing_disabled" ->
                if (ru) "Сервис активации временно отключён." else "会员激活服务暂未开放，请稍后再试。"
            "upstream_translation_timeout" ->
                if (ru) "Время ожидания перевода истекло. Попробуйте снова." else "在线翻译响应超时，原输入已保留，请重试或使用离线辅译。"
            "upstream_translation_failed", "empty_upstream_translation", "provider_unconfigured" ->
                if (ru) "Сервис перевода временно недоступен." else "上游翻译服务暂不可用，请稍后重试。"
            "sync_conflict" ->
                if (ru) "Обнаружена более новая облачная копия." else "检测到云端有更新的同步版本，正在自动合并。"
            "already_cheered_today" ->
                if (ru) "Вы уже поддержали этого участника сегодня." else "今天已经给这位战友递过茶啦，明天再来！"
            else -> when {
                !serverMessage.isNullOrBlank() -> serverMessage
                httpCode == 404 -> if (ru) "Сервис не найден (404)." else "云端接口尚未部署（HTTP 404）。"
                httpCode == 401 -> if (ru) "Требуется вход (401)." else "登录状态已失效或鉴权未通过（HTTP 401）。"
                httpCode == 408 || httpCode == 504 || httpCode == 524 ->
                    if (ru) "Превышено время ожидания ответа." else "网络请求超时，请检查网络后重试。"
                httpCode == 409 -> if (ru) "Конфликт данных (409)." else "数据冲突或用户名已存在（HTTP 409）。"
                httpCode == 429 -> if (ru) "Превышен лимит запросов (429)." else "请求频率或额度已达上限（HTTP 429）。"
                else -> if (ru) "Ошибка сервера (HTTP $httpCode)." else "云端服务响应异常（HTTP $httpCode）。"
            }
        }
    }
}

class CloudAccountClient(
    private val baseUrl: String = DEFAULT_CLOUD_API_BASE_URL,
    private val ru: Boolean = false
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun checkHealth(): Result<CloudHealthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedBase = CloudApiSecurityGuard.normalizeSecureBaseUrl(baseUrl)
                ?: throw IllegalStateException(
                    if (ru) "Небезопасный адрес облачного сервиса (требуется HTTPS)." else "云端服务地址无效或不安全（仅允许 HTTPS）。"
                )
            val conn = (URL("$normalizedBase/v1/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = CloudApiSecurityGuard.readUtf8Bounded(stream, maxBytes = 64 * 1024)
                if (code !in 200..299) throw IllegalStateException("HTTP $code")
                json.decodeFromString<CloudHealthResponse>(raw)
            } finally {
                conn.disconnect()
            }
        }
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
        schemaVersion: Int = 2,
        baseRevision: Int? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
        deviceId: String? = null
    ): Result<CloudSyncPushResponse> = postJson(
        path = "/v1/sync/push",
        body = json.encodeToString(
            CloudSyncPushRequest(
                payloadJson = payloadJson,
                schemaVersion = schemaVersion,
                platform = "android",
                baseRevision = baseRevision,
                idempotencyKey = idempotencyKey,
                deviceId = deviceId,
                clientUpdatedAt = Instant.now().toString()
            )
        ),
        bearerToken = token
    ) { json.decodeFromString<CloudSyncPushResponse>(it) }

    suspend fun pullSyncSnapshot(token: String): Result<CloudSyncPullResponse> = postJson(
        path = "/v1/sync/pull",
        body = "{}",
        bearerToken = token
    ) { json.decodeFromString<CloudSyncPullResponse>(it) }

    suspend fun fetchEntitlement(token: String): Result<ProEntitlementSnapshot> = postJson(
        path = "/v1/billing/entitlement",
        body = "{}",
        bearerToken = token
    ) { json.decodeFromString<ProEntitlementSnapshot>(it) }

    suspend fun redeemProCode(
        token: String,
        code: String
    ): Result<ProRedeemResponse> = postJson(
        path = "/v1/billing/redeem",
        body = json.encodeToString(ProRedeemRequest(code = code.trim(), platform = "android")),
        bearerToken = token
    ) { json.decodeFromString<ProRedeemResponse>(it) }

    suspend fun translateOnline(
        text: String,
        source: String,
        target: String,
        bearerToken: String? = null
    ): Result<OnlineTranslateResponse> = postJson(
        path = "/v1/translate",
        body = json.encodeToString(
            OnlineTranslateRequest(
                text = text.trim(),
                source = source,
                target = target
            )
        ),
        bearerToken = bearerToken?.takeIf { it.isNotBlank() },
        readTimeoutMs = 25_000
    ) { json.decodeFromString<OnlineTranslateResponse>(it) }

    private suspend fun <T> postJson(
        path: String,
        body: String,
        bearerToken: String?,
        readTimeoutMs: Int = 15_000,
        decode: (String) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedBase = CloudApiSecurityGuard.normalizeSecureBaseUrl(baseUrl)
                ?: throw IllegalStateException(
                    if (ru) "Небезопасный адрес облачного сервиса (требуется HTTPS)." else "云端服务地址无效或不安全（仅允许 HTTPS）。"
                )
            val bodyBytes = body.toByteArray(Charsets.UTF_8)
            val url = URL("$normalizedBase$path")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                PangyiRequestSigner.signHeaders(
                    method = "POST",
                    pathOrUrl = path,
                    rawBody = body
                ).forEach { (k, v) -> setRequestProperty(k, v) }
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            try {
                conn.outputStream.use { it.write(bodyBytes) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = CloudApiSecurityGuard.readUtf8Bounded(stream)

                if (code in 200..299) {
                    decode(raw)
                } else {
                    val errMsg = runCatching { json.decodeFromString<CloudErrorBody>(raw) }.getOrNull()
                    if (code == 409 && errMsg?.error == "sync_conflict") {
                        val conflict = runCatching { json.decodeFromString<CloudSyncConflictBody>(raw) }
                            .getOrDefault(CloudSyncConflictBody())
                        throw CloudSyncConflictException(conflict)
                    }
                    throw IllegalStateException(
                        PangyiErrorMapper.toUserMessage(code, errMsg?.error, errMsg?.message, ru = ru)
                    )
                }
            } catch (e: SocketTimeoutException) {
                val timeoutCode = if (path == "/v1/translate") "upstream_translation_timeout" else null
                throw IllegalStateException(PangyiErrorMapper.toUserMessage(504, timeoutCode, ru = ru))
            } finally {
                conn.disconnect()
            }
        }
    }
}
