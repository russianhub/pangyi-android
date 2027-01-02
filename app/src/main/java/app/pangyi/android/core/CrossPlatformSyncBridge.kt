package app.pangyi.android.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import kotlin.math.max

/**
 * Unified Cross-Platform Sync Schema v2 (iOS <-> Android).
 * Covers all 8 required data domains + tombstones for deletion sync + v1 backward compatibility.
 */
@Serializable
data class SyncProfileV2(
    val displayName: String = "",
    val avatarId: String = "matryoshka",
    val studyGoal: String = "cet4",
    val mottoRu: String = "Терпе́ние и труд всё перетру́т",
    val isAnonymousOnBoard: Boolean = true,
    val updatedAtISO: String = ""
)

@Serializable
data class SyncVocabEntryV2(
    val id: String = "",
    val lemma: String = "",
    val stress: String = "",
    val gloss: String = "",
    val stage: Int = 0,
    val nextReviewEpochDay: Long = 0L,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val updatedAtISO: String = ""
)

@Serializable
data class SyncSentenceEntryV2(
    val id: String = "",
    val russianText: String = "",
    val stressedText: String = "",
    val chineseMeaning: String = "",
    val contextSentence: String = "",
    val updatedAtISO: String = ""
)

@Serializable
data class SyncWordbookProgressV2(
    val bookId: String = "",
    val learnedIds: List<String> = emptyList(),
    val masteredIds: List<String> = emptyList(),
    val lastIndex: Int = 0,
    val updatedAtISO: String = ""
)

@Serializable
data class SyncExamScoreV2(
    val examId: String = "",
    val score: Int = 0,
    val total: Int = 0,
    val completedAtISO: String = ""
)

@Serializable
data class SyncReadingProgressV2(
    val articleId: String = "",
    val percent: Int = 0,
    val completed: Boolean = false,
    val updatedAtISO: String = ""
)

@Serializable
data class SyncReadingNoteV2(
    val id: String = "",
    val articleId: String = "",
    val quote: String = "",
    val note: String = "",
    val updatedAtISO: String = ""
)

@Serializable
data class SyncTombstoneEntry(
    val id: String = "",
    val deletedAtISO: String = ""
)

@Serializable
data class SyncTombstonesV2(
    val vocab: List<SyncTombstoneEntry> = emptyList(),
    val sentences: List<SyncTombstoneEntry> = emptyList(),
    val notes: List<SyncTombstoneEntry> = emptyList(),
    val examWrong: List<SyncTombstoneEntry> = emptyList()
)

@Serializable
data class SyncGoalsV2(
    val dailyReviewGoal: Int = 15,
    val ebbinghausIntensity: String = EbbinghausIntensity.STANDARD.name,
    val leaderboardScore: Int = 0,
    val updatedAtISO: String = ""
)

@Serializable
data class PangyiUnifiedSyncV2(
    val schemaVersion: Int = 2,
    val platform: String = "android",
    val generatedAtISO: String = "",
    val profile: SyncProfileV2 = SyncProfileV2(),
    val savedWords: List<SyncVocabEntryV2> = emptyList(),
    val favoriteSentences: List<SyncSentenceEntryV2> = emptyList(),
    val wordbookProgress: Map<String, SyncWordbookProgressV2> = emptyMap(),
    val examWrongIds: List<String> = emptyList(),
    val examScores: List<SyncExamScoreV2> = emptyList(),
    val readingProgress: Map<String, SyncReadingProgressV2> = emptyMap(),
    val readingNotes: List<SyncReadingNoteV2> = emptyList(),
    val studyHeatmap: Map<String, Int> = emptyMap(),
    val checkInDates: List<String> = emptyList(),
    val focusDailySeconds: Map<String, Int> = emptyMap(),
    val focusTotalSeconds: Int = 0,
    val unlockedAchievements: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val goals: SyncGoalsV2 = SyncGoalsV2(),
    val tombstones: SyncTombstonesV2 = SyncTombstonesV2()
)

