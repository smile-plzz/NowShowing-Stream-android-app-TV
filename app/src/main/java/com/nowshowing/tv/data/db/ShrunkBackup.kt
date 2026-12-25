package com.nowshowing.tv.data.db

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * The published 1.6.0-rc.5 release APK wrote backups with shortened keys, because its shrinker renamed the
 * backup classes. Those files are the only copy some viewers have, so they are translated on import.
 * The key order below was read from that APK.
 */
internal object ShrunkBackup {
    private val watchlist = listOf("imdbID", "title", "poster", "year", "type", "dateAdded")
    private val recentlyOpened =
        listOf("imdbID", "title", "poster", "year", "type", "season", "episode", "sourceId", "watched", "updatedAt")
    private val watchedEpisodes = listOf("imdbID", "season", "episode", "watchedAt")

    fun restoreKeys(backup: JsonObject): JsonObject {
        val shrunk = !backup.has("watchlist") && listOf("b", "c", "d").all { backup.get(it)?.isJsonArray == true }
        if (!shrunk) return backup
        return JsonObject().apply {
            addProperty("version", 1)
            add("exportedAt", backup.get("a"))
            add("watchlist", rename(backup.getAsJsonArray("b"), watchlist))
            add("recentlyOpened", rename(backup.getAsJsonArray("c"), recentlyOpened))
            add("watchedEpisodes", rename(backup.getAsJsonArray("d"), watchedEpisodes))
        }
    }

    private fun rename(rows: JsonArray, names: List<String>) = JsonArray().apply {
        rows.filter { it.isJsonObject }.forEach { row ->
            add(JsonObject().apply {
                names.forEachIndexed { index, name -> row.asJsonObject.get(('a' + index).toString())?.let { add(name, it) } }
            })
        }
    }
}
