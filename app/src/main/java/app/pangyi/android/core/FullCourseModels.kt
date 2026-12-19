package app.pangyi.android.core

import kotlinx.serialization.Serializable

// --- Grammar ---
@Serializable
data class GrammarDataset(
    val version: Int = 1,
    val language: String = "ru",
    val lessons: List<GrammarLesson> = emptyList()
)

@Serializable
data class GrammarLesson(
    val id: String,
    val titleZh: String,
    val titleRu: String = "",
    val ruleZh: String = "",
    val ruleRu: String = "",
    val examples: List<GrammarExample> = emptyList(),
    val questions: List<GrammarQuestion> = emptyList()
)

@Serializable
data class GrammarExample(
    val ru: String = "",
    val zh: String = ""
)

@Serializable
data class GrammarQuestion(
    val id: String,
    val promptZh: String,
    val promptRu: String = "",
    val options: List<String> = emptyList(),
    val answerIndex: Int = 0,
    val whyZh: String = "",
    val whyRu: String = ""
)

// --- Morphology ---
@Serializable
data class MorphologyDataset(
    val version: Int = 1,
    val language: String = "ru",
    val paradigms: List<MorphologyParadigm> = emptyList(),
    val questions: List<MorphologyQuestion> = emptyList()
)

@Serializable
data class MorphologyParadigm(
    val id: String,
    val lemma: String,
    val stressedLemma: String = "",
    val meaningZh: String = "",
    val meaningRu: String = "",
    val kind: String = "",
    val animacyZh: String? = null,
    val aspectZh: String? = null,
    val stressPatternZh: String? = null,
    val usageNoteZh: String? = null,
    val groups: List<MorphologyGroup> = emptyList()
)

@Serializable
data class MorphologyGroup(
    val id: String,
    val titleZh: String,
    val titleRu: String = "",
    val rows: List<MorphologyRow> = emptyList()
)

@Serializable
data class MorphologyRow(
    val id: String,
    val labelZh: String,
    val labelRu: String = "",
    val primaryForm: String = "",
    val secondaryForm: String? = null,
    val stressShifted: Boolean = false
)

@Serializable
data class MorphologyQuestion(
    val id: String,
    val kind: String = "",
    val context: String = "",
    val promptZh: String,
    val options: List<String> = emptyList(),
    val answerIndex: Int = 0,
    val whyZh: String = ""
)

// --- Reading & News ---
@Serializable
data class ReadingDataset(
    val version: Int = 1,
    val language: String = "ru",
    val articles: List<ReadingArticle> = emptyList(),
    val newsItems: List<NewsArticle> = emptyList()
)

@Serializable
data class ReadingArticle(
    val id: String,
    val level: String = "A1",
    val topicZh: String = "",
    val titleRu: String = "",
    val titleZh: String = "",
    val summaryZh: String = "",
    val estimatedMinutes: Int = 2,
    val paragraphs: List<ReadingParagraph> = emptyList(),
    val questions: List<ReadingQuestion> = emptyList()
)

@Serializable
data class ReadingParagraph(
    val index: Int = 0,
    val sentences: List<ReadingSentence> = emptyList()
)

@Serializable
data class ReadingSentence(
    val id: String,
    val ruText: String = "",
    val stressedRu: String = "",
    val zhText: String = ""
)

@Serializable
data class ReadingQuestion(
    val id: String,
    val promptZh: String,
    val optionsZh: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanationZh: String = ""
)

@Serializable
data class NewsArticle(
    val id: String,
    val publishedDate: String = "",
    val topicZh: String = "",
    val titleRu: String = "",
    val titleZh: String = "",
    val summaryZh: String = "",
    val sourceNameZh: String = "",
    val sentences: List<ReadingSentence> = emptyList()
)

// --- Listening ---
@Serializable
data class ListeningDataset(
    val version: Int = 1,
    val language: String = "ru",
    val dialogues: List<ListeningDialogue> = emptyList()
)

@Serializable
data class ListeningDialogue(
    val id: String,
    val titleZh: String,
    val titleRu: String = "",
    val level: String = "A1",
    val topicZh: String = "",
    val lines: List<ListeningLine> = emptyList()
)

@Serializable
data class ListeningLine(
    val id: String,
    val speakerZh: String = "",
    val speakerRu: String = "",
    val ruText: String = "",
    val stressedRu: String = "",
    val zhText: String = "",
    val keyWords: List<String> = emptyList()
)

