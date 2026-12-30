package app.pangyi.android

import app.pangyi.android.core.MorphologyOptionShuffler
import app.pangyi.android.core.InMemoryMorphologyRoundPersistence
import app.pangyi.android.core.MorphologyQuestion
import app.pangyi.android.core.MorphologyQuizRoundStore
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

    @Test
    fun switchFromNormalToWrongOnlyPersistsBeforeFirstAnswerAndRestoresExactOrder() {
        val questions = makeCyclicQuestions().take(6)
        val persistence = InMemoryMorphologyRoundPersistence()
        var seedCounter = 1001L
        val store = MorphologyQuizRoundStore(
            allQuestions = questions,
            persistence = persistence,
            seedGenerator = { seedCounter++ }
        )

        // Answer question 0 wrong, advance, answer question 1 wrong
        val q0 = store.currentQuestion!!
        val wrongOpt0 = store.displayOptionsFor(q0).first { it.id != MorphologyOptionShuffler.correctOptionId(q0) }
        assertFalse(store.submitOption(wrongOpt0.id))
        store.advanceNext()

        val q1 = store.currentQuestion!!
        val wrongOpt1 = store.displayOptionsFor(q1).first { it.id != MorphologyOptionShuffler.correctOptionId(q1) }
        assertFalse(store.submitOption(wrongOpt1.id))

        // Switch from normal round to wrong-only round and IMMEDIATELY exit before answering
        val wrongRound = store.startWrongOnlyRound(customSeed = 888999L)
        assertTrue("startWrongOnlyRound must succeed when wrong items exist", wrongRound != null)
        assertTrue("isWrongOnly must be true", wrongRound!!.isWrongOnly)
        assertEquals(listOf(q0.id, q1.id), wrongRound.questionIds)
        val expectedOptionsQ0 = store.displayOptionsFor(q0)
        val expectedOptionsQ1 = store.displayOptionsFor(q1)

        // Re-enter by creating a fresh store backed by the same persistence (simulating immediate exit & reopen)
        val restored = MorphologyQuizRoundStore(
            allQuestions = questions,
            persistence = persistence,
            seedGenerator = { 777777L }
        )
        assertTrue("Restored round must keep isWrongOnly flag", restored.snapshot.isWrongOnly)
        assertEquals("Restored round must keep wrong-only questionIds", listOf(q0.id, q1.id), restored.snapshot.questionIds)
        assertEquals("Restored round must keep exact roundSeed", 888999L, restored.snapshot.roundSeed)
        assertEquals("Restored option order for q0 must match before exit", expectedOptionsQ0, restored.displayOptionsFor(q0))
        assertEquals("Restored option order for q1 must match before exit", expectedOptionsQ1, restored.displayOptionsFor(q1))
    }
}
