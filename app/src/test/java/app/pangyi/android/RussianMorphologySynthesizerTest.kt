package app.pangyi.android

import app.pangyi.android.core.InferredRussianPOS
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianMorphologySynthesizer
import app.pangyi.android.core.WordForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RussianMorphologySynthesizerTest {
    @Test
    fun synthesizesFeminineNounDeclensionAndSevenLetterRule() {
        val entry = Lexeme(id = "n1", lemma = "книга", stress = "кни́га", gloss = "名词 书")
        val guide = RussianMorphologySynthesizer.synthesize(entry)
        assertNotNull(guide)
        val cases = guide!!.grammar!!.nounCases
        assertEquals(6, cases.size)
        assertEquals("книги", cases[1].singular) // 7-letter rule: г + и
        assertEquals("книгу", cases[3].singular)
    }

    @Test
    fun synthesizesAdjectiveWithSevenLetterRule() {
        val entry = Lexeme(id = "a1", lemma = "политический", stress = "полити́ческий", gloss = "形容词 政治的")
        val guide = RussianMorphologySynthesizer.synthesize(entry)
        assertNotNull(guide)
        assertEquals("形容词 · 混合变化", guide!!.grammar!!.summaryTag)
        assertEquals(6, guide.grammar!!.nounCases.size)
        assertTrue(guide.grammar!!.nounCases[0].plural == "политические")
    }

    @Test
    fun synthesizesVerbConjugation() {
        val entry = Lexeme(id = "v1", lemma = "читать", stress = "чита́ть", gloss = "动词 阅读")
        val guide = RussianMorphologySynthesizer.synthesize(entry)
        assertNotNull(guide)
        assertEquals(6, guide!!.grammar!!.verbConjugation.size)
        assertEquals("читаю", guide.grammar!!.verbConjugation[0].surface)
        assertEquals("читают", guide.grammar!!.verbConjugation[5].surface)
    }

    @Test
    fun prefersRealUniMorphSQLiteFormsWhenHydrated() {
        val forms = listOf(
            WordForm("дом", "N;MASC;INAN;SG;NOM"),
            WordForm("дома", "N;MASC;INAN;SG;GEN"),
            WordForm("дому", "N;MASC;INAN;SG;DAT"),
            WordForm("дома́", "N;MASC;INAN;PL;NOM"),
            WordForm("домо́в", "N;MASC;INAN;PL;GEN")
        )
        val entry = Lexeme(id = "n2", lemma = "дом", stress = "дом", gloss = "名词 房子", forms = forms)
        val guide = RussianMorphologySynthesizer.synthesize(entry)
        assertNotNull(guide)
        assertTrue(guide!!.grammar!!.summaryTag.contains("词库实测六格"))
        assertEquals("дома́", guide.grammar!!.nounCases[0].plural)
    }

    @Test
    fun detectsFeminineAdjectiveBaseLemma() {
        val base = RussianMorphologySynthesizer.detectSuggestedBaseLemma("политическая", "俄解：...", InferredRussianPOS.NOUN)
        assertEquals("политический", base)
    }
}
