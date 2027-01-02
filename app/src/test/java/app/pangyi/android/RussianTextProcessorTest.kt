package app.pangyi.android

import androidx.compose.ui.graphics.Color
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RussianTextProcessorTest {

    @Test
    fun normalizedSearchKey_stripsStressAndFoldsYo() {
        assertEquals("елка", RussianTextProcessor.normalizedSearchKey("  Ё́лка "))
        assertEquals("арбуз", RussianTextProcessor.normalizedSearchKey("арбу́з"))
        assertEquals("замок", RussianTextProcessor.normalizedSearchKey("замо́к"))
    }

    @Test
    fun containsCyrillic_detectsRussianVsChinese() {
        assertTrue(RussianTextProcessor.containsCyrillic("привет"))
        assertTrue(RussianTextProcessor.containsCyrillic("Ёж"))
        assertFalse(RussianTextProcessor.containsCyrillic("你好世界"))
        assertFalse(RussianTextProcessor.containsCyrillic("hello 123"))
    }

    @Test
    fun buildStressedAnnotatedString_highlightsStressedVowelWhenEnabled() {
        val highlighted = RussianTextProcessor.buildStressedAnnotatedString(
            text = "арбу́з",
            highlightStress = true,
            stressColor = Color.Red
        )
        assertEquals("арбу́з", highlighted.text)
        assertEquals(1, highlighted.spanStyles.size)
        assertEquals(Color.Red, highlighted.spanStyles.first().item.color)

        val plain = RussianTextProcessor.buildStressedAnnotatedString(
            text = "арбу́з",
            highlightStress = false,
            stressColor = Color.Red
        )
        assertTrue(plain.spanStyles.isEmpty())
    }

    @Test
    fun prepareSpokenText_stripsAcuteAccentsAndCapsMaxLength() {
        assertEquals("привет мир", RussianTtsManager.prepareSpokenText("  приве́т   ми́р \n "))
        assertEquals("", RussianTtsManager.prepareSpokenText("   \t\n "))
        val huge = "а".repeat(5_000)
        assertEquals(RussianTtsManager.MAX_TTS_CHARS, RussianTtsManager.prepareSpokenText(huge).length)
        assertEquals("приве", RussianTtsManager.prepareSpokenText("приве́т", maxChars = 5))
    }
}
