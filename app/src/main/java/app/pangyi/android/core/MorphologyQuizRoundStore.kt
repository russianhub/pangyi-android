package app.pangyi.android.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MorphologyRoundSnapshot(
    val questionIds: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val roundSeed: Long = 1L,
    val isWrongOnly: Boolean = false,
    val wrongQuestionIds: List<String> = emptyList(),
    val answeredTotal: Int = 0,
    val correctTotal: Int = 0,
    val streak: Int = 0
)

interface MorphologyRoundPersistence {
    fun read(): String?
    fun write(raw: String)
}

class SharedPrefsMorphologyRoundPersistence(
    private val prefs: SharedPreferences,
    private val key: String = "morphology_active_round_v1"
) : MorphologyRoundPersistence {
    override fun read(): String? = prefs.getString(key, null)
    override fun write(raw: String) {
        prefs.edit().putString(key, raw).apply()
    }
}

class InMemoryMorphologyRoundPersistence(var backing: String? = null) : MorphologyRoundPersistence {
    override fun read(): String? = backing
    override fun write(raw: String) {
        backing = raw
    }
}

/**
 * Persistent morphology quiz round controller.
 * Persists immediately when starting a normal round or switching to a wrong-only round
 * (before the first answer is submitted) so immediate exit & restart preserves question list,
 * deterministic option order (via roundSeed), and isWrongOnly flag.
 */
class MorphologyQuizRoundStore(
    private val allQuestions: List<MorphologyQuestion>,
    private val persistence: MorphologyRoundPersistence = InMemoryMorphologyRoundPersistence(),
    private val seedGenerator: () -> Long = { System.currentTimeMillis() xor 0x517cc1b7L }
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val questionById: Map<String, MorphologyQuestion> = allQuestions.associateBy { it.id }

    var snapshot: MorphologyRoundSnapshot = loadOrInitSnapshot()
        private set

    private fun loadOrInitSnapshot(): MorphologyRoundSnapshot {
        val raw = persistence.read()
        if (raw != null) {
            val decoded = runCatching { json.decodeFromString<MorphologyRoundSnapshot>(raw) }.getOrNull()
            if (decoded != null) {
                val validIds = decoded.questionIds.filter { it in questionById }
                if (validIds.isNotEmpty()) {
                    return decoded.copy(
                        questionIds = validIds,
                        currentIndex = decoded.currentIndex.coerceIn(0, validIds.lastIndex),
                        wrongQuestionIds = decoded.wrongQuestionIds.filter { it in questionById }.distinct()
                    )
                }
            }
        }
        val initial = MorphologyRoundSnapshot(
            questionIds = allQuestions.map { it.id },
            currentIndex = 0,
            roundSeed = nonZeroSeed(),
            isWrongOnly = false
        )
        persistence.write(json.encodeToString(initial))
        return initial
    }

    private fun nonZeroSeed(): Long {
        val s = seedGenerator()
        return if (s == 0L) 1L else s
    }

    val activeQuestions: List<MorphologyQuestion>
        get() = snapshot.questionIds.mapNotNull { questionById[it] }

    val currentQuestion: MorphologyQuestion?
        get() {
            val list = activeQuestions
            if (list.isEmpty()) return null
            return list[snapshot.currentIndex.coerceIn(0, list.lastIndex)]
        }

    fun displayOptionsFor(question: MorphologyQuestion): List<ShuffledMorphologyOption> =
        MorphologyOptionShuffler.shuffleOptions(question, snapshot.roundSeed)

    fun submitOption(optionId: String): Boolean {
        val q = currentQuestion ?: return false
        val isCorrect = MorphologyOptionShuffler.isCorrectSelection(q, optionId)
        val nextWrong = snapshot.wrongQuestionIds.toMutableList()
        if (!isCorrect && q.id !in nextWrong) {
            nextWrong.add(q.id)
        } else if (isCorrect && snapshot.isWrongOnly) {
            nextWrong.remove(q.id)
        }
        snapshot = snapshot.copy(
            wrongQuestionIds = nextWrong,
            answeredTotal = snapshot.answeredTotal + 1,
            correctTotal = if (isCorrect) snapshot.correctTotal + 1 else snapshot.correctTotal,
            streak = if (isCorrect) snapshot.streak + 1 else 0
        )
        persist()
        return isCorrect
    }

    fun advanceNext(): MorphologyRoundSnapshot {
        val count = activeQuestions.size
        if (count == 0) return snapshot
        snapshot = snapshot.copy(currentIndex = (snapshot.currentIndex + 1) % count)
        persist()
        return snapshot
    }

    fun startNormalRound(customSeed: Long? = null): MorphologyRoundSnapshot {
        val nextSeed = customSeed ?: nextDistinctSeed(snapshot.roundSeed)
        snapshot = snapshot.copy(
            questionIds = allQuestions.map { it.id },
            currentIndex = 0,
            roundSeed = nextSeed,
            isWrongOnly = false
        )
        persist()
        return snapshot
    }

    /**
     * Switches to wrong-only practice round and persists immediately BEFORE any answer is submitted.
     */
    fun startWrongOnlyRound(customSeed: Long? = null): MorphologyRoundSnapshot? {
        val wrongIds = snapshot.wrongQuestionIds.filter { it in questionById }
        if (wrongIds.isEmpty()) return null
        val nextSeed = customSeed ?: nextDistinctSeed(snapshot.roundSeed)
        snapshot = snapshot.copy(
            questionIds = wrongIds,
            currentIndex = 0,
            roundSeed = nextSeed,
            isWrongOnly = true
        )
        persist()
        return snapshot
    }

    private fun nextDistinctSeed(previous: Long): Long {
        var candidate = nonZeroSeed()
        if (candidate == previous) {
            candidate = (previous * 6364136223846793005L + 1442695040888963407L) xor 0x9e3779b97f4a7c15uL.toLong()
            if (candidate == 0L || candidate == previous) candidate = previous + 1L
        }
        return candidate
    }

    private fun persist() {
        persistence.write(json.encodeToString(snapshot))
    }

    companion object {
        fun fromContext(context: Context, questions: List<MorphologyQuestion>): MorphologyQuizRoundStore {
            val prefs = context.getSharedPreferences("pangyi_morphology_round", Context.MODE_PRIVATE)
            return MorphologyQuizRoundStore(questions, SharedPrefsMorphologyRoundPersistence(prefs))
        }
    }
}
