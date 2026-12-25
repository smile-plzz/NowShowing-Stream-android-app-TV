package com.nowshowing.tv.library

/** What the viewer asked to watch. */
data class TitleRequest(
    val imdbId: String,
    val title: String,
    val year: Int,
    val isSeries: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1,
    /** Zero when unknown. */
    val runtimeMinutes: Int = 0
)

/** One playable address for a title. A provider can offer several, for example direct play and a transcode. */
data class PlaybackCandidate(
    val providerId: String,
    val providerName: String,
    val url: String,
    val isHls: Boolean = false,
    /** Sent with every media request, so credentials stay out of URLs and logs. */
    val headers: Map<String, String> = emptyMap(),
    val quality: String = "",
    /** A re-encoded version, used when the TV cannot decode the original. */
    val isTranscode: Boolean = false
) {
    val label: String get() = listOf(providerName, quality).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * A place the viewer is entitled to play from. Implementations return an empty list when they do not
 * have the title and throw when they could not be asked, so an outage is never mistaken for a missing title.
 */
interface PlaybackProvider {
    val id: String
    val name: String

    /** Cheap local check that avoids a network request for titles this provider can never have. */
    fun mayHave(request: TitleRequest): Boolean = true

    suspend fun find(request: TitleRequest): List<PlaybackCandidate>
}

/** Why playback stopped, in terms that decide what to try next. */
enum class PlaybackProblem {
    OFFLINE, TIMEOUT, UNREACHABLE, REFUSED, UNSUPPORTED
}

/** OMDb writes "66 min" or "N/A". */
fun runtimeMinutes(omdb: String?): Int = omdb?.removeSuffix(" min")?.replace(",", "")?.trim()?.toIntOrNull() ?: 0
