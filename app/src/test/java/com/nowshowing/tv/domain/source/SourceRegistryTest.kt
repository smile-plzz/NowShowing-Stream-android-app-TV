package com.nowshowing.tv.domain.source

import org.junit.Assert.*
import org.junit.Test

class SourceRegistryTest {
    @Test fun everyProviderHasMovieAndSeriesPlayersOverHttps() {
        assertEquals(11, SourceRegistry.SOURCES.map { it.id }.distinct().size)
        assertTrue(SourceRegistry.SOURCES.all { it.url.startsWith("https://") && it.tvUrl.startsWith("https://") })
    }
    @Test fun providerSpecificEpisodeAddresses() {
        fun episode(id: String) = SourceRegistry.buildVideoUrl(SourceRegistry.SOURCES.first { it.id == id }, "tt0903747", 2, 5, true)
        assertEquals("https://v2.vidsrc.me/embed/tt0903747/2-5/", episode("vidsrc_me"))
        assertEquals("https://multiembed.mov/?video_id=tt0903747&s=2&e=5", episode("multiembed"))
        assertEquals("https://www.2embed.cc/embedtv/tt0903747&s=2&e=5", episode("twoembed"))
        assertEquals("https://www.2embed.stream/embed/tv/tt0903747/2/5", episode("twoembed_stream"))
    }
    @Test fun movieAndSeriesRoutesRemainIntact() {
        val source = SourceRegistry.SOURCES.first { it.id == "vidsrc_to" }
        assertEquals("https://vidsrc.to/embed/movie/tt1375666", SourceRegistry.buildVideoUrl(source, "tt1375666"))
        assertEquals("https://vidsrc.to/embed/tv/tt0903747/2/5", SourceRegistry.buildVideoUrl(source, "tt0903747", 2, 5, true))
    }
    @Test fun getNextSourceCyclesThroughAllProvidersInOrder() {
        var current = SourceRegistry.SOURCES.first()
        val visited = mutableListOf(current)
        for (i in 1 until SourceRegistry.SOURCES.size) {
            current = SourceRegistry.getNextSource(current)
            visited.add(current)
            assertEquals(SourceRegistry.SOURCES[i], current)
        }
        assertEquals(SourceRegistry.SOURCES.size, visited.distinct().size)
    }
    @Test fun getNextSourceWrapsAroundAtEndOfList() {
        val lastSource = SourceRegistry.SOURCES.last()
        val wrapped = SourceRegistry.getNextSource(lastSource)
        assertEquals(SourceRegistry.SOURCES.first(), wrapped)
    }
    @Test fun getNextSourceWithUnknownSourceDefaultsToFirst() {
        val unknown = VideoSource("non_existent_source", "NonExistent", "https://example.com/movie/", "https://example.com/tv/")
        val result = SourceRegistry.getNextSource(unknown)
        assertEquals(SourceRegistry.SOURCES.first(), result)
    }
    @Test fun getNextSourcePreservesVideoUrlParameters() {
        val first = SourceRegistry.SOURCES.first()
        val next = SourceRegistry.getNextSource(first)
        val url = SourceRegistry.buildVideoUrl(next, "tt1375666", 3, 7, isSeries = true)
        assertTrue(url.contains("tt1375666"))
        assertTrue(url.contains("3") && url.contains("7"))
    }
}
