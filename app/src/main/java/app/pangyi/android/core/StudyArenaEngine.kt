package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

/**
 * Exact 1:1 port of iOS `Sources/PangyiCore/AuthAndArenaEngine.swift` & `backend/src/auth_arena.mjs`.
 * Shares the official `/v1/arena/...` and `/v1/study/heartbeat` endpoints with `pangyi-ios`.
 */
enum class TransSiberianStation(
    val id: String,
    val emoji: String,
    val minMinutes: Int,
    val nameZh: String,
    val nameRu: String
) {
    VLADIVOSTOK("vladivostok", "🚂", 0, "符拉迪沃斯托克 · 启程站", "Владивосток"),
    BAIKAL("baikal", "🌲", 60, "贝加尔湖 · 冰封站", "Байкал"),
    URAL("ural", "🏔️", 180, "乌拉尔山 · 界碑站", "Урал"),
    KAZAN("kazan", "🎻", 420, "喀山 · 伏尔加站", "Казань"),
    SPB("spb", "🏛️", 900, "圣彼得堡 · 涅瓦河站", "Санкт-Петербург"),
    MOSCOW("moscow", "⭐️", 1800, "莫斯科 · 红场站", "Москва"),
    BAIKONUR("baikonur", "🌌", 3600, "拜科努尔 · 宇航员", "Байконур");

    val nextStation: TransSiberianStation?
        get() = entries.getOrNull(ordinal + 1)

    fun minutesToNext(totalSeconds: Int): Int {
        val next = nextStation ?: return 0
        val mins = (totalSeconds.coerceAtLeast(0)) / 60
        return (next.minMinutes - mins).coerceAtLeast(0)
    }

    fun progressToNext(totalSeconds: Int): Float {
        val next = nextStation ?: return 1f
        val mins = (totalSeconds.coerceAtLeast(0)) / 60f
        val span = (next.minMinutes - minMinutes).coerceAtLeast(1).toFloat()
        return ((mins - minMinutes) / span).coerceIn(0f, 1f)
    }

    companion object {
        fun resolved(id: String): TransSiberianStation =
            entries.find { it.id == id } ?: VLADIVOSTOK

        fun forTotalSeconds(totalSeconds: Int): TransSiberianStation {
            val mins = totalSeconds.coerceAtLeast(0) / 60
            var current = VLADIVOSTOK
            for (st in entries) {
                if (mins >= st.minMinutes) current = st
            }
            return current
        }
    }
}

enum class PangyiAvatar(val id: String, val emoji: String, val titleZh: String) {
    MATRYOSHKA("matryoshka", "🪆", "套娃"),
    BEAR("bear", "🐻", "棕熊"),
    COSMONAUT("cosmonaut", "👩‍🚀", "宇航员"),
    SAMOVAR("samovar", "🫖", "茶炊"),
    BALALAIKA("balalaika", "🎸", "三角琴"),
    HUSKY("husky", "🐺", "雪橇犬"),
    CAT("cat", "🐱", "冬宫猫"),
    BREAD("bread", "🍞", "大列巴"),
    TRAIN("train", "🚂", "西伯利亚列车"),
    SWAN("swan", "🦢", "天鹅湖"),
    OWL("owl", "🦉", "夜读猫头鹰"),
    ROCKET("rocket", "🚀", "东方号");

    companion object {
        fun resolved(id: String): PangyiAvatar = entries.find { it.id == id } ?: MATRYOSHKA
    }
}

enum class PangyiStudyGoal(val id: String, val titleZh: String) {
    ALL("all", "全站"),
    CET4("cet4", "大学俄语四六级"),
    TEM4("tem4", "俄语专四/专八"),
    TRKI("trki", "ТРКИ 考级"),
    ABROAD("abroad", "留学与工作"),
    HOBBY("hobby", "兴趣与旅行");

    companion object {
        val selectable: List<PangyiStudyGoal> = listOf(CET4, TEM4, TRKI, ABROAD, HOBBY)
        fun resolved(id: String): PangyiStudyGoal = entries.find { it.id == id } ?: CET4
    }
}

