package com.nowshowing.tv.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeShelvesTest {
    @Test fun toggleHidesThenShows() {
        val hidden = HomeShelves.toggled(emptySet(), "trending")
        assertEquals(setOf("trending"), hidden)
        assertEquals(emptySet<String>(), HomeShelves.toggled(hidden, "trending"))
    }

    @Test fun optionIdsAreUniqueAndCoverFixedShelves() {
        val ids = HomeShelves.options().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("trending", "pop_movies", "pop_tv")))
    }

    @Test fun orderReconcilesUnknownAndMissingIds() {
        val all = HomeShelves.options().map { it.id }
        assertEquals(all, HomeShelves.orderedIds(emptyList()))
        val saved = listOf("pop_tv", "ghost", "trending")
        val ordered = HomeShelves.orderedIds(saved)
        assertEquals(listOf("pop_tv", "trending"), ordered.take(2))
        assertEquals(all.toSet(), ordered.toSet())
    }

    @Test fun moveClampsAtEdgesAndHiddenAreFiltered() {
        val all = HomeShelves.options().map { it.id }
        assertEquals(all, HomeShelves.moved(all, all.first(), -1))
        val down = HomeShelves.moved(all, all.first(), 1)
        assertEquals(all[1], down.first())
        assertEquals(all.first(), down[1])
        assertEquals(down.filter { it != "trending" }, HomeShelves.visibleOrder(down, setOf("trending")))
    }
}
