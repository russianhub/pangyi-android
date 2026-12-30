package app.pangyi.android

import app.pangyi.android.core.InMemoryMuseumPersistence
import app.pangyi.android.core.MuseumExhibition
import app.pangyi.android.core.MuseumGuideStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseumGuideStoreTest {

    @Test
    fun q09_15_threeHallTourSkipsClosedMiddleHallAndPreservesFavoritesAcrossRelaunch() {
        val persistence = InMemoryMuseumPersistence()
        val store = MuseumGuideStore(MuseumExhibition.defaultOffline(), persistence)

        assertEquals(listOf("hall-1", "hall-2", "hall-3"), store.orderedHalls.map { it.id })

        // 1. Favorite exhibits across different halls: Hall 2 -> Hall 1 -> Hall 3
        store.toggleFavorite("ex-2-1")
        store.toggleFavorite("ex-1-1")
        store.toggleFavorite("ex-3-1")

        // 2. Close middle hall (Hall 2) and advance from Hall 1 -> skips Hall 2 -> Hall 3
        store.selectHall("hall-1")
        store.setHallClosed("hall-2", true)
        assertEquals(listOf("hall-1", "hall-3"), store.activeTourHalls.map { it.id })
        val next = store.advanceToNextOpenHall()
        assertEquals("hall-3", next?.id)

        // 3. Favorites preserve exact order, Russian text, and hall title even for closed Hall 2
        val favs = store.orderedFavoriteEntries
        assertEquals(listOf("ex-2-1", "ex-1-1", "ex-3-1"), favs.map { it.exhibit.id })
        assertEquals("第二厅 · 冬日油画", favs[0].hallTitleZh)
        assertTrue(favs[0].exhibit.labelRu.contains("У́тренний тума́н"))
        assertTrue(favs[0].isHallClosed)
        assertFalse(favs[1].isHallClosed)

        // 4. Simulate app relaunch with a fresh store reading the same persisted storage
        val relaunched = MuseumGuideStore(MuseumExhibition.defaultOffline(), persistence)
        assertTrue(relaunched.isHallClosed("hall-2"))
        assertEquals(listOf("hall-1", "hall-3"), relaunched.activeTourHalls.map { it.id })
        assertEquals("hall-3", relaunched.currentHall?.id)
        val relaunchedFavs = relaunched.orderedFavoriteEntries
        assertEquals(listOf("ex-2-1", "ex-1-1", "ex-3-1"), relaunchedFavs.map { it.exhibit.id })
        assertEquals("第二厅 · 冬日油画", relaunchedFavs[0].hallTitleZh)
        assertEquals(favs[0].exhibit.labelRu, relaunchedFavs[0].exhibit.labelRu)
        assertTrue(relaunchedFavs[0].isHallClosed)
    }
}