// Legacy v1 iOS LocalBackupBundle bridge
@Serializable
data class IosStudyItemBridge(
    val id: String = "",
    val kind: String = "word",
    val russianText: String = "",
    val stressedText: String? = null,
    val lemma: String? = null,
    val chineseMeaning: String = ""
)

@Serializable
data class IosLookupHistoryBridge(
    val query: String = ""
)

@Serializable
data class IosBackupBridgePayload(
    val schemaVersion: Int = 1,
    val items: List<IosStudyItemBridge> = emptyList(),
    val checkInDates: List<String> = emptyList(),
    val lookupHistory: List<IosLookupHistoryBridge> = emptyList()
)

data class CrossPlatformMergeOutcome(
    val mergedVocab: List<SavedVocabItem>,
    val mergedHeatmap: Map<Long, Int>,
    val mergedRecentSearches: List<String>,
    val mergedExamWrongIds: List<String>,
    val addedVocabCount: Int,
    val addedCheckInDays: Int,
    val detectedFormat: String, // "unified-v2", "ios-v1", "android-v1"
    val mergedSentences: List<SyncSentenceEntryV2> = emptyList(),
    val mergedWordbookProgress: Map<String, SyncWordbookProgressV2> = emptyMap(),
    val mergedExamScores: List<SyncExamScoreV2> = emptyList(),
    val mergedReadingProgress: Map<String, SyncReadingProgressV2> = emptyMap(),
    val mergedReadingNotes: List<SyncReadingNoteV2> = emptyList(),
    val mergedFocusTotalSeconds: Int = 0,
    val mergedAchievements: List<String> = emptyList(),
    val mergedTombstones: SyncTombstonesV2 = SyncTombstonesV2(),
    val mergedDailyReviewGoal: Int? = null,
    val mergedEbbinghausIntensity: EbbinghausIntensity? = null,
    val mergedProfile: SyncProfileV2? = null,
    val deletedVocabCount: Int = 0
)

object CrossPlatformSyncBridge {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Maps both iOS (`GENTLE`/`STANDARD`/`SPRINT`) and Android (`RELAXED`/`STANDARD`/`INTENSIVE`)
     * Ebbinghaus intensity identifiers symmetrically.
     */
    fun parseEbbinghausIntensity(raw: String): EbbinghausIntensity? = when (raw.trim().uppercase()) {
        "GENTLE", "RELAXED" -> EbbinghausIntensity.RELAXED
        "STANDARD" -> EbbinghausIntensity.STANDARD
        "SPRINT", "INTENSIVE" -> EbbinghausIntensity.INTENSIVE
        else -> null
    }

    fun encodeV2(
        prefs: AppPreferences,
        nowISO: String = Instant.now().toString(),
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): String {
        val scoreSummary = CloudScoreCalculator.compute(prefs, todayEpochDay)
        val checkInDates = prefs.studyHeatmap
            .filterValues { it > 0 }
            .keys
            .sorted()
            .map { LocalDate.ofEpochDay(it).toString() }
        val todayIso = LocalDate.ofEpochDay(todayEpochDay).toString()
        val focusMap = buildMap<String, Int> {
            if (prefs.effectiveTodayFocusSeconds > 0) {
                put(todayIso, prefs.effectiveTodayFocusSeconds)
            }
        }
        val payload = PangyiUnifiedSyncV2(
            schemaVersion = 2,
            platform = "android",
            generatedAtISO = nowISO,
            profile = SyncProfileV2(
                displayName = prefs.cloudDisplayName,
                avatarId = prefs.cloudAvatarId,
                studyGoal = prefs.cloudStudyGoal,
                mottoRu = prefs.cloudMottoRu,
                updatedAtISO = nowISO
            ),
            savedWords = prefs.savedVocab.map {
                SyncVocabEntryV2(
                    id = it.id,
                    lemma = it.lemma,
                    stress = it.stress,
                    gloss = it.gloss,
                    stage = it.stage,
                    nextReviewEpochDay = it.nextReviewEpochDay,
                    correctCount = it.correctCount,
                    wrongCount = it.wrongCount,
                    updatedAtISO = nowISO
                )
            },
            favoriteSentences = prefs.favoriteSentences,
            wordbookProgress = prefs.wordbookProgress,
            examWrongIds = prefs.examWrongIds,
            examScores = prefs.examScores,
            readingProgress = prefs.readingProgress,
            readingNotes = prefs.readingNotes,
            studyHeatmap = prefs.studyHeatmap.mapKeys { it.key.toString() },
            checkInDates = checkInDates,
            focusDailySeconds = focusMap,
            focusTotalSeconds = prefs.focusTotalSeconds,
            unlockedAchievements = prefs.unlockedAchievements,
            recentSearches = prefs.recentSearches,
            goals = SyncGoalsV2(
                dailyReviewGoal = prefs.dailyReviewGoal,
                ebbinghausIntensity = prefs.ebbinghausIntensity.name,
                leaderboardScore = scoreSummary.score,
                updatedAtISO = nowISO
            ),
            tombstones = prefs.syncTombstones
        )
        return json.encodeToString(payload)
    }