enum class ArenaLeaderboardScope(val id: String, val titleZh: String) {
    TODAY("today", "今日风云"),
    WEEK("week", "本周热榜"),
    MONTH("month", "本月榜"),
    LEAGUE("league", "同站联赛"),
    TOTAL("total", "总学时榜")
}

enum class StudyCheerType(val id: String, val emoji: String, val labelZh: String) {
    TEA("tea", "🍵", "递红茶"),
    KVASS("kvass", "🍺", "递格瓦斯"),
    MOLODETS("molodets", "👏", "赞一句");

    fun toastZh(target: String): String = when (this) {
        TEA -> "已给 $target 递上一杯热乎的俄式红茶 🍵"
        KVASS -> "已给 $target 送上一杯冰爽格瓦斯 🍺"
        MOLODETS -> "已对 $target 喊出一声 Молодец! 👏"
    }
}

data class PangyiRussianMotto(val id: String, val ruStressed: String, val zh: String)

object PangyiRussianMottos {
    val all = listOf(
        PangyiRussianMotto("m1", "Терпе́ние и труд всё перетру́т", "只要功夫深，铁杵磨成针"),
        PangyiRussianMotto("m2", "Век живи́ — век учи́сь", "活到老，学到老"),
        PangyiRussianMotto("m3", "Повторе́ние — мать уче́ния", "温故而知新，复习乃学习之母"),
        PangyiRussianMotto("m4", "Доро́гу оси́лит иду́щий", "行者常至，为者常成"),
        PangyiRussianMotto("m5", "Глаза́ боя́тся, а ру́ки де́лают", "眼高手低不如动手去做"),
        PangyiRussianMotto("m6", "Тяжело́ в уче́нии — легко́ в бою́", "平时多流汗，考场少流泪"),
        PangyiRussianMotto("m7", "Зна́ние — си́ла", "知识就是力量"),
        PangyiRussianMotto("m8", "Уче́нье — свет, а неуче́нье — тьма", "学海明灯，不学则昧")
    )
}

@Serializable
data class ArenaStationPayload(
    val id: String = "vladivostok",
    val nameZh: String = "符拉迪沃斯托克 · 启程站",
    val nameRu: String = "Владивосток",
    val minMinutes: Int = 0,
    val nextStationId: String? = "baikal",
    val minutesToNext: Int = 60
) {
    companion object {
        fun fromTotalSeconds(totalSeconds: Int): ArenaStationPayload {
            val st = TransSiberianStation.forTotalSeconds(totalSeconds)
            return ArenaStationPayload(
                id = st.id,
                nameZh = st.nameZh,
                nameRu = st.nameRu,
                minMinutes = st.minMinutes,
                nextStationId = st.nextStation?.id,
                minutesToNext = st.minutesToNext(totalSeconds)
            )
        }
    }
}

@Serializable
data class ArenaUserProfile(
    val id: String = "",
    val username: String = "",
    val email: String? = null,
    val displayName: String = "",
    val avatarId: String = "matryoshka",
    val studyGoal: String = "cet4",
    val mottoRu: String = "Терпе́ние и труд всё перетру́т",
    val leaderboardPublic: Boolean? = null,
    val isAnonymousOnBoard: Boolean = true,
    val currentActivity: String = "general",
    val cheersReceived: Int = 0,
    val createdAt: String? = null
) {
    /** Fail-closed: only true when server explicitly returns leaderboardPublic = true. */
    val isLeaderboardPublic: Boolean
        get() = leaderboardPublic == true
}

@Serializable
data class LeaderboardPrivacyResponse(
    val ok: Boolean = true,
    val leaderboardPublic: Boolean = false,
    val isAnonymousOnBoard: Boolean = true,
    val updatedAt: String? = null
)

@Serializable
data class ArenaStudyStats(
    val todaySeconds: Int = 0,
    val weekSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val activeDays: Int = 0,
    val station: ArenaStationPayload = ArenaStationPayload()
)

