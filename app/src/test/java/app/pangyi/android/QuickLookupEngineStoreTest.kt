package app.pangyi.android

import app.pangyi.android.core.MorphemeKind
import app.pangyi.android.core.QuickLookupEngineStore
import app.pangyi.android.core.QuickLookupToolKind
import app.pangyi.android.core.RussianMnemonicEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickLookupEngineStoreTest {
    @Test
    fun dockAlwaysReturnsSixTilesWithSettingsPinnedLast() {
        val dock = QuickLookupEngineStore.dockTools(QuickLookupEngineStore.defaultTools)
        assertEquals(6, dock.size)
        assertEquals(QuickLookupToolKind.MNEMONIC, dock[0].kind)
        assertEquals(QuickLookupToolKind.MORPHOLOGY, dock[1].kind)
        assertEquals(QuickLookupToolKind.SETTINGS, dock.last().kind)
    }

    @Test
    fun resolvesBilingualDirectionUrlsAndStripsStressMarks() {
        val deepl = QuickLookupEngineStore.defaultTools.first { it.id == "builtin.deepl" }
        val ruUrl = QuickLookupEngineStore.resolveUrl(deepl, "приве́т")
        assertNotNull(ruUrl)
        assertTrue(ruUrl!!.contains("#ru/zh-hans/"))
        assertTrue(!ruUrl.contains("%CC%81"))

        val zhUrl = QuickLookupEngineStore.resolveUrl(deepl, "你好")
        assertNotNull(zhUrl)
        assertTrue(zhUrl!!.contains("#zh/ru/"))
    }

    @Test
    fun encodeDecodeRoundTripAndCustomWebTool() {
        val custom = QuickLookupEngineStore.makeCustomWebTool("俄语语料库", "ruscorpora.ru/search?q={word}")
        assertTrue(custom.urlTemplate!!.startsWith("https://"))
        val updated = QuickLookupEngineStore.defaultTools + custom
        val encoded = QuickLookupEngineStore.encode(updated)
        val decoded = QuickLookupEngineStore.decode(encoded)
        assertEquals(updated.size, decoded.size)
        assertEquals(1, QuickLookupEngineStore.customEngineCount(decoded))
    }

    @Test
    fun rejectsUnsafeSchemesAndMalformedCustomUrlTemplates() {
        assertTrue(QuickLookupEngineStore.isValidCustomUrlTemplate("ruscorpora.ru/search?q={word}"))
        assertTrue(QuickLookupEngineStore.isValidCustomUrlTemplate("https://bkrs.info/slovo.php?ch={word}"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("javascript:alert(1)"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("file:///etc/passwd"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("data:text/html,hi"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("not a url"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("https://bkrs.info@evil.com/q={word}"))
        assertTrue(!QuickLookupEngineStore.isValidCustomUrlTemplate("https://user:pass@bkrs.info/q={word}"))

        val malicious = QuickLookupEngineStore.makeCustomWebTool("Evil", "javascript:alert({word})")
        assertEquals(null, QuickLookupEngineStore.resolveUrl(malicious, "дом"))
        assertEquals(null, QuickLookupEngineStore.resolveUrl(malicious, ""))

        val spoofed = QuickLookupEngineStore.makeCustomWebTool("Spoof", "https://bkrs.info@evil.com/q={word}")
        assertEquals(null, QuickLookupEngineStore.resolveUrl(spoofed, "дом"))
    }

    @Test
    fun prependCustomToolPinsNewEngineIntoSixCardDockAndLocalizesSubtitles() {
        val custom = QuickLookupEngineStore.makeCustomWebTool("Ruscorpora", "ruscorpora.ru/search?q={word}")
        val updated = QuickLookupEngineStore.prependCustomTool(QuickLookupEngineStore.defaultTools, custom)
        val dock = QuickLookupEngineStore.dockTools(updated)
        assertEquals(6, dock.size)
        assertEquals(custom.id, dock.first().id)
        assertEquals(QuickLookupToolKind.SETTINGS, dock.last().kind)

        val bkrs = QuickLookupEngineStore.defaultTools.first { it.id == "builtin.bkrs" }
        assertTrue(bkrs.subtitle(true).contains("словарь"))
        assertEquals(custom.subtitleZh, custom.subtitle(true))
    }

    @Test
    fun mnemonicEngineBreaksDownPrefixRootSuffixEnding() {
        val card = RussianMnemonicEngine.analyze("переводчик", "名词 翻译员")
        assertTrue(card.pieces.any { it.kind == MorphemeKind.PREFIX && it.text == "пере-" })
        assertTrue(card.formulaSummary.contains("+"))
        assertTrue(card.copyableSummary.contains("переводчик"))
        assertEquals("Приставка", MorphemeKind.PREFIX.label(true))
        assertEquals("Корень", MorphemeKind.ROOT.label(true))
        assertEquals("Суффикс", MorphemeKind.SUFFIX.label(true))
        assertEquals("Окончание", MorphemeKind.ENDING.label(true))
    }
}
