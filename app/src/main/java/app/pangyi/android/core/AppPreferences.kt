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
    val examWrongIds: List<String> = emptyList()
)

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
            examWrongIds = wrongIds
        )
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