@Serializable
data class ArenaAuthResponse(
    val token: String = "",
    val user: ArenaUserProfile = ArenaUserProfile(),
    val stats: ArenaStudyStats = ArenaStudyStats(),
    val error: String? = null,
    val message: String? = null
)

@Serializable
data class ArenaLeaderboardEntry(
    val rank: Int = 0,
    val userId: String = "",
    val displayName: String = "",
    val avatarId: String = "matryoshka",
    val studyGoal: String = "cet4",
    val mottoRu: String = "",
    val focusSeconds: Int = 0,
    val todaySeconds: Int = 0,
    val weekSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val station: ArenaStationPayload = ArenaStationPayload(),
    val currentActivity: String = "general",
    val isLiveNow: Boolean = false,
    val badges: List<String> = emptyList(),
    val cheersReceived: Int = 0,
    val cheeredByMeToday: Boolean = false,
    val isMe: Boolean = false,
    val isPro: Boolean = false
)

@Serializable
data class ArenaLeaderboardResponse(
    val scope: String = "today",
    val goal: String = "all",
    val leagueStation: String? = null,
    val serverTime: String = "",
    val totalLearners: Int = 0,
    val myEntry: ArenaLeaderboardEntry? = null,
    val nextTargetGapSeconds: Int = 0,
    val nextTargetName: String? = null,
    val entries: List<ArenaLeaderboardEntry> = emptyList(),
    val isOfflineFallback: Boolean = false
)

@Serializable
data class ArenaCheerResponse(
    val ok: Boolean = false,
    val cheerType: String = "tea",
    val cheersReceived: Int = 0
)

@Serializable
private data class ArenaRegisterReq(
    val username: String,
    val password: String,
    val displayName: String,
    val avatarId: String,
    val studyGoal: String,
    val mottoRu: String,
    val platform: String = "android"
)

@Serializable
private data class ArenaLoginReq(
    val identifier: String,
    val password: String,
    val platform: String = "android"
)

@Serializable
private data class ArenaProfilePatchReq(
    val displayName: String,
    val avatarId: String,
    val studyGoal: String,
    val mottoRu: String
)

@Serializable
private data class ArenaHeartbeatReq(
    val deltaSeconds: Int,
    val activity: String
)

@Serializable
private data class ArenaCheerReq(
    val toUserId: String,
    val cheerType: String
)

@Serializable
private data class LeaderboardPrivacyPatchReq(
    val leaderboardPublic: Boolean
)

@Serializable
private data class ArenaDeleteResponse(
    val ok: Boolean = true,
    val deleted: Boolean = false
)

@Serializable
private data class ArenaErrorEnvelope(
    val error: String? = null,
    val message: String? = null
)

object StudyArenaFallbackBuilder {
    private data class CompanionSeed(
        val id: String,
        val name: String,
        val avatar: PangyiAvatar,
        val goal: PangyiStudyGoal,
        val motto: String,
        val todayMin: Int,
        val weekMin: Int,
        val totalMin: Int,
        val activityLabel: String,
        val isLive: Boolean,
        val badges: List<String>,
        val cheers: Int
    )

