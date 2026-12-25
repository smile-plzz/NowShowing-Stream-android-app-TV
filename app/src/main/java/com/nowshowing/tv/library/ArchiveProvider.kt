package com.nowshowing.tv.library

import com.google.gson.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Calendar

/**
 * Films on the Internet Archive that are old enough to be in the public domain in the United States, where
 * copyright in a film ends 95 years after the year it was published. Anyone can upload to the Archive, so
 * age is checked here instead of trusting that an upload is allowed. Copies taken from commercial discs are
 * skipped too: their restorations and new scores can still be protected.
 */
class ArchiveProvider(
    private val http: OkHttpClient = libraryHttp,
    private val base: HttpUrl = "https://archive.org/".toHttpUrl(),
    private val currentYear: () -> Int = { Calendar.getInstance().get(Calendar.YEAR) }
) : PlaybackProvider {
    override val id = ID
    override val name = "Internet Archive"

    override fun mayHave(request: TitleRequest): Boolean =
        !request.isSeries && request.runtimeMinutes > 0 && request.year in 1880..newestPublicDomainYear()

    private fun newestPublicDomainYear() = currentYear() - 96

    override suspend fun find(request: TitleRequest): List<PlaybackCandidate> {
        if (!mayHave(request)) return emptyList()
        val search = base.newBuilder().addPathSegment("advancedsearch.php")
            .addQueryParameter("q", "external-identifier:\"urn:imdb:${request.imdbId}\" AND mediatype:movies " +
                "AND (collection:feature_films OR collection:silent_films)")
            .addQueryParameter("fl[]", "identifier,title")
            .addQueryParameter("sort[]", "downloads desc")
            .addQueryParameter("rows", "10").addQueryParameter("output", "json").build()
        val items = http.json(Request.Builder().url(search).build()).getAsJsonObject("response")?.objects("docs").orEmpty()
        return items.asSequence().filterNot(::isDiscCopy).mapNotNull { it.text("identifier") }.take(2).toList()
            .mapNotNull { identifier -> file(identifier, request.runtimeMinutes) }
    }

    /** Many uploads carry an MP4 of only the first reel, so a file must be about as long as the film. */
    private suspend fun file(identifier: String, runtimeMinutes: Int): PlaybackCandidate? {
        val listing = http.json(Request.Builder().url(
            base.newBuilder().addPathSegment("metadata").addPathSegment(identifier).build()).build())
        val best = listing.objects("files").filter {
            val seconds = it.text("length")?.toDoubleOrNull() ?: 0.0
            it.text("name").orEmpty().endsWith(".mp4", ignoreCase = true) && seconds >= runtimeMinutes * 60 * COMPLETE
        }
            .maxByOrNull { it.number("height") ?: 0 } ?: return null
        val url = base.newBuilder().addPathSegment("download").addPathSegment(identifier)
            .apply { best.text("name").orEmpty().split('/').forEach { addPathSegment(it) } }.build()
        return PlaybackCandidate(id, name, url.toString(), quality = best.number("height")?.let { "${it}p" }.orEmpty())
    }

    private fun isDiscCopy(item: JsonObject): Boolean {
        val identifier = item.text("identifier").orEmpty()
        return identifier.startsWith("ptp_", true) || DISC.containsMatchIn(item.text("title").orEmpty() + " " + identifier)
    }

    companion object {
        const val ID = "internet_archive"
        private const val COMPLETE = 0.75 // Silent films run at different speeds, so prints differ in length.
        private val DISC = Regex("blu-?ray|bdrip|dvd|web-?dl|webrip|x26[45]|criterion|remux", RegexOption.IGNORE_CASE)
    }
}
