package app.pangyi.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline full-text Russian stress annotator backed by the 210K SQLite lexicon
 * + 4,500 core lexicon + wordbooks, preserving capitalization and punctuation.
 */
class RussianStressAnnotator(
    private val lexiconStore: SQLiteLexiconStore,
    private val offlineRepo: OfflineDataRepository
) {
    private val wordRegex = Regex("[А-Яа-яЁё]+")

    private val localStressMap: Map<String, String> by lazy {
        val map = HashMap<String, String>(5000)
        offlineRepo.coreLexicon.entries.forEach { e ->
            if (e.stress.contains(RussianTextProcessor.COMBINING_ACUTE)) {
                map.putIfAbsent(RussianTextProcessor.normalizedSearchKey(e.lemma), e.stress)
            }
        }
        offlineRepo.wordBooks.books.forEach { b ->
            b.words.forEach { w ->
                if (w.stressed.contains(RussianTextProcessor.COMBINING_ACUTE)) {
                    map.putIfAbsent(RussianTextProcessor.normalizedSearchKey(w.lemma), w.stressed)
                }
            }
        }
        map
    }

    suspend fun annotateParagraph(raw: String): Pair<String, Int> = withContext(Dispatchers.IO) {
        if (raw.isBlank()) return@withContext ("" to 0)
        val clean = RussianTextProcessor.stripStress(raw)
        var annotatedCount = 0

        val result = wordRegex.replace(clean) { match ->
            val token = match.value
            val key = RussianTextProcessor.normalizedSearchKey(token)
            val fromLocal = localStressMap[key]
            val candidate = fromLocal ?: run {
                val hits = lexiconStore.search(token, maxResults = 1)
                hits.firstOrNull {
                    RussianTextProcessor.normalizedSearchKey(it.lemma) == key &&
                        it.stress.contains(RussianTextProcessor.COMBINING_ACUTE)
                }?.stress
            }

            if (candidate != null) {
                annotatedCount++
                applyCaseTemplate(token, candidate)
            } else {
                token
            }
        }
        result to annotatedCount
    }

    private fun applyCaseTemplate(original: String, stressedLower: String): String {
        if (original.isEmpty()) return stressedLower
        return when {
            original.all { it.isUpperCase() } -> stressedLower.uppercase()
            original.first().isUpperCase() -> stressedLower.replaceFirstChar { it.uppercase() }
            else -> stressedLower
        }
    }
}