    private val companions = listOf(
        CompanionSeed("peer_neva", "涅瓦河畔的林同学", PangyiAvatar.CAT, PangyiStudyGoal.TEM4,
            "Терпе́ние и труд всё перетру́т", 78, 412, 1960, "review", true, listOf("declension_crusher", "morning_owl"), 14),
        CompanionSeed("peer_baikal", "贝加尔冰蓝", PangyiAvatar.HUSKY, PangyiStudyGoal.TRKI,
            "Доро́гу оси́лит иду́щий", 64, 355, 1120, "listening", true, listOf("declension_crusher", "popular_buddy"), 11),
        CompanionSeed("peer_mgu", "莫大夜读星", PangyiAvatar.OWL, PangyiStudyGoal.ABROAD,
            "Век живи́ — век учи́сь", 52, 290, 980, "reading", true, listOf("night_owl"), 8),
        CompanionSeed("peer_kazan", "喀山拉手风琴的陈", PangyiAvatar.BALALAIKA, PangyiStudyGoal.CET4,
            "Повторе́ние — мать уче́ния", 41, 220, 510, "flashcard", true, listOf("streak_fire"), 7),
        CompanionSeed("peer_ural", "乌拉尔山谷", PangyiAvatar.BEAR, PangyiStudyGoal.TEM4,
            "Тяжело́ в уче́нии — легко́ в бою́", 33, 185, 260, "grammar", false, emptyList(), 5),
        CompanionSeed("peer_tea", "大列巴配红茶", PangyiAvatar.SAMOVAR, PangyiStudyGoal.HOBBY,
            "Глаза́ боя́тся, а ру́ки де́лают", 24, 132, 140, "speaking", true, listOf("popular_buddy"), 9),
        CompanionSeed("peer_train", "西伯利亚慢车", PangyiAvatar.TRAIN, PangyiStudyGoal.CET4,
            "Зна́ние — си́ла", 15, 86, 75, "writing", false, emptyList(), 3),
        CompanionSeed("peer_start", "初识西里尔的小舟", PangyiAvatar.MATRYOSHKA, PangyiStudyGoal.HOBBY,
            "Уче́нье — свет, а неуче́нье — тьма", 8, 42, 42, "lookup", true, emptyList(), 2)
    )

