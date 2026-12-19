package app.pangyi.android

import app.pangyi.android.core.AlphabetQuizEngine
import app.pangyi.android.core.LetterExample
import app.pangyi.android.core.RussianLetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AlphabetQuizEngineTest {

    private fun sampleLetters(count: Int): List<RussianLetter> =
        (1..count).map { i ->
            RussianLetter(
                id = "ru-$i",
                order = i,
                uppercase = "А$i",
                lowercase = "а$i",
                category = if (i <= 5) "vowel" else "consonant",
                nameRu = "а$i",
                nameZh = "字母 $i",
                ipa = "[a$i]",
                pronunciationZh = "发音说明 $i",
                pronunciationRu = "desc $i",
                mouthTipZh = "口型 $i",
                mouthTipRu = "tip $i",
                audioText = "а",
                examples = listOf(
                    LetterExample(
                        id = "ex-$i",
                        word = "слово$i",
                        stressedWord = "сло́во$i",
                        transcription = "[s]",
                        meaningZh = "词义$i"
                    )
                )
            )
        }

    @Test
    fun generateQuiz_produces10ValidQuestionsWith4OptionsEach() {
        val quiz = AlphabetQuizEngine.generateQuiz(sampleLetters(12), count = 10, random = Random(42))
        assertEquals(10, quiz.size)
        quiz.forEach { q ->
            assertEquals(4, q.options.size)
            assertTrue(q.correctIndex in 0..3)
        }
    }
}
