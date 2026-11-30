package com.nowshowing.tv.domain.source

import android.content.Context
import android.content.SharedPreferences

object SourceRegistry {

    private const val PREFS_NAME = "nowshowing_source_prefs"
    private const val KEY_PREFERRED_SOURCE = "preferred_source_name"

    // Web player providers rendered inside the sandboxed WebView.
    val SOURCES: List<VideoSource> = listOf(
        VideoSource(
            id = "vidsrc_to",
            name = "VidSrc.to",
            url = "https://vidsrc.to/embed/movie/",
            tvUrl = "https://vidsrc.to/embed/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "autoembed",
            name = "AutoEmbed",
            url = "https://autoembed.co/movie/imdb/",
            tvUrl = "https://autoembed.co/tv/imdb/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "twoembed",
            name = "2Embed",
            url = "https://www.2embed.cc/embed/",
            tvUrl = "https://www.2embed.cc/embedtv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "twoembed_stream",
            name = "2Embed.stream",
            url = "https://www.2embed.stream/embed/movie/",
            tvUrl = "https://www.2embed.stream/embed/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "vidsrc_icu",
            name = "VidSrc.icu",
            url = "https://vidsrc.icu/embed/movie/",
            tvUrl = "https://vidsrc.icu/embed/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "vidsrc_xyz",
            name = "VidSrc.xyz",
            url = "https://vidsrc.xyz/embed/movie/",
            tvUrl = "https://vidsrc.xyz/embed/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "vidsrc_me",
            name = "VidSrc.me",
            url = "https://v2.vidsrc.me/embed/",
            tvUrl = "https://v2.vidsrc.me/embed/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "moviesapi",
            name = "MoviesAPI",
            url = "https://moviesapi.club/movie/",
            tvUrl = "https://moviesapi.club/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "multiembed",
            name = "MultiEmbed",
            url = "https://multiembed.mov/?video_id=",
            tvUrl = "https://multiembed.mov/?video_id=",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "embedsu",
            name = "EmbedSu",
            url = "https://embed.su/embed/movie/",
            tvUrl = "https://embed.su/embed/tv/",
            description = "Web player • availability depends on the provider"
        ),
        VideoSource(
            id = "vidsrc_mov",
            name = "VidSrc.mov",
            url = "https://vidsrc.mov/embed/movie/",
            tvUrl = "https://vidsrc.mov/embed/tv/",
            description = "Web player • availability depends on the provider"
        )
    )

    fun buildVideoUrl(
        source: VideoSource,
        imdbId: String,
        season: Int = 1,
        episode: Int = 1,
        isSeries: Boolean = false
    ): String? {
        if (isSeries) {
            val base = source.tvUrl ?: return null
            return when {
                base.contains("vidsrc.me") -> "$base$imdbId/$season-$episode/"
                base.contains("multiembed.mov") -> "$base$imdbId&s=$season&e=$episode"
                base.contains("2embed.cc") -> "$base$imdbId&s=$season&e=$episode"
                base.contains("autoembed") -> "$base$imdbId/$season/$episode"
                base.contains("moviesapi") -> "$base$imdbId/$season/$episode"
                else -> "$base$imdbId/$season/$episode"
            }
        } else {
            val base = source.url ?: return null
            return when {
                base.contains("vidsrc.me") -> "$base$imdbId/"
                base.contains("multiembed.mov") -> "$base$imdbId"
                else -> "$base$imdbId"
            }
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
