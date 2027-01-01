package app.pangyi.android

import app.pangyi.android.core.ProDailyQuota
import app.pangyi.android.core.ProEntitlementHelper
import app.pangyi.android.core.ProEntitlementSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ProEntitlementTest {
    @Test
    fun redeemCodeNormalizationAndFormatting() {
        assertEquals("PYAB12CD34EF56", ProEntitlementHelper.normalizeRedeemCode(" py-ab12-cd34-ef56 "))
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.formatRedeemCodeInput("pyab12cd34ef56"))
        val deliveryMsg = "感谢购买旁译俄语！【兑换码】：py-ab12-cd34-ef56 请在App内激活"
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.extractRedeemCode(deliveryMsg))
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.formatRedeemCodeInput(deliveryMsg))
        // Short-prefix (<= 20 chars) must not corrupt the code into "ID-PYAB-12CD-34EF"
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.formatRedeemCodeInput("ID:PY-AB12-CD34-EF56"))
        // Full-width ASCII, em-dash, en-dash, and zero-width space must normalize cleanly
        val fullWidth = "卡密：ＰＹ—ＡＢ１２–ＣＤ３４\u200B－ＥＦ５６"
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.findRedeemCode(fullWidth))
        assertEquals("PY-AB12-CD34-EF56", ProEntitlementHelper.extractRedeemCode(fullWidth))
        // Unrelated clipboard text must return null from findRedeemCode
        assertEquals(null, ProEntitlementHelper.findRedeemCode("Hello World 2027 without code"))
        assertTrue(ProEntitlementHelper.isCompleteRedeemCode("PY-AB12-CD34-EF56"))
        assertFalse(ProEntitlementHelper.isCompleteRedeemCode("PY-AB12"))
        // Localized Russian prices present for every plan
        assertTrue(ProEntitlementHelper.androidRedeemPlans.all { it.priceRu.isNotBlank() && !it.priceRu.contains("年") })
    }

    @Test
    fun freeVsProExpirationAndCustomEngineGate() {
        val now = Instant.parse("2026-12-24T00:00:00Z")
        val free = ProEntitlementSnapshot.FREE
        assertFalse(free.isActive(now))
        assertEquals(null, free.remainingDays(now))
        assertTrue(free.canAddCustomEngine(0, now))
        assertTrue(free.canAddCustomEngine(1, now))
        assertFalse(free.canAddCustomEngine(2, now))

        val activePro = ProEntitlementSnapshot(
            userId = "u1",
            tier = "pro",
            isPro = true,
            planId = "pro_365d",
            source = "redeem_code",
            status = "active",
            isLifetime = false,
            expiresAt = "2027-12-24T00:00:00Z",
            quota = ProDailyQuota(translateLimit = 100, translateRemaining = 100, customEngineLimit = -1)
        )
        assertTrue(activePro.isActive(now))
        assertEquals(365, activePro.remainingDays(now))
        assertTrue(activePro.formattedExpiry(ru = false, now = now).contains("剩余 365 天"))
        assertTrue(activePro.canAddCustomEngine(25, now))

        val expiredPro = activePro.copy(expiresAt = "2026-12-23T23:59:59Z")
        assertFalse(expiredPro.isActive(now))
        assertEquals(null, expiredPro.remainingDays(now))
        assertTrue(expiredPro.formattedExpiry(ru = false, now = now).contains("到期"))
        assertTrue(expiredPro.formattedExpiry(ru = true, now = now).contains("истёк"))
        assertFalse(expiredPro.canAddCustomEngine(2, now))

        val revokedPro = activePro.copy(status = "revoked")
        assertFalse(revokedPro.isActive(now))
        assertTrue(revokedPro.formattedExpiry(ru = false, now = now).contains("撤销"))

        val lifetime = activePro.copy(isLifetime = true, expiresAt = null)
        assertTrue(lifetime.isActive(now))
        assertEquals(null, lifetime.remainingDays(now))
        assertTrue(lifetime.formattedExpiry(ru = false, now = now).contains("永久"))
    }

    @Test
    fun exportUtilsRespectsFreeLimitAndCsvEscaping() {
        val items = (0 until 25).map { idx ->
            app.pangyi.android.core.SavedVocabItem(
                id = "w_$idx",
                lemma = "слово$idx",
                stress = "сло́во$idx",
                gloss = if (idx == 0) "词, \"核心\"义" else "释义$idx",
                stage = idx % 5
            )
        }
        val freeTsv = app.pangyi.android.core.ExportUtils.buildAnkiTsv(items, isPro = false)
        assertEquals(20, freeTsv.lines().size)
        assertTrue(freeTsv.contains("сло́во19\t"))
        assertFalse(freeTsv.contains("сло́во20\t"))

        val proTsv = app.pangyi.android.core.ExportUtils.buildAnkiTsv(items, isPro = true)
        assertEquals(25, proTsv.lines().size)
        assertTrue(proTsv.contains("сло́во24\t"))

        val csv = app.pangyi.android.core.ExportUtils.buildVocabCsv(items.take(2), isPro = true)
        assertTrue(csv.startsWith("\uFEFFRussian,Stressed,Chinese,Stage"))
        assertTrue(csv.contains("\"词, \"\"核心\"\"义\""))
    }

    @Test
    fun errorMapperLocalizesBillingAndSeparatesGeneralTimeoutFromTranslateTimeout() {
        val billingTimeoutZh = app.pangyi.android.core.PangyiErrorMapper.toUserMessage(504, null, null, ru = false)
        assertTrue(billingTimeoutZh.contains("网络请求超时"))
        assertFalse(billingTimeoutZh.contains("在线翻译"))

        val translateTimeoutZh = app.pangyi.android.core.PangyiErrorMapper.toUserMessage(504, "upstream_translation_timeout", null, ru = false)
        assertTrue(translateTimeoutZh.contains("在线翻译响应超时"))

        val usedRu = app.pangyi.android.core.PangyiErrorMapper.toUserMessage(409, "redeem_code_already_used", null, ru = true)
        assertTrue(usedRu.contains("использован"))

        val disabledZh = app.pangyi.android.core.PangyiErrorMapper.toUserMessage(503, "billing_disabled", null, ru = false)
        assertTrue(disabledZh.contains("暂未开放"))
    }
}
