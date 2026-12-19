package app.pangyi.android

import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.MorphologyGroup
import app.pangyi.android.core.MorphologyParadigm
import app.pangyi.android.core.MorphologyRow
import app.pangyi.android.core.SavedVocabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportAndToolsTest {

    @Test
    fun buildAnkiTsv_formatsTabSeparatedLines() {
        val items = listOf(
            SavedVocabItem("1", "утро", "у́тро", "早晨"),
            SavedVocabItem("2", "книга", "кни́га", "书")
        )
        val tsv = ExportUtils.buildAnkiTsv(items)
        assertEquals("у́тро\t早晨\nкни́га\t书", tsv)
    }

    @Test
    fun buildParadigmMarkdown_containsHeadersAndForms() {
        val p = MorphologyParadigm(
            id = "kniga",
            lemma = "книга",
            stressedLemma = "кни́га",
            meaningZh = "书",
            groups = listOf(
                MorphologyGroup(
                    id = "g1",
                    titleZh = "六格变格",
                    rows = listOf(MorphologyRow("r1", "第一格", primaryForm = "кни́га", secondaryForm = "кни́ги"))
                )
            )
        )
        val md = ExportUtils.buildParadigmMarkdown(p)
        assertTrue(md.contains("кни́га"))
        assertTrue(md.contains("кни́ги"))
    }

    @Test
    fun transliterateToRussian_convertsPinyinNames() {
        val ru = ExportUtils.transliterateToRussian("Zhang Wei")
        assertTrue(ru.startsWith("Чжан"))
    }
}
