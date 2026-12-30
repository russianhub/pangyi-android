package app.pangyi.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pangyi.android.core.InMemoryMuseumPersistence
import app.pangyi.android.core.MuseumExhibition
import app.pangyi.android.core.MuseumGuideStore
import app.pangyi.android.ui.tools.MuseumGuideScreen
import org.junit.Rule
import org.junit.Test

class MuseumGuideUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun q09_15_closeHall2SkipsInTourAndKeepsFavoritedHall2RussianLabelVisible() {
        val persistence = InMemoryMuseumPersistence()
        val store = MuseumGuideStore(MuseumExhibition.defaultOffline(), persistence)

        composeRule.setContent {
            MuseumGuideScreen(onBack = {}, injectedStore = store)
        }

        // Favorite Hall 1 exhibit, advance to Hall 2, favorite Hall 2 exhibit
        composeRule.onNodeWithTag("museum_fav_ex-1-1").performClick()
        composeRule.onNodeWithTag("museum_next_hall").performClick()
        composeRule.onNodeWithTag("museum_current_hall").assertTextContains("第二厅 · 冬日油画")
        composeRule.onNodeWithTag("museum_fav_ex-2-1").performClick()

        // Close Hall 2 -> current hall falls back to Hall 1, and next hall skips Hall 2 to Hall 3
        composeRule.onNodeWithTag("museum_toggle_close_hall-2").performClick()
        composeRule.onNodeWithTag("museum_current_hall").assertTextContains("第一厅 · 古代陶器")
        composeRule.onNodeWithTag("museum_next_hall").performClick()
        composeRule.onNodeWithTag("museum_current_hall").assertTextContains("第三厅 · 传统乐器")

        // Switch to Favorites tab -> both Hall 1 and closed Hall 2 favorites remain visible with Russian text & hall name
        composeRule.onNodeWithTag("museum_tab_favorites").performClick()
        composeRule.onNodeWithTag("museum_fav_card_ex-1-1").assertIsDisplayed()
        composeRule.onNodeWithTag("museum_fav_card_ex-2-1").assertIsDisplayed()
        composeRule.onNodeWithText("У́тренний тума́н над замёрзшим бе́регом ре́ки. Холст, ма́сло.", substring = true)
            .assertIsDisplayed()
    }
}
