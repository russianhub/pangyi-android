package app.pangyi.android.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

private val Context.pangyiDataStore by preferencesDataStore(name = "pangyi_prefs")

enum class AppInterfaceLanguage(val label: String, val usesRussian: Boolean) {
    CHINESE("简体中文", false),
    RUSSIAN("Русский", true)
}

enum class AppThemePreference(val titleZh: String, val titleRu: String) {
    SYSTEM("跟随系统", "Системная"),
    LIGHT("浅色日间", "Светлая"),
    DARK("深色护眼", "Тёмная")
}

enum class AppFontScalePreference(val titleZh: String, val titleRu: String, val multiplier: Float) {
    STANDARD("标准字号", "Обычный", 1.0f),
    LARGE("舒适大字", "Крупный", 1.12f),
    EXTRA_LARGE("护眼超大", "Очень крупный", 1.24f)
}

enum class EbbinghausIntensity(val titleZh: String, val titleRu: String, val intervalsDays: List<Int>) {
    RELAXED("轻松护肝", "Спокойный", listOf(1, 2, 4, 8, 16, 32, 64)),
    STANDARD("标准艾宾浩斯", "Стандарт", listOf(1, 2, 4, 7, 15, 30, 60)),
    INTENSIVE("高考冲刺", "Интенсив", listOf(1, 1, 2, 4, 7, 14, 30))
}

data class AppPreferences(
    val interfaceLanguage: AppInterfaceLanguage = AppInterfaceLanguage.CHINESE,
    val theme: AppThemePreference = AppThemePreference.SYSTEM,
    val dynamicColor: Boolean = false,
    val showStressHighlights: Boolean = true,
    val fontScale: AppFontScalePreference = AppFontScalePreference.STANDARD,
    val speechRate: Double = 0.90,
    val autoSpeakOnFlip: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ebbinghausIntensity: EbbinghausIntensity = EbbinghausIntensity.STANDARD,
    val dailyReviewGoal: Int = 15,
    val savedVocab: List<SavedVocabItem> = emptyList(),
    val studyHeatmap: Map<Long, Int> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val examWrongIds: List<String> = emptyList(),
    val cloudAuthToken: String = "",
    val cloudUsername: String = "",
    val cloudDisplayName: String = "",
    val cloudAvatarId: String = PangyiAvatar.COSMONAUT.id,
    val cloudStudyGoal: String = PangyiStudyGoal.CET4.id,
    val cloudMottoRu: String = PangyiRussianMottos.all.first().ruStressed,
    val cloudApiBaseUrl: String = DEFAULT_CLOUD_API_BASE_URL,
    val cloudLastSyncAt: String = "",
    val cloudAutoSyncEnabled: Boolean = true,
    val cloudLastRank: Int = 0,
    val cloudLeaderboardPublic: Boolean = false,
    val focusTodaySeconds: Int = 0,
    val focusTotalSeconds: Int = 0,
    val focusTodayEpochDay: Long = 0L,
    val cloudUserId: String = "",
    val cloudLastSyncedUserId: String = "",
    val cloudSyncAuthorized: Boolean = false,
    val cloudSyncRevision: Int = 0,
    val favoriteSentences: List<SyncSentenceEntryV2> = emptyList(),
    val wordbookProgress: Map<String, SyncWordbookProgressV2> = emptyMap(),
    val examScores: List<SyncExamScoreV2> = emptyList(),
    val readingProgress: Map<String, SyncReadingProgressV2> = emptyMap(),
    val readingNotes: List<SyncReadingNoteV2> = emptyList(),
    val unlockedAchievements: List<String> = emptyList(),
    val syncTombstones: SyncTombstonesV2 = SyncTombstonesV2(),
    val proEntitlement: ProEntitlementSnapshot = ProEntitlementSnapshot.FREE,
    val quickLookupToolsJson: String = ""
) {
    val usesRussianUi: Boolean
        get() = interfaceLanguage.usesRussian

    val isCloudLoggedIn: Boolean
        get() = cloudAuthToken.isNotBlank() && cloudUsername.isNotBlank()

    val isProActive: Boolean
        get() = proEntitlement.isActive()

    val effectiveTodayFocusSeconds: Int
        get() = if (focusTodayEpochDay == LocalDate.now().toEpochDay()) focusTodaySeconds else 0
}

@Serializable
data class PangyiBackupPayload(
    val schemaVersion: Int = 1,
    val interfaceLanguage: String = AppInterfaceLanguage.CHINESE.name,
    val theme: String = AppThemePreference.SYSTEM.name,
    val dynamicColor: Boolean = false,
    val showStressHighlights: Boolean = true,
    val fontScale: String = AppFontScalePreference.STANDARD.name,
    val speechRate: Double = 0.90,
    val autoSpeakOnFlip: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ebbinghausIntensity: String = EbbinghausIntensity.STANDARD.name,
    val dailyReviewGoal: Int = 15,
    val savedVocab: List<SavedVocabItem> = emptyList(),
    val studyHeatmap: Map<Long, Int> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val examWrongIds: List<String> = emptyList()
)