    fun formatDuration(seconds: Int, ru: Boolean = false): String {
        val totalMin = (seconds.coerceAtLeast(0)) / 60
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) {
            if (ru) "${h} ч ${m} мин" else "${h}小时${m}分"
        } else {
            if (ru) "${m} мин" else "${m}分钟"
        }
    }

    fun activityLabelZh(raw: String): String = when (raw) {
        "idle" -> "小憩中"
        "lookup" -> "深度查词中"
        "flashcard" -> "刷词卡中"
        "review" -> "艾宾浩斯复习中"
        "listening" -> "盲听精听中"
        "reading" -> "双语精读中"
        "speaking" -> "口语跟读中"
        "writing" -> "练花体书写中"
        "grammar" -> "攻克六格变格中"
        "exam" -> "刷真题模考中"
        else -> "专注学俄语中"
    }

    fun build(
        scope: ArenaLeaderboardScope,
        goal: PangyiStudyGoal,
        displayName: String,
        avatarId: String,
        studyGoal: String,
        mottoRu: String,
        myTodaySeconds: Int,
        myWeekSeconds: Int,
        myTotalSeconds: Int,
        cheeredIds: Set<String> = emptySet()
    ): ArenaLeaderboardResponse {
        fun metric(t: Int, w: Int, tot: Int): Int = when (scope) {
            ArenaLeaderboardScope.TODAY -> t
            ArenaLeaderboardScope.WEEK, ArenaLeaderboardScope.MONTH, ArenaLeaderboardScope.LEAGUE -> w
            ArenaLeaderboardScope.TOTAL -> tot
        }

        val myStation = ArenaStationPayload.fromTotalSeconds(myTotalSeconds)
        val raw = mutableListOf(
            ArenaLeaderboardEntry(
                rank = 0,
                userId = "local_me",
                displayName = displayName.ifBlank { "我（游客伴学）" },
                avatarId = avatarId.ifBlank { PangyiAvatar.COSMONAUT.id },
                studyGoal = studyGoal.ifBlank { PangyiStudyGoal.CET4.id },
                mottoRu = mottoRu.ifBlank { PangyiRussianMottos.all.first().ruStressed },
                focusSeconds = metric(myTodaySeconds, myWeekSeconds, myTotalSeconds),
                todaySeconds = myTodaySeconds,
                weekSeconds = myWeekSeconds,
                totalSeconds = myTotalSeconds,
                station = myStation,
                currentActivity = "general",
                isLiveNow = true,
                badges = buildList {
                    if (myTodaySeconds >= 3600) add("declension_crusher")
                    if (myWeekSeconds >= 7 * 900) add("streak_fire")
                },
                cheersReceived = 0,
                cheeredByMeToday = false,
                isMe = true
            )
        )

        for (peer in companions) {
            val tSec = peer.todayMin * 60
            val wSec = peer.weekMin * 60
            val totSec = peer.totalMin * 60
            val bonus = if (peer.id in cheeredIds) 1 else 0
            raw.add(
                ArenaLeaderboardEntry(
                    rank = 0,
                    userId = peer.id,
                    displayName = peer.name,
                    avatarId = peer.avatar.id,
                    studyGoal = peer.goal.id,
                    mottoRu = peer.motto,
                    focusSeconds = metric(tSec, wSec, totSec),
                    todaySeconds = tSec,
                    weekSeconds = wSec,
                    totalSeconds = totSec,
                    station = ArenaStationPayload.fromTotalSeconds(totSec),
                    currentActivity = peer.activityLabel,
                    isLiveNow = peer.isLive,
                    badges = peer.badges,
                    cheersReceived = peer.cheers + bonus,
                    cheeredByMeToday = peer.id in cheeredIds,
                    isMe = false
                )
            )
        }

        val filtered = raw.filter { e ->
            val goalOk = goal == PangyiStudyGoal.ALL || e.studyGoal == goal.id || e.isMe
            val leagueOk = scope != ArenaLeaderboardScope.LEAGUE || e.station.id == myStation.id || e.isMe
            goalOk && leagueOk
        }

        val ranked = filtered
            .sortedWith(
                compareByDescending<ArenaLeaderboardEntry> { it.focusSeconds }
                    .thenByDescending { it.totalSeconds }
                    .thenBy { it.displayName }
            )
            .mapIndexed { index, entry -> entry.copy(rank = index + 1) }

        val myRanked = ranked.find { it.isMe }
        var gapSec = 0
        var targetName: String? = null
        if (myRanked != null && myRanked.rank > 1) {
            val ahead = ranked[myRanked.rank - 2]
            gapSec = (ahead.focusSeconds - myRanked.focusSeconds + 60).coerceAtLeast(60)
            targetName = ahead.displayName
        }

        return ArenaLeaderboardResponse(
            scope = scope.id,
            goal = goal.id,
            leagueStation = if (scope == ArenaLeaderboardScope.LEAGUE) myStation.id else null,
            serverTime = Instant.now().toString(),
            totalLearners = ranked.size,
            myEntry = myRanked,
            nextTargetGapSeconds = gapSec,
            nextTargetName = targetName,
            entries = ranked,
            isOfflineFallback = true
        )
    }
}

