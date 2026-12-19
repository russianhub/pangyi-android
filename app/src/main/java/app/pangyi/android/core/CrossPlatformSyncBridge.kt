package app.pangyi.android.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import kotlin.math.max

@Serializable
data class IosStudyItemBridge(
    val id: String = "",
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
    val detectedFormat: String // "ios" or "android"
)

object CrossPlatformSyncBridge {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Parses either an Android PangyiBackupPayload OR an iOS LocalBackupBundle JSON,
     * and performs a lossless incremental union merge with [currentPrefs].
     */
    fun parseAndMerge(
        rawJson: String,
        currentPrefs: AppPreferences,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Result<CrossPlatformMergeOutcome> = runCatching {
        val trimmed = rawJson.trim()
        val obj = json.parseToJsonElement(trimmed).jsonObject
        val looksLikeIos = ("items" in obj || "checkInDates" in obj) && "savedVocab" !in obj

        if (looksLikeIos) {
            val iosPayload = json.decodeFromString<IosBackupBridgePayload>(trimmed)
            val convertedVocab = iosPayload.items.mapNotNull { item ->
                val lemma = (item.lemma?.takeIf { it.isNotBlank() } ?: item.russianText).trim()
                if (lemma.isEmpty()) return@mapNotNull null
                val stress = (item.stressedText?.takeIf { it.isNotBlank() } ?: item.russianText).trim()
                SavedVocabItem(
                    id = item.id.ifBlank { "ios_${lemma.lowercase()}" },
                    lemma = lemma,
                    stress = stress.ifBlank { lemma },
                    gloss = item.chineseMeaning.ifBlank { "俄语生词" },
                    stage = 0,
                    nextReviewEpochDay = todayEpochDay
                )
            }
            val convertedHeatmap = buildMap<Long, Int> {
                iosPayload.checkInDates.forEach { dateStr ->
                    val day = runCatching { LocalDate.parse(dateStr.trim().take(10)).toEpochDay() }.getOrNull()
                    if (day != null) {
                        put(day, (get(day) ?: 0) + 1)
                    }
                }
            }
            val convertedSearches = iosPayload.lookupHistory.mapNotNull { it.query.trim().takeIf { q -> q.length >= 2 } }
            mergeSets(
                currentPrefs = currentPrefs,
                remoteVocab = convertedVocab,
                remoteHeatmap = convertedHeatmap,
                remoteSearches = convertedSearches,
                remoteWrongIds = emptyList(),
                detectedFormat = "ios"
            )
        } else {
            val androidPayload = PangyiBackupCodec.decode(trimmed).getOrThrow()
            mergeSets(
                currentPrefs = currentPrefs,
                remoteVocab = androidPayload.savedVocab,
                remoteHeatmap = androidPayload.studyHeatmap,
                remoteSearches = androidPayload.recentSearches,
                remoteWrongIds = androidPayload.examWrongIds,
                detectedFormat = "android"
            )
        }
    }

    private fun mergeSets(
        currentPrefs: AppPreferences,
        remoteVocab: List<SavedVocabItem>,
        remoteHeatmap: Map<Long, Int>,
        remoteSearches: List<String>,
        remoteWrongIds: List<String>,
        detectedFormat: String
    ): CrossPlatformMergeOutcome {
        val existingVocab = currentPrefs.savedVocab.toMutableList()
        val seenKeys = existingVocab.flatMap { listOf(it.id.lowercase(), it.lemma.lowercase()) }.toMutableSet()
        var addedVocab = 0
        for (item in remoteVocab) {
            val idKey = item.id.lowercase()
            val lemmaKey = item.lemma.lowercase()
            if (idKey !in seenKeys && lemmaKey !in seenKeys) {
                existingVocab.add(0, item)
                seenKeys.add(idKey)
                seenKeys.add(lemmaKey)
                addedVocab++
            }
        }

        val mergedHeatmap = currentPrefs.studyHeatmap.toMutableMap()
        var addedDays = 0
        for ((day, count) in remoteHeatmap) {
            if (count <= 0) continue
            val prev = mergedHeatmap[day] ?: 0
            if (prev <= 0) addedDays++
            mergedHeatmap[day] = max(prev, count)
        }

        val mergedSearches = (currentPrefs.recentSearches + remoteSearches)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
            .take(12)

        val mergedWrong = (currentPrefs.examWrongIds + remoteWrongIds).distinct()

        return CrossPlatformMergeOutcome(
            mergedVocab = existingVocab,
            mergedHeatmap = mergedHeatmap,
            mergedRecentSearches = mergedSearches,
            mergedExamWrongIds = mergedWrong,
            addedVocabCount = addedVocab,
            addedCheckInDays = addedDays,
            detectedFormat = detectedFormat
        )
    }
}