object PangyiBackupCodec {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 2 * 1024 * 1024 // 2 MiB safety ceiling (parity with iOS LocalBackupBundle)
    const val MAX_SAVED_VOCAB = 5_000
    const val MAX_RECENT_SEARCHES = 50
    const val MAX_EXAM_WRONG_IDS = 5_000

    private val codecJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(prefs: AppPreferences): String {
        val payload = PangyiBackupPayload(
            schemaVersion = SUPPORTED_SCHEMA_VERSION,
            interfaceLanguage = prefs.interfaceLanguage.name,
            theme = prefs.theme.name,
            dynamicColor = prefs.dynamicColor,
            showStressHighlights = prefs.showStressHighlights,
            fontScale = prefs.fontScale.name,
            speechRate = prefs.speechRate,
            autoSpeakOnFlip = prefs.autoSpeakOnFlip,
            hapticsEnabled = prefs.hapticsEnabled,
            ebbinghausIntensity = prefs.ebbinghausIntensity.name,
            dailyReviewGoal = prefs.dailyReviewGoal,
            savedVocab = prefs.savedVocab,
            studyHeatmap = prefs.studyHeatmap,
            recentSearches = prefs.recentSearches,
            examWrongIds = prefs.examWrongIds
        )
        return codecJson.encodeToString(payload)
    }

    fun decode(rawJson: String): Result<PangyiBackupPayload> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup JSON is empty" }
        val byteSize = trimmed.toByteArray(Charsets.UTF_8).size
        require(byteSize <= MAX_BACKUP_BYTES) { "Backup payload exceeds 2 MiB limit ($byteSize bytes)" }

        val decoded = codecJson.decodeFromString<PangyiBackupPayload>(trimmed)
        require(decoded.schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported backup schemaVersion: ${decoded.schemaVersion}"
        }

        val safeSpeechRate = if (decoded.speechRate.isFinite()) {
            decoded.speechRate.coerceIn(0.65, 1.15)
        } else {
            0.90
        }
        val cleanVocab = decoded.savedVocab
            .asSequence()
            .filter { it.lemma.isNotBlank() }
            .take(MAX_SAVED_VOCAB)
            .map { item ->
                val cleanLemma = item.lemma.trim()
                item.copy(
                    id = item.id.trim().ifEmpty { cleanLemma },
                    lemma = cleanLemma,
                    stress = item.stress.trim().ifEmpty { cleanLemma },
                    gloss = item.gloss.trim(),
                    stage = item.stage.coerceIn(0, 7),
                    nextReviewEpochDay = item.nextReviewEpochDay.coerceAtLeast(0L),
                    correctCount = item.correctCount.coerceAtLeast(0),
                    wrongCount = item.wrongCount.coerceAtLeast(0)
                )
            }
            .toList()
        val cleanHeatmap = decoded.studyHeatmap.filter { (day, count) -> day > 0L && count > 0 }
        val cleanRecent = decoded.recentSearches
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_RECENT_SEARCHES)
            .toList()
        val cleanWrongIds = decoded.examWrongIds
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_EXAM_WRONG_IDS)
            .toList()

        decoded.copy(
            speechRate = safeSpeechRate,
            dailyReviewGoal = decoded.dailyReviewGoal.coerceIn(5, 100),
            savedVocab = cleanVocab,
            studyHeatmap = cleanHeatmap,
            recentSearches = cleanRecent,
            examWrongIds = cleanWrongIds
        )
    }
}

class AppPreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val INTERFACE_LANGUAGE = stringPreferencesKey("interface_language")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SHOW_STRESS = booleanPreferencesKey("show_stress")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val SPEECH_RATE = doublePreferencesKey("speech_rate")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val HAPTICS = booleanPreferencesKey("haptics")
        val EBBINGHAUS = stringPreferencesKey("ebbinghaus")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val SAVED_VOCAB = stringPreferencesKey("saved_vocab_json")
        val HEATMAP = stringPreferencesKey("study_heatmap_json")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        val EXAM_WRONG_IDS = stringPreferencesKey("exam_wrong_ids_json")
        val CLOUD_AUTH_TOKEN = stringPreferencesKey("cloud_auth_token")
        val CLOUD_USERNAME = stringPreferencesKey("cloud_username")
        val CLOUD_DISPLAY_NAME = stringPreferencesKey("cloud_display_name")
        val CLOUD_AVATAR_ID = stringPreferencesKey("cloud_avatar_id")
        val CLOUD_STUDY_GOAL = stringPreferencesKey("cloud_study_goal")
        val CLOUD_MOTTO_RU = stringPreferencesKey("cloud_motto_ru")
        val CLOUD_API_BASE_URL = stringPreferencesKey("cloud_api_base_url")
        val CLOUD_LAST_SYNC_AT = stringPreferencesKey("cloud_last_sync_at")
        val CLOUD_AUTO_SYNC = booleanPreferencesKey("cloud_auto_sync")
        val CLOUD_LAST_RANK = intPreferencesKey("cloud_last_rank")
        val CLOUD_LEADERBOARD_PUBLIC = booleanPreferencesKey("cloud_leaderboard_public")
        val FOCUS_TODAY_SECONDS = intPreferencesKey("focus_today_seconds")
        val FOCUS_TOTAL_SECONDS = intPreferencesKey("focus_total_seconds")
        val FOCUS_TODAY_EPOCH_DAY = longPreferencesKey("focus_today_epoch_day")
        val CLOUD_USER_ID = stringPreferencesKey("cloud_user_id")
        val CLOUD_LAST_SYNCED_USER_ID = stringPreferencesKey("cloud_last_synced_user_id")
        val CLOUD_SYNC_AUTHORIZED = booleanPreferencesKey("cloud_sync_authorized")
        val CLOUD_SYNC_REVISION = intPreferencesKey("cloud_sync_revision")
        val FAVORITE_SENTENCES = stringPreferencesKey("favorite_sentences_json")
        val WORDBOOK_PROGRESS = stringPreferencesKey("wordbook_progress_json")
        val EXAM_SCORES = stringPreferencesKey("exam_scores_json")
        val READING_PROGRESS = stringPreferencesKey("reading_progress_json")
        val READING_NOTES = stringPreferencesKey("reading_notes_json")
        val UNLOCKED_ACHIEVEMENTS = stringPreferencesKey("unlocked_achievements_json")
        val SYNC_TOMBSTONES = stringPreferencesKey("sync_tombstones_json")
        val PRO_ENTITLEMENT = stringPreferencesKey("pro_entitlement_json")
        val QUICK_LOOKUP_TOOLS = stringPreferencesKey("quick_lookup_tools_json")
    }

    val preferencesFlow: Flow<AppPreferences> = context.pangyiDataStore.data.map { prefs ->
        val vocab = runCatching {
            prefs[Keys.SAVED_VOCAB]?.let { json.decodeFromString<List<SavedVocabItem>>(it) }
        }.getOrNull() ?: emptyList()

        val heatmap = runCatching {
            prefs[Keys.HEATMAP]?.let { json.decodeFromString<Map<Long, Int>>(it) }
        }.getOrNull() ?: emptyMap()

        val recent = runCatching {
            prefs[Keys.RECENT_SEARCHES]?.let { json.decodeFromString<List<String>>(it) }
        }.getOrNull() ?: emptyList()

        val wrongIds = runCatching {
            prefs[Keys.EXAM_WRONG_IDS]?.let { json.decodeFromString<List<String>>(it) }
        }.getOrNull() ?: emptyList()

        val favSentences = runCatching {
            prefs[Keys.FAVORITE_SENTENCES]?.let { json.decodeFromString<List<SyncSentenceEntryV2>>(it) }
        }.getOrNull() ?: emptyList()

        val wbProgress = runCatching {
            prefs[Keys.WORDBOOK_PROGRESS]?.let { json.decodeFromString<Map<String, SyncWordbookProgressV2>>(it) }
        }.getOrNull() ?: emptyMap()

        val examScores = runCatching {
            prefs[Keys.EXAM_SCORES]?.let { json.decodeFromString<List<SyncExamScoreV2>>(it) }
        }.getOrNull() ?: emptyList()

        val readingProg = runCatching {
            prefs[Keys.READING_PROGRESS]?.let { json.decodeFromString<Map<String, SyncReadingProgressV2>>(it) }
        }.getOrNull() ?: emptyMap()

        val readingNotes = runCatching {
            prefs[Keys.READING_NOTES]?.let { json.decodeFromString<List<SyncReadingNoteV2>>(it) }
        }.getOrNull() ?: emptyList()

        val achievements = runCatching {
            prefs[Keys.UNLOCKED_ACHIEVEMENTS]?.let { json.decodeFromString<List<String>>(it) }
        }.getOrNull() ?: emptyList()

        val tombstones = runCatching {
            prefs[Keys.SYNC_TOMBSTONES]?.let { json.decodeFromString<SyncTombstonesV2>(it) }
        }.getOrNull() ?: SyncTombstonesV2()

        val proEntitlement = runCatching {
            prefs[Keys.PRO_ENTITLEMENT]?.let { json.decodeFromString<ProEntitlementSnapshot>(it) }
        }.getOrNull() ?: ProEntitlementSnapshot.FREE

        AppPreferences(
            interfaceLanguage = prefs[Keys.INTERFACE_LANGUAGE]?.let {
                runCatching { AppInterfaceLanguage.valueOf(it) }.getOrNull()
            } ?: AppInterfaceLanguage.CHINESE,
            theme = prefs[Keys.THEME]?.let { runCatching { AppThemePreference.valueOf(it) }.getOrNull() }
                ?: AppThemePreference.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            showStressHighlights = prefs[Keys.SHOW_STRESS] ?: true,
            fontScale = prefs[Keys.FONT_SCALE]?.let { runCatching { AppFontScalePreference.valueOf(it) }.getOrNull() }
                ?: AppFontScalePreference.STANDARD,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.90).coerceIn(0.65, 1.15),
            autoSpeakOnFlip = prefs[Keys.AUTO_SPEAK] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            ebbinghausIntensity = prefs[Keys.EBBINGHAUS]?.let {
                runCatching { EbbinghausIntensity.valueOf(it) }.getOrNull()
            } ?: EbbinghausIntensity.STANDARD,
            dailyReviewGoal = (prefs[Keys.DAILY_GOAL] ?: 15).coerceIn(5, 100),
            savedVocab = vocab,
            studyHeatmap = heatmap,
            recentSearches = recent,
            examWrongIds = wrongIds,
            cloudAuthToken = SecureTokenVault.decryptToken(prefs[Keys.CLOUD_AUTH_TOKEN] ?: ""),
            cloudUsername = prefs[Keys.CLOUD_USERNAME] ?: "",
            cloudDisplayName = prefs[Keys.CLOUD_DISPLAY_NAME] ?: "",
            cloudAvatarId = (prefs[Keys.CLOUD_AVATAR_ID] ?: PangyiAvatar.COSMONAUT.id)
                .ifBlank { PangyiAvatar.COSMONAUT.id },
            cloudStudyGoal = (prefs[Keys.CLOUD_STUDY_GOAL] ?: PangyiStudyGoal.CET4.id)
                .ifBlank { PangyiStudyGoal.CET4.id },
            cloudMottoRu = (prefs[Keys.CLOUD_MOTTO_RU] ?: PangyiRussianMottos.all.first().ruStressed)
                .ifBlank { PangyiRussianMottos.all.first().ruStressed },
            cloudApiBaseUrl = CloudApiSecurityGuard.normalizeSecureBaseUrl(
                prefs[Keys.CLOUD_API_BASE_URL] ?: ""
            ) ?: DEFAULT_CLOUD_API_BASE_URL,
            cloudLastSyncAt = prefs[Keys.CLOUD_LAST_SYNC_AT] ?: "",
            cloudAutoSyncEnabled = prefs[Keys.CLOUD_AUTO_SYNC] ?: true,
            cloudLastRank = prefs[Keys.CLOUD_LAST_RANK] ?: 0,
            cloudLeaderboardPublic = prefs[Keys.CLOUD_LEADERBOARD_PUBLIC] ?: false,
            focusTodaySeconds = prefs[Keys.FOCUS_TODAY_SECONDS] ?: 0,
            focusTotalSeconds = prefs[Keys.FOCUS_TOTAL_SECONDS] ?: 0,
            focusTodayEpochDay = prefs[Keys.FOCUS_TODAY_EPOCH_DAY] ?: 0L,
            cloudUserId = prefs[Keys.CLOUD_USER_ID] ?: "",
            cloudLastSyncedUserId = prefs[Keys.CLOUD_LAST_SYNCED_USER_ID] ?: "",
            cloudSyncAuthorized = prefs[Keys.CLOUD_SYNC_AUTHORIZED] ?: false,
            cloudSyncRevision = prefs[Keys.CLOUD_SYNC_REVISION] ?: 0,
            favoriteSentences = favSentences,
            wordbookProgress = wbProgress,
            examScores = examScores,
            readingProgress = readingProg,
            readingNotes = readingNotes,
            unlockedAchievements = achievements,
            syncTombstones = tombstones,
            proEntitlement = proEntitlement,
            quickLookupToolsJson = prefs[Keys.QUICK_LOOKUP_TOOLS] ?: ""
        )
    }

    /**
     * Upgrades any legacy plaintext Bearer token already persisted in DataStore to
     * hardware-backed Keystore AES-256-GCM ciphertext without forcing re-login.
     */
    suspend fun migratePlaintextTokenIfNeeded() {
        context.pangyiDataStore.edit { prefs ->
            val raw = prefs[Keys.CLOUD_AUTH_TOKEN].orEmpty().trim()
            if (raw.isNotEmpty() && !SecureTokenVault.isEncrypted(raw)) {
                val sealed = SecureTokenVault.encryptToken(raw)
                if (SecureTokenVault.isEncrypted(sealed)) {
                    prefs[Keys.CLOUD_AUTH_TOKEN] = sealed
                }
            }
        }
    }

    suspend fun updateCloudSession(
        token: String,
        username: String,
        displayName: String,
        avatarId: String? = null,
        studyGoal: String? = null,
        mottoRu: String? = null,
        userId: String? = null,
        leaderboardPublic: Boolean? = null
    ) {
        context.pangyiDataStore.edit {
            val prevUserId = (it[Keys.CLOUD_USER_ID] ?: "").ifBlank { it[Keys.CLOUD_LAST_SYNCED_USER_ID] ?: "" }
            val prevUsername = it[Keys.CLOUD_USERNAME] ?: ""
            val cleanUid = userId?.trim().orEmpty()
            val cleanUsername = username.trim()
            val switchedAccount =
                (cleanUid.isNotEmpty() && prevUserId.isNotEmpty() && prevUserId != cleanUid) ||
                    (cleanUsername.isNotEmpty() && prevUsername.isNotEmpty() && !prevUsername.equals(cleanUsername, ignoreCase = true))
            if (cleanUid.isNotEmpty()) {
                it[Keys.CLOUD_USER_ID] = cleanUid
            }
            if (switchedAccount) {
                // Account switch: isolate Pro entitlement, sync tombstones, revision & fail-closed leaderboard visibility
                it[Keys.CLOUD_SYNC_REVISION] = 0
                it[Keys.CLOUD_LEADERBOARD_PUBLIC] = false
                it[Keys.PRO_ENTITLEMENT] = ""
                it[Keys.SYNC_TOMBSTONES] = ""
            }
            it[Keys.CLOUD_AUTH_TOKEN] = SecureTokenVault.encryptToken(token)
            it[Keys.CLOUD_USERNAME] = cleanUsername
            it[Keys.CLOUD_DISPLAY_NAME] = displayName
            if (!avatarId.isNullOrBlank()) it[Keys.CLOUD_AVATAR_ID] = avatarId
            if (!studyGoal.isNullOrBlank()) it[Keys.CLOUD_STUDY_GOAL] = studyGoal
            if (!mottoRu.isNullOrBlank()) it[Keys.CLOUD_MOTTO_RU] = mottoRu
            if (leaderboardPublic != null) {
                it[Keys.CLOUD_LEADERBOARD_PUBLIC] = leaderboardPublic
            }
        }
    }

    suspend fun updateCloudLeaderboardPublic(isPublic: Boolean) {
        context.pangyiDataStore.edit { it[Keys.CLOUD_LEADERBOARD_PUBLIC] = isPublic }
    }

    suspend fun updateCloudSyncAuthorized(authorized: Boolean) {
        context.pangyiDataStore.edit { it[Keys.CLOUD_SYNC_AUTHORIZED] = authorized }
    }

    suspend fun recordCloudSyncState(revision: Int, syncedAtISO: String, userId: String) {
        context.pangyiDataStore.edit {
            if (revision >= 0) it[Keys.CLOUD_SYNC_REVISION] = revision
            if (syncedAtISO.isNotBlank()) it[Keys.CLOUD_LAST_SYNC_AT] = syncedAtISO
            if (userId.isNotBlank()) it[Keys.CLOUD_LAST_SYNCED_USER_ID] = userId
        }
    }

    suspend fun updateArenaProfile(
        displayName: String,
        avatarId: String,
        studyGoal: String,
        mottoRu: String
    ) {
        context.pangyiDataStore.edit {
            if (displayName.isNotBlank()) it[Keys.CLOUD_DISPLAY_NAME] = displayName.trim()
            it[Keys.CLOUD_AVATAR_ID] = avatarId
            it[Keys.CLOUD_STUDY_GOAL] = studyGoal
            it[Keys.CLOUD_MOTTO_RU] = mottoRu
        }
    }

    suspend fun addFocusSeconds(deltaSeconds: Int) {
        if (deltaSeconds <= 0) return
        val today = LocalDate.now().toEpochDay()
        context.pangyiDataStore.edit { prefs ->
            val savedDay = prefs[Keys.FOCUS_TODAY_EPOCH_DAY] ?: 0L
            val curToday = if (savedDay == today) (prefs[Keys.FOCUS_TODAY_SECONDS] ?: 0) else 0
            val curTotal = prefs[Keys.FOCUS_TOTAL_SECONDS] ?: 0
            prefs[Keys.FOCUS_TODAY_EPOCH_DAY] = today
            prefs[Keys.FOCUS_TODAY_SECONDS] = (curToday + deltaSeconds).coerceAtMost(16 * 3600)
            prefs[Keys.FOCUS_TOTAL_SECONDS] = curTotal + deltaSeconds
        }
    }

    suspend fun updateCloudDisplayName(displayName: String) {
        val clean = displayName.trim()
        if (clean.isEmpty()) return
        context.pangyiDataStore.edit { it[Keys.CLOUD_DISPLAY_NAME] = clean }
    }

    suspend fun updateCloudAutoSync(enabled: Boolean) {
        context.pangyiDataStore.edit { it[Keys.CLOUD_AUTO_SYNC] = enabled }
    }

    suspend fun updateCloudLastRank(rank: Int) {
        if (rank > 0) {
            context.pangyiDataStore.edit { it[Keys.CLOUD_LAST_RANK] = rank }
        }
    }

    suspend fun clearCloudSession() {
        context.pangyiDataStore.edit {
            it[Keys.CLOUD_AUTH_TOKEN] = ""
            it[Keys.CLOUD_USERNAME] = ""
            it[Keys.CLOUD_DISPLAY_NAME] = ""
            it[Keys.CLOUD_USER_ID] = ""
            it[Keys.CLOUD_LAST_SYNCED_USER_ID] = ""
            it[Keys.CLOUD_SYNC_AUTHORIZED] = false
            it[Keys.CLOUD_SYNC_REVISION] = 0
            it[Keys.CLOUD_LAST_SYNC_AT] = ""
            it[Keys.CLOUD_LAST_RANK] = 0
            it[Keys.CLOUD_LEADERBOARD_PUBLIC] = false
            it[Keys.PRO_ENTITLEMENT] = ""
            it[Keys.SYNC_TOMBSTONES] = ""
        }
    }

    suspend fun updateProEntitlement(snapshot: ProEntitlementSnapshot) {
        context.pangyiDataStore.edit {
            it[Keys.PRO_ENTITLEMENT] = json.encodeToString(snapshot)
        }
    }

    suspend fun updateQuickLookupToolsJson(rawJson: String) {
        context.pangyiDataStore.edit {
            it[Keys.QUICK_LOOKUP_TOOLS] = rawJson
        }
    }

    suspend fun updateCloudApiBaseUrl(url: String) {
        val clean = CloudApiSecurityGuard.normalizeSecureBaseUrl(url) ?: return
        context.pangyiDataStore.edit { it[Keys.CLOUD_API_BASE_URL] = clean }
    }

    suspend fun updateCloudLastSyncAt(isoTime: String) {
        context.pangyiDataStore.edit { it[Keys.CLOUD_LAST_SYNC_AT] = isoTime }
    }

    suspend fun updateInterfaceLanguage(language: AppInterfaceLanguage) {
        context.pangyiDataStore.edit { it[Keys.INTERFACE_LANGUAGE] = language.name }
    }

    suspend fun updateTheme(theme: AppThemePreference) {
        context.pangyiDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        context.pangyiDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateShowStress(enabled: Boolean) {
        context.pangyiDataStore.edit { it[Keys.SHOW_STRESS] = enabled }
    }

    suspend fun updateFontScale(scale: AppFontScalePreference) {
        context.pangyiDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun updateSpeechRate(rate: Double) {
        context.pangyiDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.65, 1.15) }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.pangyiDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateHaptics(enabled: Boolean) {
        context.pangyiDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun updateEbbinghausIntensity(intensity: EbbinghausIntensity) {
        context.pangyiDataStore.edit { it[Keys.EBBINGHAUS] = intensity.name }
    }

    suspend fun updateDailyGoal(goal: Int) {
        context.pangyiDataStore.edit { it[Keys.DAILY_GOAL] = goal.coerceIn(5, 100) }
    }

    suspend fun resetDisplayPreferences() {
        context.pangyiDataStore.edit {
            it[Keys.THEME] = AppThemePreference.SYSTEM.name
            it[Keys.DYNAMIC_COLOR] = false
            it[Keys.SHOW_STRESS] = true
            it[Keys.FONT_SCALE] = AppFontScalePreference.STANDARD.name
            it[Keys.SPEECH_RATE] = 0.90
            it[Keys.AUTO_SPEAK] = true
            it[Keys.HAPTICS] = true
            it[Keys.EBBINGHAUS] = EbbinghausIntensity.STANDARD.name
            it[Keys.DAILY_GOAL] = 15
        }
    }

    suspend fun importBackupJson(rawJson: String): Result<PangyiBackupPayload> {
        val parsed = PangyiBackupCodec.decode(rawJson)
        val payload = parsed.getOrElse { return Result.failure(it) }
        context.pangyiDataStore.edit { prefs ->
            prefs[Keys.INTERFACE_LANGUAGE] = runCatching { AppInterfaceLanguage.valueOf(payload.interfaceLanguage) }.getOrDefault(AppInterfaceLanguage.CHINESE).name
            prefs[Keys.THEME] = runCatching { AppThemePreference.valueOf(payload.theme) }.getOrDefault(AppThemePreference.SYSTEM).name
            prefs[Keys.DYNAMIC_COLOR] = payload.dynamicColor
            prefs[Keys.SHOW_STRESS] = payload.showStressHighlights
            prefs[Keys.FONT_SCALE] = runCatching { AppFontScalePreference.valueOf(payload.fontScale) }.getOrDefault(AppFontScalePreference.STANDARD).name
            prefs[Keys.SPEECH_RATE] = payload.speechRate.coerceIn(0.65, 1.15)
            prefs[Keys.AUTO_SPEAK] = payload.autoSpeakOnFlip
            prefs[Keys.HAPTICS] = payload.hapticsEnabled
            prefs[Keys.EBBINGHAUS] = runCatching { EbbinghausIntensity.valueOf(payload.ebbinghausIntensity) }.getOrDefault(EbbinghausIntensity.STANDARD).name
            prefs[Keys.DAILY_GOAL] = payload.dailyReviewGoal.coerceIn(5, 100)
            prefs[Keys.SAVED_VOCAB] = json.encodeToString(payload.savedVocab)
            prefs[Keys.HEATMAP] = json.encodeToString(payload.studyHeatmap)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(payload.recentSearches.take(12))
            prefs[Keys.EXAM_WRONG_IDS] = json.encodeToString(payload.examWrongIds)
        }
        return Result.success(payload)
    }

    suspend fun mergeCloudSnapshotJson(
        rawJson: String,
        currentPrefs: AppPreferences,
        remoteRevision: Int? = null,
        syncedAtISO: String? = null
    ): Result<CrossPlatformMergeOutcome> {
        val merged = CrossPlatformSyncBridge.parseAndMerge(rawJson, currentPrefs)
        val outcome = merged.getOrElse { return Result.failure(it) }
        context.pangyiDataStore.edit { prefs ->
            prefs[Keys.SAVED_VOCAB] = json.encodeToString(outcome.mergedVocab)
            prefs[Keys.HEATMAP] = json.encodeToString(outcome.mergedHeatmap)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(outcome.mergedRecentSearches)
            prefs[Keys.EXAM_WRONG_IDS] = json.encodeToString(outcome.mergedExamWrongIds)
            prefs[Keys.FAVORITE_SENTENCES] = json.encodeToString(outcome.mergedSentences)
            prefs[Keys.WORDBOOK_PROGRESS] = json.encodeToString(outcome.mergedWordbookProgress)
            prefs[Keys.EXAM_SCORES] = json.encodeToString(outcome.mergedExamScores)
            prefs[Keys.READING_PROGRESS] = json.encodeToString(outcome.mergedReadingProgress)
            prefs[Keys.READING_NOTES] = json.encodeToString(outcome.mergedReadingNotes)
            prefs[Keys.UNLOCKED_ACHIEVEMENTS] = json.encodeToString(outcome.mergedAchievements)
            prefs[Keys.SYNC_TOMBSTONES] = json.encodeToString(outcome.mergedTombstones)
            if (outcome.mergedFocusTotalSeconds > (prefs[Keys.FOCUS_TOTAL_SECONDS] ?: 0)) {
                prefs[Keys.FOCUS_TOTAL_SECONDS] = outcome.mergedFocusTotalSeconds
            }
            outcome.mergedDailyReviewGoal?.let { prefs[Keys.DAILY_GOAL] = it.coerceIn(5, 100) }
            outcome.mergedEbbinghausIntensity?.let { prefs[Keys.EBBINGHAUS] = it.name }
            outcome.mergedProfile?.let { prof ->
                if (prof.displayName.isNotBlank()) prefs[Keys.CLOUD_DISPLAY_NAME] = prof.displayName
                if (prof.avatarId.isNotBlank()) prefs[Keys.CLOUD_AVATAR_ID] = prof.avatarId
                if (prof.studyGoal.isNotBlank()) prefs[Keys.CLOUD_STUDY_GOAL] = prof.studyGoal
                if (prof.mottoRu.isNotBlank()) prefs[Keys.CLOUD_MOTTO_RU] = prof.mottoRu
            }
            if (remoteRevision != null && remoteRevision > 0) {
                prefs[Keys.CLOUD_SYNC_REVISION] = remoteRevision
            }
            if (!syncedAtISO.isNullOrBlank()) {
                prefs[Keys.CLOUD_LAST_SYNC_AT] = syncedAtISO
            }
            if (currentPrefs.cloudUserId.isNotBlank()) {
                prefs[Keys.CLOUD_LAST_SYNCED_USER_ID] = currentPrefs.cloudUserId
            }
        }
        return Result.success(outcome)
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.pangyiDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.RECENT_SEARCHES]?.let { json.decodeFromString<List<String>>(it) }
            }.getOrNull()?.toMutableList() ?: mutableListOf()
            current.removeAll { it.equals(clean, ignoreCase = true) }
            current.add(0, clean)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(current.take(12))
        }
    }

    suspend fun clearRecentSearches() {
        context.pangyiDataStore.edit { it[Keys.RECENT_SEARCHES] = "[]" }
    }

    suspend fun recordExamWrong(questionId: String) {
        context.pangyiDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.EXAM_WRONG_IDS]?.let { json.decodeFromString<List<String>>(it) }
            }.getOrNull()?.toMutableList() ?: mutableListOf()
            if (questionId !in current) {
                current.add(0, questionId)
                prefs[Keys.EXAM_WRONG_IDS] = json.encodeToString(current)
            }
        }
    }

    suspend fun removeExamWrong(questionId: String) {
        context.pangyiDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.EXAM_WRONG_IDS]?.let { json.decodeFromString<List<String>>(it) }
            }.getOrNull()?.toMutableList() ?: return@edit
            if (current.remove(questionId)) {
                prefs[Keys.EXAM_WRONG_IDS] = json.encodeToString(current)
            }
        }
    }

    suspend fun clearExamWrong() {
        context.pangyiDataStore.edit { it[Keys.EXAM_WRONG_IDS] = "[]" }
    }

    suspend fun toggleSaveVocab(lexeme: Lexeme, todayEpochDay: Long) {
        context.pangyiDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.SAVED_VOCAB]?.let { json.decodeFromString<List<SavedVocabItem>>(it) }
            }.getOrNull()?.toMutableList() ?: mutableListOf()

            val tombs = runCatching {
                prefs[Keys.SYNC_TOMBSTONES]?.let { json.decodeFromString<SyncTombstonesV2>(it) }
            }.getOrNull() ?: SyncTombstonesV2()
            val existingIdx = current.indexOfFirst { it.id == lexeme.id || it.lemma == lexeme.lemma }
            if (existingIdx >= 0) {
                val removed = current.removeAt(existingIdx)
                val nowIso = Instant.now().toString()
                val updatedVocabTombs = tombs.vocab
                    .filterNot { it.id.equals(removed.id, ignoreCase = true) || it.id.equals(removed.lemma, ignoreCase = true) } +
                    SyncTombstoneEntry(id = removed.id, deletedAtISO = nowIso)
                prefs[Keys.SYNC_TOMBSTONES] = json.encodeToString(tombs.copy(vocab = updatedVocabTombs.takeLast(500)))
            } else {
                current.add(
                    0,
                    SavedVocabItem(
                        id = lexeme.id,
                        lemma = lexeme.lemma,
                        stress = lexeme.stress.ifBlank { lexeme.lemma },
                        gloss = lexeme.gloss,
                        stage = 0,
                        nextReviewEpochDay = todayEpochDay
                    )
                )
                // Re-adding removes any older tombstone for this word
                val cleanedTombs = tombs.vocab.filterNot {
                    it.id.equals(lexeme.id, ignoreCase = true) || it.id.equals(lexeme.lemma, ignoreCase = true)
                }
                prefs[Keys.SYNC_TOMBSTONES] = json.encodeToString(tombs.copy(vocab = cleanedTombs))
            }
            prefs[Keys.SAVED_VOCAB] = json.encodeToString(current)
        }
    }

    suspend fun gradeVocabItem(
        itemId: String,
        remembered: Boolean,
        intensity: EbbinghausIntensity,
        todayEpochDay: Long
    ) {
        context.pangyiDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.SAVED_VOCAB]?.let { json.decodeFromString<List<SavedVocabItem>>(it) }
            }.getOrNull()?.toMutableList() ?: return@edit

            val idx = current.indexOfFirst { it.id == itemId }
            if (idx >= 0) {
                val old = current[idx]
                val (newStage, nextDay) = EbbinghausEngine.nextReviewDay(
                    currentStage = old.stage,
                    remembered = remembered,
                    intensity = intensity,
                    todayEpochDay = todayEpochDay
                )
                current[idx] = old.copy(
                    stage = newStage,
                    nextReviewEpochDay = nextDay,
                    correctCount = old.correctCount + if (remembered) 1 else 0,
                    wrongCount = old.wrongCount + if (!remembered) 1 else 0
                )
                prefs[Keys.SAVED_VOCAB] = json.encodeToString(current)
            }
        }
    }

    suspend fun recordStudyActivity(epochDay: Long, increment: Int = 1) {
        context.pangyiDataStore.edit { prefs ->
            val map = runCatching {
                prefs[Keys.HEATMAP]?.let { json.decodeFromString<Map<Long, Int>>(it) }
            }.getOrNull()?.toMutableMap() ?: mutableMapOf()
            map[epochDay] = (map[epochDay] ?: 0) + increment
            prefs[Keys.HEATMAP] = json.encodeToString(map)
        }
    }
}