class StudyArenaClient(
    private val rawBaseUrl: String = DEFAULT_CLOUD_API_BASE_URL,
    private val ru: Boolean = false
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun register(
        username: String,
        password: String,
        displayName: String,
        avatarId: String,
        studyGoal: String,
        mottoRu: String
    ): Result<ArenaAuthResponse> = requestJson(
        method = "POST",
        path = "/v1/arena/register",
        body = json.encodeToString(
            ArenaRegisterReq(
                username = username.trim(),
                password = password,
                displayName = displayName.trim().ifBlank { username.trim() },
                avatarId = avatarId,
                studyGoal = studyGoal,
                mottoRu = mottoRu
            )
        ),
        token = null
    )

    suspend fun login(account: String, password: String): Result<ArenaAuthResponse> = requestJson(
        method = "POST",
        path = "/v1/arena/login",
        body = json.encodeToString(ArenaLoginReq(identifier = account.trim(), password = password, platform = "android")),
        token = null
    )

    suspend fun logout(token: String): Result<Unit> = requestJson<ArenaCheerResponse>(
        method = "POST",
        path = "/v1/arena/logout",
        body = "{}",
        token = token
    ).map { Unit }

    suspend fun getLeaderboardPrivacy(token: String): Result<LeaderboardPrivacyResponse> = requestJson(
        method = "GET",
        path = "/v1/privacy/leaderboard",
        body = null,
        token = token
    )

    suspend fun setLeaderboardPrivacy(
        token: String,
        leaderboardPublic: Boolean
    ): Result<LeaderboardPrivacyResponse> = requestJson(
        method = "PATCH",
        path = "/v1/privacy/leaderboard",
        body = json.encodeToString(LeaderboardPrivacyPatchReq(leaderboardPublic = leaderboardPublic)),
        token = token
    )

    suspend fun deleteAccount(token: String): Result<Unit> = requestJson<ArenaDeleteResponse>(
        method = "DELETE",
        path = "/v1/arena/account",
        body = null,
        token = token
    ).map { Unit }

    suspend fun updateProfile(
        token: String,
        displayName: String,
        avatarId: String,
        studyGoal: String,
        mottoRu: String
    ): Result<ArenaAuthResponse> = requestJson(
        method = "PATCH",
        path = "/v1/arena/profile",
        body = json.encodeToString(ArenaProfilePatchReq(displayName, avatarId, studyGoal, mottoRu)),
        token = token
    )

    suspend fun sendHeartbeat(
        token: String,
        deltaSeconds: Int,
        activity: String = "general"
    ): Result<ArenaAuthResponse> = requestJson(
        method = "POST",
        path = "/v1/study/heartbeat",
        body = json.encodeToString(ArenaHeartbeatReq(deltaSeconds.coerceIn(1, 300), activity)),
        token = token
    )

    suspend fun fetchLeaderboard(
        scope: ArenaLeaderboardScope,
        goal: PangyiStudyGoal,
        token: String?
    ): Result<ArenaLeaderboardResponse> {
        val s = URLEncoder.encode(scope.id, "UTF-8")
        val g = URLEncoder.encode(goal.id, "UTF-8")
        return requestJson(
            method = "GET",
            path = "/v1/arena/leaderboard?scope=$s&goal=$g",
            body = null,
            token = token
        )
    }

    suspend fun cheer(
        token: String,
        targetUserId: String,
        cheerType: StudyCheerType
    ): Result<ArenaCheerResponse> = requestJson(
        method = "POST",
        path = "/v1/arena/cheer",
        body = json.encodeToString(ArenaCheerReq(toUserId = targetUserId, cheerType = cheerType.id)),
        token = token
    )

    private suspend inline fun <reified T> requestJson(
        method: String,
        path: String,
        body: String?,
        token: String?
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBaseUrl = CloudApiSecurityGuard.normalizeSecureBaseUrl(rawBaseUrl)
                ?: throw IllegalStateException(
                    if (ru) "Небезопасный адрес облачного сервиса (требуется HTTPS)." else "云端服务地址无效或不安全（仅允许 HTTPS）。"
                )
            val bodyBytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
            val conn = (URL("$cleanBaseUrl$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                PangyiRequestSigner.signHeaders(
                    method = method,
                    pathOrUrl = path,
                    rawBody = if (method.equals("GET", true) || method.equals("HEAD", true)) "" else body.orEmpty()
                ).forEach { (k, v) -> setRequestProperty(k, v) }
                if (!token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            try {
                if (body != null) {
                    conn.outputStream.use { it.write(bodyBytes) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = CloudApiSecurityGuard.readUtf8Bounded(stream)
                if (code !in 200..299) {
                    val envErr = runCatching { json.decodeFromString<ArenaErrorEnvelope>(raw) }.getOrNull()
                    throw IllegalStateException(
                        PangyiErrorMapper.toUserMessage(code, envErr?.error, envErr?.message, ru = ru)
                    )
                }
                json.decodeFromString<T>(raw)
            } catch (e: SocketTimeoutException) {
                throw IllegalStateException(PangyiErrorMapper.toUserMessage(504, null, ru = ru))
            } finally {
                conn.disconnect()
            }
        }
    }
}
