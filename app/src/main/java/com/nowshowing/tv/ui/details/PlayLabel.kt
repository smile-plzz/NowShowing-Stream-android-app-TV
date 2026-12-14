package com.nowshowing.tv.ui.details

/** Primary action label per UX spec: "Play" for movies, "Play S2 E5" for series. */
fun playLabel(type: String, season: Int, episode: Int): String =
    if (type == "series") "Play S$season E$episode" else "Play"
