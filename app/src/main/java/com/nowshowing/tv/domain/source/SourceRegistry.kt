package com.nowshowing.tv.domain.source

import android.content.Context
import android.content.SharedPreferences

/** A provider with its own web player. Movie and episode addresses continue from [url] and [tvUrl]. */
data class VideoSource(val id: String, val name: String, val url: String, val tvUrl: String)

object SourceRegistry {

    private const val PREFS_NAME = "nowshowing_source_prefs"
    private const val KEY_PREFERRED_SOURCE = "preferred_source_name"

    val SOURCES = listOf(
        VideoSource("vidsrc_to", "VidSrc.to", "https://vidsrc.to/embed/movie/", "https://vidsrc.to/embed/tv/"),
        VideoSource("autoembed", "AutoEmbed", "https://autoembed.co/movie/imdb/", "https://autoembed.co/tv/imdb/"),
        VideoSource("twoembed", "2Embed", "https://www.2embed.cc/embed/", "https://www.2embed.cc/embedtv/"),
        VideoSource("twoembed_stream", "2Embed.stream", "https://www.2embed.stream/embed/movie/", "https://www.2embed.stream/embed/tv/"),
        VideoSource("vidsrc_icu", "VidSrc.icu", "https://vidsrc.icu/embed/movie/", "https://vidsrc.icu/embed/tv/"),
        VideoSource("vidsrc_xyz", "VidSrc.xyz", "https://vidsrc.xyz/embed/movie/", "https://vidsrc.xyz/embed/tv/"),
        VideoSource("vidsrc_me", "VidSrc.me", "https://v2.vidsrc.me/embed/", "https://v2.vidsrc.me/embed/"),
        VideoSource("moviesapi", "MoviesAPI", "https://moviesapi.club/movie/", "https://moviesapi.club/tv/"),
        VideoSource("multiembed", "MultiEmbed", "https://multiembed.mov/?video_id=", "https://multiembed.mov/?video_id="),
        VideoSource("embedsu", "EmbedSu", "https://embed.su/embed/movie/", "https://embed.su/embed/tv/"),
        VideoSource("vidsrc_mov", "VidSrc.mov", "https://vidsrc.mov/embed/movie/", "https://vidsrc.mov/embed/tv/")
    )

    /** The address of a provider's player for a movie or an episode. */
    fun buildVideoUrl(source: VideoSource, imdbId: String, season: Int = 1, episode: Int = 1, isSeries: Boolean = false): String {
        if (!isSeries) return if ("vidsrc.me" in source.url) "${source.url}$imdbId/" else "${source.url}$imdbId"
        val base = source.tvUrl
        return when {
            "vidsrc.me" in base -> "$base$imdbId/$season-$episode/"
            "multiembed.mov" in base || "2embed.cc" in base -> "$base$imdbId&s=$season&e=$episode"
            else -> "$base$imdbId/$season/$episode"
        }
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getPreferredSource(context: Context): VideoSource {
        val defaultName = SOURCES.first().name
        val name = getPrefs(context).getString(KEY_PREFERRED_SOURCE, defaultName)
        return SOURCES.firstOrNull { it.name == name } ?: SOURCES.first()
    }

    fun setPreferredSource(context: Context, sourceName: String) {
        getPrefs(context).edit().putString(KEY_PREFERRED_SOURCE, sourceName).apply()
    }

    fun getSourceForTitle(context: Context, imdbId: String): VideoSource {
        val id = getPrefs(context).getString("title_source_$imdbId", null)
        return SOURCES.firstOrNull { it.id == id } ?: getPreferredSource(context)
    }

    fun setSourceForTitle(context: Context, imdbId: String, source: VideoSource) {
        getPrefs(context).edit().putString("title_source_$imdbId", source.id).apply()
    }

    fun getNextSource(currentSource: VideoSource): VideoSource {
        val idx = SOURCES.indexOfFirst { it.name == currentSource.name }
        if (idx == -1 || idx >= SOURCES.lastIndex) {
            return SOURCES.first()
        }
        return SOURCES[idx + 1]
    }
}