// --- Speaking ---
@Serializable
data class SpeakingDataset(
    val version: Int = 1,
    val language: String = "ru",
    val scenarios: List<SpeakingScenario> = emptyList()
)

@Serializable
data class SpeakingScenario(
    val id: String,
    val category: String = "",
    val level: String = "A1",
    val titleZh: String,
    val titleRu: String = "",
    val summaryZh: String = "",
    val turns: List<SpeakingTurn> = emptyList()
)

@Serializable
data class SpeakingTurn(
    val id: String,
    val partnerRoleZh: String = "",
    val partnerRu: String = "",
    val partnerStressedRu: String = "",
    val partnerZh: String = "",
    val options: List<SpeakingOption> = emptyList()
)

@Serializable
data class SpeakingOption(
    val id: String,
    val ruText: String = "",
    val stressedRu: String = "",
    val zhText: String = "",
    val isCorrect: Boolean = false,
    val explanationZh: String = ""
)

// --- Exams (Gaokao & TEM-4) ---
@Serializable
data class ExamsDataset(
    val version: Int = 1,
    val language: String = "ru",
    val noticeZh: String = "",
    val questions: List<ExamQuestion> = emptyList()
)

@Serializable
data class ExamQuestion(
    val id: String,
    val examType: String = "",
    val paperLabelZh: String = "",
    val year: Int = 2026,
    val topicZh: String = "",
    val promptRu: String = "",
    val promptZh: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanationZh: String = ""
)

// --- Lexicon Extensions (Roots & Homographs) ---
@Serializable
data class LexiconExtensionsDataset(
    val version: Int = 1,
    val rootFamilies: List<RootFamily> = emptyList(),
    val homographs: List<HomographGroup> = emptyList()
)

@Serializable
data class RootFamily(
    val id: String,
    val root: String,
    val meaningZh: String,
    val members: List<RootMember> = emptyList()
)

@Serializable
data class RootMember(
    val id: String,
    val word: String,
    val stressed: String = "",
    val pos: String = "",
    val zh: String = ""
)

@Serializable
data class HomographGroup(
    val id: String,
    val baseWord: String,
    val senses: List<HomographSense> = emptyList()
)

@Serializable
data class HomographSense(
    val id: String,
    val stressed: String,
    val meaningZh: String,
    val exampleRu: String = "",
    val exampleZh: String = ""
)

// --- Assist (Slavic Compare, Tutor QA, Dialogue Prompts) ---
@Serializable
data class AssistDataset(
    val version: Int = 1,
    val slavicPhrases: List<SlavicPhrase> = emptyList(),
    val tutorQA: List<TutorQAItem> = emptyList(),
    val dialoguePrompts: List<DialoguePromptItem> = emptyList()
)

@Serializable
data class SlavicPhrase(
    val id: String,
    val category: String = "",
    val zh: String = "",
    val ru: String = "",
    val pl: String = "",
    val cs: String = "",
    val sr: String = "",
    val bg: String = "",
    val noteZh: String = ""
)

@Serializable
data class TutorQAItem(
    val id: String,
    val keywords: List<String> = emptyList(),
    val questionZh: String,
    val answerZh: String,
    val exampleRu: String = "",
    val exampleZh: String = ""
)

@Serializable
data class DialoguePromptItem(
    val id: String,
    val topicZh: String,
    val partnerRu: String,
    val partnerZh: String,
    val hintZh: String = "",
    val sampleReplyRu: String = "",
    val sampleReplyZh: String = "",
    val followUpRu: String = "",
    val followUpZh: String = ""
)

// --- Resources (Library Texts & Film Words) ---
@Serializable
data class ResourcesDataset(
    val version: Int = 1,
    val libraryTexts: List<LibraryText> = emptyList(),
    val filmWords: List<FilmWord> = emptyList()
)

@Serializable
data class LibraryText(
    val id: String,
    val titleZh: String,
    val titleRu: String = "",
    val level: String = "A1",
    val paragraphs: List<LibraryParagraph> = emptyList()
)

@Serializable
data class LibraryParagraph(
    val id: String,
    val ru: String,
    val zh: String
)

@Serializable
data class FilmWord(
    val id: String,
    val wordRu: String,
    val meaningZh: String,
    val sampleLineRu: String = "",
    val sampleLineZh: String = "",
    val tagZh: String = ""
)
