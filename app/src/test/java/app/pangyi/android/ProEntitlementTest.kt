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
    }

    @Test
    fun freeVsProExpirationAndCustomEngineGate() {
        val now = Instant.parse("2026-12-24T00:00:00Z")
        val free = ProEntitlementSnapshot.FREE
        assertFalse(free.isActive(now))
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
        assertTrue(activePro.canAddCustomEngine(25, now))

        val expiredPro = activePro.copy(expiresAt = "2026-12-23T23:59:59Z")
        assertFalse(expiredPro.isActive(now))
        assertFalse(expiredPro.canAddCustomEngine(2, now))

        val lifetime = activePro.copy(isLifetime = true, expiresAt = null)
        assertTrue(lifetime.isActive(now))
        assertTrue(lifetime.formattedExpiry(ru = false).contains("永久"))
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
}
