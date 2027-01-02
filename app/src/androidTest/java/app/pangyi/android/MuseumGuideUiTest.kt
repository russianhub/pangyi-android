package app.pangyi.android

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.pangyi.android.core.InMemoryMuseumPersistence
import app.pangyi.android.core.MuseumExhibition
import app.pangyi.android.core.MuseumGuideStore
import app.pangyi.android.ui.tools.MuseumGuideScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MuseumGuideUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun scrollTourTo(tag: String) {
        composeRule.onNodeWithTag("museum_tour_list")
            .performScrollToNode(hasTestTag(tag))
    }

    private fun scrollFavoritesTo(tag: String) {
        composeRule.onNodeWithTag("museum_favorites_list")
            .performScrollToNode(hasTestTag(tag))
    }

    @Test
    fun q09_15_fullTourCloseHall2SkipFavoritesAndRestartRestore() {
        val persistence = InMemoryMuseumPersistence()
        var activeStore = MuseumGuideStore(MuseumExhibition.defaultOffline(), persistence)
        val sessionVersion = mutableIntStateOf(0)

        composeRule.setContent {
            val version by sessionVersion
            val storeForSession = remember(version) { activeStore }
            MuseumGuideScreen(onBack = {}, injectedStore = storeForSession)
        }

        // 1. Starts at Hall 1 with exact full title
        scrollTourTo("museum_current_hall_card")
        composeRule.onNodeWithTag("museum_current_hall")
            .assertIsDisplayed()
            .assertTextEquals("第一厅 · 古代陶器")

        // 2. Favorite Hall 1 exhibit, advance to Hall 2, assert exact full title & store state
        scrollTourTo("museum_exhibit_card_ex-1-1")
        composeRule.onNodeWithTag("museum_fav_ex-1-1").performClick()

        scrollTourTo("museum_current_hall_card")
        composeRule.onNodeWithTag("museum_next_hall").performClick()
        composeRule.waitForIdle()
        assertEquals("hall-2", activeStore.snapshot.currentHallId)
        composeRule.onNodeWithTag("museum_current_hall")
            .assertIsDisplayed()
            .assertTextEquals("第二厅 · 冬日油画")

        // 3. Favorite Hall 2 exhibit
        scrollTourTo("museum_exhibit_card_ex-2-1")
        composeRule.onNodeWithTag("museum_fav_ex-2-1").performClick()

        // 4. Close Hall 2 -> current hall falls back to Hall 1, next hall skips Hall 2 to Hall 3
        scrollTourTo("museum_hall_row_hall-2")
        composeRule.onNodeWithTag("museum_toggle_close_hall-2").performClick()
        composeRule.waitForIdle()
        assertEquals("hall-1", activeStore.snapshot.currentHallId)

        scrollTourTo("museum_current_hall_card")
        composeRule.onNodeWithTag("museum_current_hall")
            .assertIsDisplayed()
            .assertTextEquals("第一厅 · 古代陶器")

        composeRule.onNodeWithTag("museum_next_hall").performClick()
        composeRule.waitForIdle()
        assertEquals("hall-3", activeStore.snapshot.currentHallId)
        composeRule.onNodeWithTag("museum_current_hall")
            .assertIsDisplayed()
            .assertTextEquals("第三厅 · 传统乐器")

        // 5. Switch to Favorites tab -> verify order, original full hall titles, closed badge & Russian label
        composeRule.onNodeWithTag("museum_tab_favorites").performClick()
        composeRule.waitForIdle()

        scrollFavoritesTo("museum_fav_card_ex-1-1")
        composeRule.onNodeWithTag("museum_fav_card_ex-1-1").assertIsDisplayed()
        composeRule.onNodeWithText("#1 · 第一厅 · 古代陶器").assertIsDisplayed()

        scrollFavoritesTo("museum_fav_card_ex-2-1")
        composeRule.onNodeWithTag("museum_fav_card_ex-2-1").assertIsDisplayed()
        composeRule.onNodeWithText("#2 · 第二厅 · 冬日油画（展厅已闭馆 · 仍可回看）").assertIsDisplayed()
        composeRule.onNodeWithText("У́тренний тума́н над замёрзшим бе́регом ре́ки. Холст, ма́сло.")
            .assertIsDisplayed()

        // 6. Simulate app restart by recreating store from the same persistence and recomposing screen
        activeStore = MuseumGuideStore(MuseumExhibition.defaultOffline(), persistence)
        sessionVersion.intValue += 1
        composeRule.waitForIdle()

        assertEquals("hall-3", activeStore.snapshot.currentHallId)
        scrollTourTo("museum_current_hall_card")
        composeRule.onNodeWithTag("museum_current_hall")
            .assertIsDisplayed()
            .assertTextEquals("第三厅 · 传统乐器")

        composeRule.onNodeWithTag("museum_tab_favorites").performClick()
        composeRule.waitForIdle()
        scrollFavoritesTo("museum_fav_card_ex-2-1")
        composeRule.onNodeWithText("#2 · 第二厅 · 冬日油画（展厅已闭馆 · 仍可回看）").assertIsDisplayed()
        composeRule.onNodeWithText("У́тренний тума́н над замёрзшим бе́регом ре́ки. Холст, ма́сло.")
            .assertIsDisplayed()
    }
}
