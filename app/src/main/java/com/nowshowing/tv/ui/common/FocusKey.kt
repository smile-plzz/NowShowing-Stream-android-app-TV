package com.nowshowing.tv.ui.common

/** Stable focus keys: "{shelfId}:{imdbId}". Never title or poster URL. */
object FocusKey {
    fun of(shelfId: String, imdbId: String) = "$shelfId:$imdbId"
    fun shelfOf(key: String) = key.substringBefore(':')
    fun idOf(key: String) = key.substringAfter(':', "")
}
