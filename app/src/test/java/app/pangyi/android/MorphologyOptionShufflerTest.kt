package app.pangyi.android

import app.pangyi.android.core.MorphologyOptionShuffler
import app.pangyi.android.core.MorphologyQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphologyOptionShufflerTest {

    private fun makeCyclicQuestions(): List<MorphologyQuestion> =
        (31..315).map { n ->
            val answerIdx = (n - 30) % 3
            MorphologyQuestion(
                id = "mq-${n.toString().padStart(3, '0')}",
                kind = "formOrGrammar",
                context = "Контекст $n",
                promptZh = "请选择第 $n 题正确答案",
                options = listOf("选项A-$n", "选项B-$n", "选项C-$n"),
                answerIndex = answerIdx,
                whyZh = "解析 $n"
            )
        }

    @Test
    fun seededShufflingBreaksCyclicAnswerIndexAndVariesAcrossRounds() {
        val questions = makeCyclicQuestions()
        val seedA = 20260401L
        val seedB = 99887766L

        val displayPosA = questions.map { q ->
            MorphologyOptionShuffler.shuffleOptions(q, seedA)
                .indexOfFirst { it.id == MorphologyOptionShuffler.correctOptionId(q) }
        }
        val displayPosB = questions.map { q ->
            MorphologyOptionShuffler.shuffleOptions(q, seedB)
                .indexOfFirst { it.id == MorphologyOptionShuffler.correctOptionId(q) }
        }

        assertEquals(questions.size, displayPosA.size)
        assertNotEquals("Different round seeds must yield independent option orders", displayPosA, displayPosB)
        val diffs = questions.zip(displayPosA).count { (q, pos) -> q.answerIndex != pos }
        assertTrue("Expected shuffled positions to break raw cyclic answerIndex, diffs=$diffs", diffs > 100)
    }

    @Test
    fun sameRoundSeedStaysStableAcrossRedrawRotationAndResume() {
        val questions = makeCyclicQuestions().take(25)
        val seed = 424242L
        for (q in questions) {
            val firstPass = MorphologyOptionShuffler.shuffleOptions(q, seed)
            val secondPass = MorphologyOptionShuffler.shuffleOptions(q, seed)
            assertEquals("Option order must remain identical for same roundSeed", firstPass, secondPass)
            assertEquals(3, firstPass.map { it.id }.toSet().size)
        }
    }

    @Test
    fun gradesStrictlyByStableOptionIdRegardlessOfShuffledPosition() {
        val q = MorphologyQuestion(
            id = "mq-055",
            kind = "stress",
            context = "На горе стоит древний замок.",
            promptZh = "选择正确重音",
            options = listOf("за́мок", "замо́к", "замко́м"),
            answerIndex = 0,
            whyZh = "城堡读作 за́мок"
        )
        val shuffled = MorphologyOptionShuffler.shuffleOptions(q, 777123L)
        val correctOpt = shuffled.first { it.canonicalIndex == 0 }
        val wrongOpt = shuffled.first { it.canonicalIndex != 0 }

        assertTrue(MorphologyOptionShuffler.isCorrectSelection(q, correctOpt.id))
        assertFalse(MorphologyOptionShuffler.isCorrectSelection(q, wrongOpt.id))
        assertEquals("за́мок", MorphologyOptionShuffler.correctOptionText(q))
    }
}
