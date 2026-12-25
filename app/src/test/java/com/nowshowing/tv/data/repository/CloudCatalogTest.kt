package com.nowshowing.tv.data.repository

import org.junit.Assert.*
import org.junit.Test

class CloudCatalogTest {
    @Test fun parsesAndDeduplicatesIdsInEditorialOrder() {
        val data = CloudCatalog.parse("""{"version":1,"sections":{"movies":["tt1375666","tt0133093","tt1375666"],"mood_Happy":["tt0382932"]}}""")
        assertEquals(listOf("tt1375666", "tt0133093"), data["movies"])
        assertEquals(listOf("tt0382932"), data["mood_Happy"])
    }
    @Test fun acceptsTheCatalogPublishedInThisRepository() {
        val published = java.io.File("../catalog/catalog.json").readText()
        assertTrue(CloudCatalog.parse(published).getValue("movies").size > 100)
    }
    @Test fun rejectsMalformedOrUnboundedCatalogs() {
        listOf("null", "{}", "{", """{"version":2,"sections":{"movies":["tt1375666"]}}""",
            """{"version":1,"sections":{"movies":["https://example.com"]}}""",
            """{"version":1,"sections":{"movies":[null]}}""",
            """{"version":1,"sections":{"movies":[]}}""",
            """{"version":1,"sections":{}}""").forEach { json ->
                assertTrue(json, runCatching { CloudCatalog.parse(json) }.isFailure)
            }
        val validMovies = (1..300).joinToString(",") { "\"tt${1000000 + it}\"" }
        val validSeries = (1..200).joinToString(",") { "\"tt${2000000 + it}\"" }
        val parsed = CloudCatalog.parse("""{"version":1,"sections":{"movies":[$validMovies],"series":[$validSeries]}}""")
        assertEquals(300, parsed["movies"]?.size)
        assertEquals(200, parsed["series"]?.size)

        val tooManyIds = List(CloudCatalog.MAX_SECTION_ITEMS + 1) { "\"tt1375666\"" }.joinToString(",")
        assertTrue(runCatching { CloudCatalog.parse("{\"version\":1,\"sections\":{\"movies\":[$tooManyIds]}}") }.isFailure)
        assertTrue(runCatching { CloudCatalog.parse(" ".repeat(CloudCatalog.MAX_BYTES.toInt() + 1)) }.isFailure)
    }
}
