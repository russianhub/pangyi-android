package app.pangyi.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pangyi.android.ui.tools.TradeWorkbenchScreen
import app.pangyi.android.ui.tools.loadTradeWorkbenchPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TradeWorkbenchUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tradeWorkbenchFullInteractiveFlow() {
        val spokenTexts = mutableListOf<String>()
        val lookupWords = mutableListOf<String>()
        val privateTranslateTexts = mutableListOf<String>()
        var backTapped = false

        composeRule.setContent {
            MaterialTheme {
                TradeWorkbenchScreen(
                    ttsManager = null,
                    onBack = { backTapped = true },
                    onLookupWord = { lookupWords.add(it) },
                    onOpenPrivateTranslate = { privateTranslateTexts.add(it) },
                    onSpeakOverride = { spokenTexts.add(it) }
                )
            }
        }

        // 1. Offline dataset & privacy banner loaded
        composeRule.onNodeWithTag("trade.privacyBanner").assertIsDisplayed()
        composeRule.onNodeWithTag("trade.termCount").assertTextContains("84", substring = true)
        composeRule.onNodeWithTag("trade.term.term_001").assertIsDisplayed()

        // 2. Search filtering + category filtering
        composeRule.onNodeWithTag("trade.searchField").performTextInput("FOB")
        composeRule.onNodeWithTag("trade.term.term_003").assertIsDisplayed()
        composeRule.onNodeWithTag("trade.searchField").performTextClearance()

        composeRule.onNodeWithTag("trade.termCategory.customs").performClick()
        composeRule.onNodeWithTag("trade.termCategory.all").performClick()
        composeRule.onNodeWithTag("trade.term.term_001").assertIsDisplayed()

        // 3. Term TTS, Copy, and Word Lookup callbacks
        composeRule.onNodeWithTag("trade.term.speak.term_001").performClick()
        assertTrue("Expected term TTS invocation", spokenTexts.isNotEmpty())

        composeRule.onNodeWithTag("trade.term.copy.term_001").performClick()

        composeRule.onNodeWithTag("trade.term.lookup.term_001").performClick()
        assertEquals(1, lookupWords.size)
        assertTrue(lookupWords.first().contains("EXW"))

        // 4. Switch to 模板填空: filter, fill placeholders, verify rendered preview
        composeRule.onNodeWithTag("trade.tab.templates").performClick()
        composeRule.onNodeWithTag("trade.templateCategory.outreach").performClick()
        composeRule.onNodeWithTag("trade.template.tpl_001").performClick()

        composeRule.onNodeWithTag("trade.placeholder.company").performTextInput("PangyiTrade")
        composeRule.onNodeWithTag("trade.placeholder.product").performTextInput("CNC parts")

        composeRule.onNodeWithTag("trade.preview.ru")
            .performScrollTo()
            .assertTextContains("PangyiTrade", substring = true)
            .assertTextContains("CNC parts", substring = true)
        composeRule.onNodeWithTag("trade.preview.zh")
            .performScrollTo()
            .assertTextContains("PangyiTrade", substring = true)

        // 5. Template TTS, Copy, Private Translate Cancel & Confirm
        val speakCountBefore = spokenTexts.size
        composeRule.onNodeWithTag("trade.template.speak").performScrollTo().performClick()
        assertEquals(speakCountBefore + 1, spokenTexts.size)

        composeRule.onNodeWithTag("trade.template.copy").performScrollTo().performClick()

        // Cancel private translate dialog
        composeRule.onNodeWithTag("trade.template.privateTranslate").performScrollTo().performClick()
        composeRule.onNodeWithTag("trade.privateTranslateDialog.cancel").assertIsDisplayed().performClick()
        assertTrue("Cancel must not invoke private translate callback", privateTranslateTexts.isEmpty())

        // Confirm private translate dialog
        composeRule.onNodeWithTag("trade.template.privateTranslate").performScrollTo().performClick()
        composeRule.onNodeWithTag("trade.privateTranslateDialog.confirm").assertIsDisplayed().performClick()
        assertEquals(1, privateTranslateTexts.size)
        assertTrue(privateTranslateTexts.first().contains("PangyiTrade"))
        assertTrue(privateTranslateTexts.first().contains("CNC parts"))

        // 6. Switch to 风险核对: offline risk clause matching
        composeRule.onNodeWithTag("trade.tab.risk").performClick()
        composeRule.onNodeWithTag("trade.risk.input")
            .performTextInput("договором предусмотрена пеня и 100% постоплата")
        composeRule.onNodeWithTag("trade.risk.count").assertTextContains("2", substring = true)
        composeRule.onNodeWithTag("trade.risk.hit.risk_001").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trade.risk.hit.risk_002").performScrollTo().assertIsDisplayed()
        assertEquals(false, backTapped)
    }

    @Test
    fun tradeWorkbenchLoadFailureAndRetryRecovers() {
        var attempts = 0
        composeRule.setContent {
            MaterialTheme {
                TradeWorkbenchScreen(
                    ttsManager = null,
                    onBack = {},
                    packLoader = { ctx ->
                        attempts += 1
                        if (attempts == 1) null else loadTradeWorkbenchPack(ctx)
                    }
                )
            }
        }

        // First load fails -> retry button shown
        composeRule.onNodeWithTag("trade.retryButton").assertIsDisplayed().performClick()

        // Retry recovers offline dataset
        composeRule.onNodeWithTag("trade.privacyBanner").assertIsDisplayed()
        composeRule.onNodeWithTag("trade.termCount").assertTextContains("84", substring = true)
        composeRule.onNodeWithTag("trade.term.term_001").assertIsDisplayed()
        assertEquals(2, attempts)
    }
}
