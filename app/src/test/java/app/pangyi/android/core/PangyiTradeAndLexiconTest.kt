package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiTradeAndLexiconTest {
    @Test
    fun falseFriendLookupWorksWithoutStress() {
        val ff = PangyiTradeAndLexiconHelper.lookupFalseFriend("магазин")
        assertEquals("商店", ff?.rightZh)
        assertEquals("杂志", ff?.wrongZh)
        assertNull(PangyiTradeAndLexiconHelper.lookupFalseFriend("книга"))
    }

    @Test
    fun incotermsCustomsAndPostalValidation() {
        val cif = PangyiTradeAndLexiconHelper.lookupIncoterm("cif")
        assertEquals("seller", cif?.freightBy)
        assertEquals("seller", cif?.insuranceBy)
        assertTrue(PangyiTradeAndLexiconHelper.customsChecklist("CIF").any { it.contains("Insurance") })
        assertTrue(PangyiTradeAndLexiconHelper.isValidRussianPostalCode("101000"))
        assertFalse(PangyiTradeAndLexiconHelper.isValidRussianPostalCode("1010"))
    }
}
