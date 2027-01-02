package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiGuardsTest {
    @Test
    fun privacyDlpBlocksPiiAndAllowsShortGenericPhrase() {
        assertTrue(PangyiPrivacyDlpGuard.luhnCheck("4532015112830366"))
        assertFalse(PangyiPrivacyDlpGuard.luhnCheck("4532015112830367"))
        assertTrue(PangyiPrivacyDlpGuard.classify("Доброе утро").allowPublicCache)
        assertTrue(PangyiPrivacyDlpGuard.classify("联系 user@example.com").reasons.contains("EMAIL"))
        assertTrue(PangyiPrivacyDlpGuard.classify("ИНН 7707083893").reasons.contains("RU_GOV_ID"))
        assertTrue(PangyiPrivacyDlpGuard.classify("Цена с НДС 1000").reasons.contains("PRIVATE_BUSINESS_OR_DOC"))
    }

    @Test
    fun shareIntakeBlocksUrlAutoFetchAndRedactsPii() {
        assertFalse(PangyiShareIntakeGuard.sanitize("   ").accepted)
        val res = PangyiShareIntakeGuard.sanitize("链接 https://example.com/a 邮箱 a@b.com +79991234567")
        assertTrue(res.accepted)
        assertTrue(res.autoFetchBlocked)
        assertEquals(listOf("https://example.com/a"), res.detectedUrls)
        assertEquals(2, res.redactedCount)
        assertTrue(res.displayText.contains("[REDACTED_EMAIL]"))
        assertTrue(res.displayText.contains("[REDACTED_PHONE]"))
    }
}
