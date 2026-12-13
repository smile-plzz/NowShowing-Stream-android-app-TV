package com.nowshowing.tv.ui.details

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayLabelTest {
    @Test fun movieIsPlainPlay() = assertEquals("Play", playLabel("movie", 3, 4))
    @Test fun seriesShowsSeasonAndEpisode() = assertEquals("Play S2 E5", playLabel("series", 2, 5))
}
