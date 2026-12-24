package app.pangyi.android.core

import kotlinx.serialization.Serializable

@Serializable
data class AlphabetDataset(
    val version: Int = 1,
    val language: String = "ru",
    val letters: List<RussianLetter> = emptyList()
)

@Serializable
data class RussianLetter(
    val id: String,
    val order: Int,
    val uppercase: String,
    val lowercase: String,
    val category: String, // "vowel" | "consonant" | "sign"
    val nameRu: String,
    val nameZh: String,
    val ipa: String,
    val pronunciationZh: String,
    val pronunciationRu: String,
    val mouthTipZh: String,
    val mouthTipRu: String,
    val specialNoteZh: String = "",
    val specialNoteRu: String = "",
    val audioText: String,
    val canStartNativeWord: Boolean = true,
    val examples: List<LetterExample> = emptyList()
)

@Serializable
data class LetterExample(
    val id: String,
    val word: String,
    val stressedWord: String,
    val transcription: String = "",
    val meaningZh: String,
    val meaningRu: String = ""
)

@Serializable
data class WordBooksDataset(
    val version: Int = 1,
    val language: String = "ru",
    val books: List<WordBook> = emptyList()
)

@Serializable
data class WordBook(
    val id: String,
    val titleZh: String,
    val titleRu: String,
    val level: String,
    val words: List<WordBookItem> = emptyList()
)

@Serializable
data class WordBookItem(
    val id: String,
    val lemma: String,
    val stressed: String,
    val posZh: String = "",
    val posRu: String = "",
    val meaningZh: String,
    val exampleRu: String = "",
    val exampleZh: String = ""
)

@Serializable
data class CoreLexiconDataset(
    val schemaVersion: Int = 1,
    val packId: String = "ru-core-bundled",
    val version: Int = 1,
    val license: String = "",
    val attribution: String = "",
    val entryCount: Int = 0,
    val entries: List<CoreLexiconEntry> = emptyList()
)

@Serializable
data class CoreLexiconEntry(
    val id: String,
    val lemma: String,
    val stress: String = "",
    val pos: String = "",
    val gloss: String = ""
)

@Serializable
data class LexemeExample(
    val ru: String = "",
    val zh: String = ""
)

@Serializable
data class WordForm(
    val surface: String,
    val label: String
)

data class Lexeme(
    val id: String,
    val lemma: String,
    val stress: String,
    val gloss: String,
    val examples: List<LexemeExample> = emptyList(),
    val source: String = "SQLite 210K",
    val forms: List<WordForm> = emptyList()
)

data class LexiconStatus(
    val ruZhReady: Boolean,
    val zhRuReady: Boolean,
    val ruZhEntryCount: Int,
    val zhRuEntryCount: Int,
    val coreFallbackCount: Int
) {
    val totalOfflineEntries: Int
        get() = if (ruZhReady || zhRuReady) ruZhEntryCount + zhRuEntryCount else coreFallbackCount
}

@Serializable
data class SavedVocabItem(
    val id: String,
    val lemma: String,
    val stress: String,
    val gloss: String,
    val stage: Int = 0,          // Ebbinghaus stage 0..7
    val nextReviewEpochDay: Long = 0L,
    val correctCount: Int = 0,
    val wrongCount: Int = 0
)

enum class AlphabetQuizMode {
    SOUND_TO_LETTER,
    LETTER_TO_IPA,
    EXAMPLE_MEANING
}

data class AlphabetQuizQuestion(
    val id: String,
    val targetLetter: RussianLetter,
    val mode: AlphabetQuizMode,
    val promptZh: String,
    val promptAudioText: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationZh: String
)
