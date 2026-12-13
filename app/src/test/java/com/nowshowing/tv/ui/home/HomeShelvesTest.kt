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
}
