package app.pangyi.android

import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.MorphologyGroup
import app.pangyi.android.core.MorphologyParadigm
import app.pangyi.android.core.MorphologyRow
import app.pangyi.android.core.QuickLookupEngineStore
import app.pangyi.android.core.SavedVocabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun buildVocabCsv_neutralizesSpreadsheetFormulaInjection() {
        val items = listOf(
            SavedVocabItem("1", "=CMD|' /C calc'!A0", "+7 (495) 123-45-67", "@danger, \"quoted\""),
            SavedVocabItem("2", "-ий", "  =SUM(A1:A2)", "обычное слово")
        )
        val csv = ExportUtils.buildVocabCsv(items, isPro = true)
        val lines = csv.split("\r\n").filter { it.isNotEmpty() }
        assertEquals(3, lines.size)
        assertTrue(lines[1].startsWith("'=CMD|' /C calc'!A0,'+7 (495) 123-45-67,\"'@danger, \"\"quoted\"\"\""))
        assertTrue(lines[2].startsWith("'-ий,'  =SUM(A1:A2),обычное слово"))
    }

    @Test
    fun buildVocabMarkdown_fallsBackToLemmaAndEscapesPipesAndNewlines() {
        val items = listOf(
            SavedVocabItem("1", "дом", "", "家 | 房子\n第二行")
        )
        val md = ExportUtils.buildVocabMarkdown(items, isPro = true)
        assertTrue(md.contains("| дом | 家 / 房子 第二行 | Stage 0 |"))
    }

    @Test
    fun transliterateToRussian_convertsPinyinNames() {
        val ru = ExportUtils.transliterateToRussian("Zhang Wei")
        assertTrue(ru.startsWith("Чжан"))
    }

    @Test
    fun sanitizePdfFileName_blocksPathTraversalAndSpecialChars() {
        val safe = ExportUtils.sanitizePdfFileName("../../etc/passwd?x=1")
        assertTrue(!safe.contains(".."))
        assertTrue(!safe.contains("/"))
        assertEquals("Pangyi_Exam", ExportUtils.sanitizePdfFileName("..."))
        assertEquals("Pangyi_Exam_12345", ExportUtils.sanitizePdfFileName("Pangyi_Exam_12345"))
    }

    @Test
    fun sliceForTier_enforcesFreeExportCapAndUnlocksPro() {
        val many = (1..35).map { SavedVocabItem("$it", "word$it", "word$it", "释义$it") }
        assertEquals(ExportUtils.FREE_EXPORT_LIMIT, ExportUtils.sliceForTier(many, isPro = false).size)
        assertEquals(35, ExportUtils.sliceForTier(many, isPro = true).size)
    }

    @Test
    fun isSafeHttpsUrl_blocksNonHttpsAndMaliciousSchemes() {
        assertTrue(ExportUtils.isSafeHttpsUrl("https://russianhub.github.io/pangyi-ios/support.html"))
        assertTrue(ExportUtils.isSafeHttpsUrl("https://github.com/russianhub/pangyi-android/releases/latest"))
        assertFalse(ExportUtils.isSafeHttpsUrl("http://russianhub.github.io/pangyi-ios/"))
        assertFalse(ExportUtils.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(ExportUtils.isSafeHttpsUrl("file:///etc/passwd"))
        assertFalse(ExportUtils.isSafeHttpsUrl("intent://scan/#Intent;end"))
        assertFalse(ExportUtils.isSafeHttpsUrl("https://user:pass@evil.example.com/path"))
        assertFalse(ExportUtils.isSafeHttpsUrl("https://localhost/admin"))
        assertFalse(ExportUtils.isSafeHttpsUrl("https://example.com/has space"))
    }

    @Test
    fun makeCustomWebTool_rejectsDangerousTemplatesAtCreation() {
        val bad = QuickLookupEngineStore.makeCustomWebTool("Bad", "javascript:alert({word})")
        assertNull(bad.urlTemplate)
        assertNull(bad.reverseUrlTemplate)
        assertNull(bad.homeURL)
        assertFalse(bad.isEnabled)
        assertNull(QuickLookupEngineStore.resolveUrl(bad, "привет"))

        val good = QuickLookupEngineStore.makeCustomWebTool("Wiktionary", "ru.wiktionary.org/wiki/{word}")
        assertEquals("https://ru.wiktionary.org/wiki/{word}", good.urlTemplate)
        assertTrue(good.isEnabled)
    }
}
