package app.pangyi.android.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.pangyiDataStore by preferencesDataStore(name = "pangyi_prefs")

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

enum class EbbinghausIntensity(val titleZh: String, val intervalsDays: List<Int>) {
    RELAXED("轻松护肝", listOf(1, 2, 4, 8, 16, 32, 64)),
    STANDARD("标准艾宾浩斯", listOf(1, 2, 4, 7, 15, 30, 60)),
    INTENSIVE("高考冲刺", listOf(1, 1, 2, 4, 7, 14, 30))
}

data class AppPreferences(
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
    val cloudApiBaseUrl: String = DEFAULT_CLOUD_API_BASE_URL,
    val cloudLastSyncAt: String = "",
    val cloudAutoSyncEnabled: Boolean = true,
    val cloudLastRank: Int = 0
) {
    val isCloudLoggedIn: Boolean
        get() = cloudAuthToken.isNotBlank() && cloudUsername.isNotBlank()
}

@Serializable
data class PangyiBackupPayload(
    val schemaVersion: Int = 1,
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
    private val codecJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(prefs: AppPreferences): String {
        val payload = PangyiBackupPayload(
            schemaVersion = 1,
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
        codecJson.decodeFromString<PangyiBackupPayload>(rawJson.trim())
    }
}

class AppPreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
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
        val CLOUD_API_BASE_URL = stringPreferencesKey("cloud_api_base_url")
        val CLOUD_LAST_SYNC_AT = stringPreferencesKey("cloud_last_sync_at")
        val CLOUD_AUTO_SYNC = booleanPreferencesKey("cloud_auto_sync")
        val CLOUD_LAST_RANK = intPreferencesKey("cloud_last_rank")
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

        AppPreferences(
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
            cloudAuthToken = prefs[Keys.CLOUD_AUTH_TOKEN] ?: "",
            cloudUsername = prefs[Keys.CLOUD_USERNAME] ?: "",
            cloudDisplayName = prefs[Keys.CLOUD_DISPLAY_NAME] ?: "",
            cloudApiBaseUrl = (prefs[Keys.CLOUD_API_BASE_URL] ?: DEFAULT_CLOUD_API_BASE_URL)
                .ifBlank { DEFAULT_CLOUD_API_BASE_URL },
            cloudLastSyncAt = prefs[Keys.CLOUD_LAST_SYNC_AT] ?: "",
            cloudAutoSyncEnabled = prefs[Keys.CLOUD_AUTO_SYNC] ?: true,
            cloudLastRank = prefs[Keys.CLOUD_LAST_RANK] ?: 0
        )
    }

    suspend fun updateCloudSession(token: String, username: String, displayName: String) {
        context.pangyiDataStore.edit {
            it[Keys.CLOUD_AUTH_TOKEN] = token
            it[Keys.CLOUD_USERNAME] = username
            it[Keys.CLOUD_DISPLAY_NAME] = displayName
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
            it[Keys.CLOUD_LAST_RANK] = 0
        }
    }

    suspend fun updateCloudApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/').ifBlank { DEFAULT_CLOUD_API_BASE_URL }
        context.pangyiDataStore.edit { it[Keys.CLOUD_API_BASE_URL] = clean }
    }

    suspend fun updateCloudLastSyncAt(isoTime: String) {
        context.pangyiDataStore.edit { it[Keys.CLOUD_LAST_SYNC_AT] = isoTime }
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
        currentPrefs: AppPreferences
    ): Result<CrossPlatformMergeOutcome> {
        val merged = CrossPlatformSyncBridge.parseAndMerge(rawJson, currentPrefs)
        val outcome = merged.getOrElse { return Result.failure(it) }
        context.pangyiDataStore.edit { prefs ->
            prefs[Keys.SAVED_VOCAB] = json.encodeToString(outcome.mergedVocab)
            prefs[Keys.HEATMAP] = json.encodeToString(outcome.mergedHeatmap)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(outcome.mergedRecentSearches)
            prefs[Keys.EXAM_WRONG_IDS] = json.encodeToString(outcome.mergedExamWrongIds)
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

            val existingIdx = current.indexOfFirst { it.id == lexeme.id || it.lemma == lexeme.lemma }
            if (existingIdx >= 0) {
                current.removeAt(existingIdx)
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
