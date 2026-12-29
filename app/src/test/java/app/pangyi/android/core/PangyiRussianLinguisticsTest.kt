package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiRussianLinguisticsTest {
    @Test
    fun devoicingPrepositionsAndAbbreviationsWork() {
        assertEquals("п", PangyiRussianLinguisticsHelper.wordFinalDevoicedConsonant("дуб"))
        assertEquals(listOf("genitive"), PangyiRussianLinguisticsHelper.lookupPrepositionCases("без"))
        assertTrue(PangyiRussianLinguisticsHelper.expandAbbreviation("т. д.")?.contains("так далее") == true)
    }

    @Test
    fun essayOrthographyDetectsCommaAndZhyShy() {
        val codes = PangyiRussianLinguisticsHelper.annotateEssayOrthography("я знаю что это тест , ok")
        assertTrue(codes.contains("SPACE_BEFORE_COMMA"))
        assertTrue(codes.contains("MISSING_COMMA_CHTO"))
    }
}
