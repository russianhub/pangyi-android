package app.pangyi.android.core

import android.content.Context
import kotlinx.serialization.json.Json
import kotlin.random.Random

class OfflineDataRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    val alphabet: AlphabetDataset by lazy {
        loadAsset("offline_data/alphabet.json", AlphabetDataset())
    }

    val wordBooks: WordBooksDataset by lazy {
        loadAsset("offline_data/wordbooks.json", WordBooksDataset())
    }

    val coreLexicon: CoreLexiconDataset by lazy {
        loadAsset("offline_data/core-lexicon.json", CoreLexiconDataset())
    }

    val grammar: GrammarDataset by lazy {
        loadAsset("offline_data/grammar.json", GrammarDataset())
    }

    val morphology: MorphologyDataset by lazy {
        loadAsset("offline_data/morphology.json", MorphologyDataset())
    }

    val reading: ReadingDataset by lazy {
        loadAsset("offline_data/reading-articles.json", ReadingDataset())
    }

    val listening: ListeningDataset by lazy {
        loadAsset("offline_data/listening.json", ListeningDataset())
    }

    val speaking: SpeakingDataset by lazy {
        loadAsset("offline_data/speaking.json", SpeakingDataset())
    }

    val exams: ExamsDataset by lazy {
        loadAsset("offline_data/exams.json", ExamsDataset())
    }

    val lexiconExtensions: LexiconExtensionsDataset by lazy {
        loadAsset("offline_data/lexicon.json", LexiconExtensionsDataset())
    }

    val assist: AssistDataset by lazy {
        loadAsset("offline_data/assist.json", AssistDataset())
    }

    val resources: ResourcesDataset by lazy {
        loadAsset("offline_data/resources.json", ResourcesDataset())
    }

    private inline fun <reified T> loadAsset(path: String, fallback: T): T {
        return runCatching {
            val raw = context.assets.open(path).bufferedReader().use { it.readText() }
            json.decodeFromString<T>(raw)
        }.getOrDefault(fallback)
    }
}

object AlphabetQuizEngine {
    fun generateQuiz(
        letters: List<RussianLetter>,
        count: Int = 10,
        random: Random = Random.Default
    ): List<AlphabetQuizQuestion> {
        if (letters.size < 4) return emptyList()
        val picked = letters.shuffled(random).take(count.coerceAtMost(letters.size))
        return picked.mapIndexed { idx, target ->
            val distractors = letters.filter { it.id != target.id }.shuffled(random).take(3)
            val mode = AlphabetQuizMode.entries[idx % AlphabetQuizMode.entries.size]

            when (mode) {
                AlphabetQuizMode.SOUND_TO_LETTER -> {
                    val pool = (listOf(target) + distractors).shuffled(random)
                    val options = pool.map { "${it.uppercase} ${it.lowercase}" }
                    val correctIdx = pool.indexOfFirst { it.id == target.id }
                    AlphabetQuizQuestion(
                        id = "q_${idx}_${target.id}",
                        targetLetter = target,
                        mode = mode,
                        promptZh = "听发音，选出对应的俄语字母（国际音标 ${target.ipa}）",
                        promptAudioText = target.audioText,
                        options = options,
                        correctIndex = correctIdx,
                        explanationZh = "${target.uppercase}${target.lowercase}（${target.nameZh}）读作 ${target.ipa}：${target.pronunciationZh}"
                    )
                }

                AlphabetQuizMode.LETTER_TO_IPA -> {
                    val pool = (listOf(target) + distractors).shuffled(random)
                    val options = pool.map { "${it.ipa} · ${it.nameZh}" }
                    val correctIdx = pool.indexOfFirst { it.id == target.id }
                    AlphabetQuizQuestion(
                        id = "q_${idx}_${target.id}",
                        targetLetter = target,
                        mode = mode,
                        promptZh = "字母「${target.uppercase} ${target.lowercase}」对应的读音与名称是？",
                        promptAudioText = target.audioText,
                        options = options,
                        correctIndex = correctIdx,
                        explanationZh = "发音口型：${target.mouthTipZh}"
                    )
                }

                AlphabetQuizMode.EXAMPLE_MEANING -> {
                    val ex = target.examples.firstOrNull()
                    val pool = (listOf(target) + distractors).shuffled(random)
                    if (ex != null && distractors.all { it.examples.isNotEmpty() }) {
                        val options = pool.map { it.examples.first().meaningZh }
                        val correctIdx = pool.indexOfFirst { it.id == target.id }
                        AlphabetQuizQuestion(
                            id = "q_${idx}_${target.id}",
                            targetLetter = target,
                            mode = mode,
                            promptZh = "例词「${ex.stressedWord}」的中文释义是？",
                            promptAudioText = ex.word,
                            options = options,
                            correctIndex = correctIdx,
                            explanationZh = "${ex.stressedWord} ${ex.transcription} = ${ex.meaningZh}"
                        )
                    } else {
                        val options = pool.map { "${it.uppercase} ${it.lowercase}" }
                        val correctIdx = pool.indexOfFirst { it.id == target.id }
                        AlphabetQuizQuestion(
                            id = "q_${idx}_${target.id}",
                            targetLetter = target,
                            mode = AlphabetQuizMode.SOUND_TO_LETTER,
                            promptZh = "选出「${target.nameZh}」对应的俄语字母",
                            promptAudioText = target.audioText,
                            options = options,
                            correctIndex = correctIdx,
                            explanationZh = "${target.uppercase}${target.lowercase}：${target.pronunciationZh}"
                        )
                    }
                }
            }
        }
    }
}
