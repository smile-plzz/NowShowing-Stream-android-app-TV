package com.nowshowing.tv.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TitleIndexTest {
    /** The file that ships, so a broken rebuild fails here and not on a TV. */
    private val index = File("src/main/assets/${TitleIndex.ASSET}").bufferedReader().use(TitleIndex::parse)
    private val year = 2026

    @Test fun shippedIndexIsComplete() {
        assertTrue(index.titles.size > 4_000)
        assertEquals(index.titles.size, index.titles.distinctBy { it.imdbId }.size)
        assertTrue(index.titles.all { it.imdbId.matches(Regex("tt[0-9]{7,10}")) && it.title.isNotBlank() && it.genres.isNotEmpty() })
        assertEquals(index.titles.sortedByDescending { it.popularity }.map { it.popularity }, index.titles.map { it.popularity })
    }

    @Test fun everyTileLeadsSomewhereUseful() {
        val tiles = BrowseCollections.worlds + BrowseCollections.featured(year) + BrowseCollections.genres(index)
        assertEquals(tiles.size, tiles.distinctBy { it.key }.size)
        tiles.forEach { tile ->
            assertTrue("${tile.title} is nearly empty", index.query(tile.filter).size >= 20)
            assertEquals(tile, BrowseCollections.find(index, tile.key, year))
        }
    }

    @Test fun filtersCombine() {
        val filter = TitleFilter(isSeries = false, genre = "Crime", years = YearRange("1990s", 1990, 1999), languages = setOf("English"))
        val found = index.query(filter)
        assertTrue(found.any { it.title == "Pulp Fiction" })
        assertTrue(found.all { !it.isSeries && "Crime" in it.genres && it.year in 1990..1999 && "English" in it.languages })
    }

    @Test fun sortsByYearAndTitle() {
        val newest = index.query(TitleFilter(sort = TitleSort.NEWEST)).map { it.year }
        assertEquals(newest.sortedDescending(), newest)
        val titles = index.query(TitleFilter(sort = TitleSort.TITLE)).map { it.title.lowercase() }
        assertEquals(titles.sorted(), titles)
    }

    @Test fun yearRangesDoNotRepeat() {
        val ranges = BrowseCollections.yearRanges(year)
        assertEquals(listOf("2026", "2025", "2024", "2020s"), ranges.take(4).map { it.label })
        assertEquals(ranges.size, ranges.distinctBy { it.key }.size)
    }
}