    /**
     * Parses Unified Sync v2, legacy iOS LocalBackupBundle v1, OR legacy Android PangyiBackupPayload v1,
     * and performs a deterministic, tombstone-aware cross-platform merge with [currentPrefs].
     */
    fun parseAndMerge(
        rawJson: String,
        currentPrefs: AppPreferences,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Result<CrossPlatformMergeOutcome> = runCatching {
        val trimmed = rawJson.trim()
        val obj = json.parseToJsonElement(trimmed).let {
            it as? kotlinx.serialization.json.JsonObject ?: error("Root JSON must be an object")
        }

        val isUnifiedV2 = "savedWords" in obj || "tombstones" in obj || "wordbookProgress" in obj
        val looksLikeIosV1 = !isUnifiedV2 && ("items" in obj || "checkInDates" in obj) && "savedVocab" !in obj

        when {
            isUnifiedV2 -> {
                val remote = json.decodeFromString<PangyiUnifiedSyncV2>(trimmed)
                mergeUnifiedV2(currentPrefs, remote, todayEpochDay)
            }
            looksLikeIosV1 -> {
                val iosPayload = json.decodeFromString<IosBackupBridgePayload>(trimmed)
                val convertedVocab = iosPayload.items.filter { it.kind != "sentence" }.mapNotNull { item ->
                    val lemma = (item.lemma?.takeIf { it.isNotBlank() } ?: item.russianText).trim()
                    if (lemma.isEmpty()) return@mapNotNull null
                    val stress = (item.stressedText?.takeIf { it.isNotBlank() } ?: item.russianText).trim()
                    SyncVocabEntryV2(
                        id = item.id.ifBlank { "ios_${lemma.lowercase()}" },
                        lemma = lemma,
                        stress = stress.ifBlank { lemma },
                        gloss = item.chineseMeaning.ifBlank { "俄语生词" },
                        stage = 0,
                        nextReviewEpochDay = todayEpochDay
                    )
                }
                val convertedSentences = iosPayload.items.filter { it.kind == "sentence" }.mapNotNull { item ->
                    if (item.russianText.isBlank()) return@mapNotNull null
                    SyncSentenceEntryV2(
                        id = item.id.ifBlank { "sent_${item.russianText.lowercase().take(24)}" },
                        russianText = item.russianText,
                        stressedText = item.stressedText ?: item.russianText,
                        chineseMeaning = item.chineseMeaning
                    )
                }
                val remoteV2 = PangyiUnifiedSyncV2(
                    schemaVersion = 1,
                    platform = "ios",
                    savedWords = convertedVocab,
                    favoriteSentences = convertedSentences,
                    checkInDates = iosPayload.checkInDates,
                    recentSearches = iosPayload.lookupHistory.mapNotNull { it.query.trim().takeIf { q -> q.length >= 2 } }
                )
                mergeUnifiedV2(currentPrefs, remoteV2, todayEpochDay, detectedFormatOverride = "ios")
            }
            else -> {
                val androidPayload = PangyiBackupCodec.decode(trimmed).getOrThrow()
                val remoteV2 = PangyiUnifiedSyncV2(
                    schemaVersion = 1,
                    platform = "android",
                    savedWords = androidPayload.savedVocab.map {
                        SyncVocabEntryV2(
                            id = it.id,
                            lemma = it.lemma,
                            stress = it.stress,
                            gloss = it.gloss,
                            stage = it.stage,
                            nextReviewEpochDay = it.nextReviewEpochDay,
                            correctCount = it.correctCount,
                            wrongCount = it.wrongCount
                        )
                    },
                    studyHeatmap = androidPayload.studyHeatmap.mapKeys { it.key.toString() },
                    recentSearches = androidPayload.recentSearches,
                    examWrongIds = androidPayload.examWrongIds
                )
                mergeUnifiedV2(currentPrefs, remoteV2, todayEpochDay, detectedFormatOverride = "android")
            }
        }
    }

    private fun mergeTombstoneLists(
        a: List<SyncTombstoneEntry>,
        b: List<SyncTombstoneEntry>
    ): List<SyncTombstoneEntry> {
        val byId = linkedMapOf<String, SyncTombstoneEntry>()
        for (entry in a + b) {
            val key = entry.id.trim().lowercase()
            if (key.isEmpty()) continue
            val prev = byId[key]
            if (prev == null || entry.deletedAtISO > prev.deletedAtISO) {
                byId[key] = entry
            }
        }
        return byId.values.take(500)
    }

    private fun mergeUnifiedV2(
        currentPrefs: AppPreferences,
        remote: PangyiUnifiedSyncV2,
        todayEpochDay: Long,
        detectedFormatOverride: String? = null
    ): CrossPlatformMergeOutcome {
        // 1. Merge tombstones (latest deletion timestamp wins per entity id)
        val mergedTombstones = SyncTombstonesV2(
            vocab = mergeTombstoneLists(currentPrefs.syncTombstones.vocab, remote.tombstones.vocab),
            sentences = mergeTombstoneLists(currentPrefs.syncTombstones.sentences, remote.tombstones.sentences),
            notes = mergeTombstoneLists(currentPrefs.syncTombstones.notes, remote.tombstones.notes),
            examWrong = mergeTombstoneLists(currentPrefs.syncTombstones.examWrong, remote.tombstones.examWrong)
        )
        val vocabTombstoneMap = mergedTombstones.vocab.associateBy { it.id.lowercase() }
        val sentenceTombstoneMap = mergedTombstones.sentences.associateBy { it.id.lowercase() }
        val noteTombstoneMap = mergedTombstones.notes.associateBy { it.id.lowercase() }
        val wrongTombstoneSet = mergedTombstones.examWrong.map { it.id.lowercase() }.toSet()

        // 2. Merge saved vocabulary + SRS review records with tombstone & max-progress resolution
        val localVocabMap = linkedMapOf<String, SavedVocabItem>()
        val lemmaToKey = mutableMapOf<String, String>()
        var deletedVocabCount = 0
        for (item in currentPrefs.savedVocab) {
            val idKey = item.id.lowercase()
            val lemmaKey = item.lemma.lowercase()
            // If remote has a tombstone for this vocab item, respect deletion
            val remoteDel = remote.tombstones.vocab.find {
                it.id.equals(item.id, ignoreCase = true) || it.id.equals(item.lemma, ignoreCase = true)
            }
            if (remoteDel != null && remoteDel.deletedAtISO.isNotBlank()) {
                deletedVocabCount++
                continue
            }
            localVocabMap[idKey] = item
            lemmaToKey[lemmaKey] = idKey
        }

        var addedVocab = 0
        for (rem in remote.savedWords) {
            val idKey = rem.id.ifBlank { "v2_${rem.lemma.lowercase()}" }.lowercase()
            val lemmaKey = rem.lemma.trim().lowercase()
            if (lemmaKey.isEmpty()) continue
            val tomb = vocabTombstoneMap[idKey] ?: vocabTombstoneMap[lemmaKey]
            if (tomb != null && (rem.updatedAtISO.isBlank() || tomb.deletedAtISO >= rem.updatedAtISO)) {
                continue
            }
            val existingKey = when {
                idKey in localVocabMap -> idKey
                else -> lemmaToKey[lemmaKey]
            }
            val cur = existingKey?.let { localVocabMap[it] }
            if (cur == null || existingKey == null) {
                val created = SavedVocabItem(
                    id = rem.id.ifBlank { "v2_$lemmaKey" },
                    lemma = rem.lemma.trim(),
                    stress = rem.stress.ifBlank { rem.lemma.trim() },
                    gloss = rem.gloss.ifBlank { "俄语生词" },
                    stage = rem.stage.coerceIn(0, 7),
                    nextReviewEpochDay = if (rem.nextReviewEpochDay > 0L) rem.nextReviewEpochDay else todayEpochDay,
                    correctCount = rem.correctCount.coerceAtLeast(0),
                    wrongCount = rem.wrongCount.coerceAtLeast(0)
                )
                localVocabMap[created.id.lowercase()] = created
                lemmaToKey[lemmaKey] = created.id.lowercase()
                addedVocab++
            } else {
                // Conflict resolution: keep highest bounded SRS stage & cumulative review counters
                val mergedStage = max(cur.stage, rem.stage).coerceIn(0, 7)
                val mergedNextDay = max(cur.nextReviewEpochDay, rem.nextReviewEpochDay).coerceAtLeast(0L)
                localVocabMap[existingKey] = cur.copy(
                    stress = cur.stress.ifBlank { rem.stress },
                    gloss = cur.gloss.ifBlank { rem.gloss },
                    stage = mergedStage,
                    nextReviewEpochDay = mergedNextDay,
                    correctCount = max(cur.correctCount, rem.correctCount).coerceAtLeast(0),
                    wrongCount = max(cur.wrongCount, rem.wrongCount).coerceAtLeast(0)
                )
            }
        }

        // 3. Merge favorite sentences (LWW + tombstones)
        val sentenceMap = linkedMapOf<String, SyncSentenceEntryV2>()
        for (s in currentPrefs.favoriteSentences + remote.favoriteSentences) {
            val key = s.id.ifBlank { s.russianText.trim() }.lowercase()
            if (key.isEmpty()) continue
            val tomb = sentenceTombstoneMap[key]
            if (tomb != null && (s.updatedAtISO.isBlank() || tomb.deletedAtISO >= s.updatedAtISO)) continue
            val prev = sentenceMap[key]
            if (prev == null || s.updatedAtISO >= prev.updatedAtISO) {
                sentenceMap[key] = s
            }
        }

        // 4. Merge wordbook progress (union of learned/mastered IDs + max lastIndex)
        val wordbookMap = currentPrefs.wordbookProgress.toMutableMap()
        for ((bookId, remProg) in remote.wordbookProgress) {
            val cur = wordbookMap[bookId]
            wordbookMap[bookId] = if (cur == null) {
                remProg
            } else {
                SyncWordbookProgressV2(
                    bookId = bookId,
                    learnedIds = (cur.learnedIds + remProg.learnedIds).distinct(),
                    masteredIds = (cur.masteredIds + remProg.masteredIds).distinct(),
                    lastIndex = max(cur.lastIndex, remProg.lastIndex),
                    updatedAtISO = maxOf(cur.updatedAtISO, remProg.updatedAtISO)
                )
            }
        }

        // 5. Merge exam wrong IDs (tombstone-aware union) & exam scores (deduplicate by examId+completedAtISO)
        val mergedWrong = (currentPrefs.examWrongIds + remote.examWrongIds)
            .distinct()
            .filterNot { it.lowercase() in wrongTombstoneSet }
        val mergedExamScores = (currentPrefs.examScores + remote.examScores)
            .distinctBy { "${it.examId}|${it.completedAtISO}|${it.score}" }
            .sortedByDescending { it.completedAtISO }
            .take(100)

        // 6. Merge reading progress (max percent / OR completed) & reading notes (LWW + tombstones)
        val readingProgMap = currentPrefs.readingProgress.toMutableMap()
        for ((articleId, remProg) in remote.readingProgress) {
            val cur = readingProgMap[articleId]
            readingProgMap[articleId] = if (cur == null) {
                remProg
            } else {
                SyncReadingProgressV2(
                    articleId = articleId,
                    percent = max(cur.percent, remProg.percent).coerceIn(0, 100),
                    completed = cur.completed || remProg.completed,
                    updatedAtISO = maxOf(cur.updatedAtISO, remProg.updatedAtISO)
                )
            }
        }
        val notesMap = linkedMapOf<String, SyncReadingNoteV2>()
        for (n in currentPrefs.readingNotes + remote.readingNotes) {
            val key = n.id.lowercase()
            if (key.isEmpty()) continue
            val tomb = noteTombstoneMap[key]
            if (tomb != null && (n.updatedAtISO.isBlank() || tomb.deletedAtISO >= n.updatedAtISO)) continue
            val prev = notesMap[key]
            if (prev == null || n.updatedAtISO >= prev.updatedAtISO) {
                notesMap[key] = n
            }
        }

        // 7. Merge study heatmap + checkInDates + focusTotalSeconds + achievements
        val mergedHeatmap = currentPrefs.studyHeatmap.toMutableMap()
        var addedDays = 0
        for ((rawKey, count) in remote.studyHeatmap) {
            if (count <= 0) continue
            val cleanKey = rawKey.trim()
            val day = cleanKey.toLongOrNull()
                ?: runCatching { LocalDate.parse(cleanKey.take(10)).toEpochDay() }.getOrNull()
                ?: continue
            val prev = mergedHeatmap[day] ?: 0
            if (prev <= 0) addedDays++
            mergedHeatmap[day] = max(prev, count)
        }
        for (dateStr in remote.checkInDates) {
            val day = runCatching { LocalDate.parse(dateStr.trim().take(10)).toEpochDay() }.getOrNull() ?: continue
            val prev = mergedHeatmap[day] ?: 0
            if (prev <= 0) addedDays++
            mergedHeatmap[day] = max(prev, 1)
        }
        val mergedFocusTotal = max(currentPrefs.focusTotalSeconds, remote.focusTotalSeconds)
        val mergedAchievements = (currentPrefs.unlockedAchievements + remote.unlockedAchievements).distinct()

        // 8. Recent searches & goals
        val mergedSearches = (currentPrefs.recentSearches + remote.recentSearches)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
            .take(12)

        return CrossPlatformMergeOutcome(
            mergedVocab = localVocabMap.values.toList(),
            mergedHeatmap = mergedHeatmap,
            mergedRecentSearches = mergedSearches,
            mergedExamWrongIds = mergedWrong,
            addedVocabCount = addedVocab,
            addedCheckInDays = addedDays,
            detectedFormat = detectedFormatOverride ?: "unified-v2",
            mergedSentences = sentenceMap.values.toList(),
            mergedWordbookProgress = wordbookMap,
            mergedExamScores = mergedExamScores,
            mergedReadingProgress = readingProgMap,
            mergedReadingNotes = notesMap.values.toList(),
            mergedFocusTotalSeconds = mergedFocusTotal,
            mergedAchievements = mergedAchievements,
            mergedTombstones = mergedTombstones,
            mergedDailyReviewGoal = remote.goals.dailyReviewGoal.takeIf {
                it in 5..100 && remote.goals.updatedAtISO.isNotBlank()
            },
            mergedEbbinghausIntensity = if (remote.goals.updatedAtISO.isNotBlank()) {
                parseEbbinghausIntensity(remote.goals.ebbinghausIntensity)
            } else {
                null
            },
            mergedProfile = remote.profile.takeIf { it.displayName.isNotBlank() || it.avatarId.isNotBlank() },
            deletedVocabCount = deletedVocabCount
        )
    }
}
