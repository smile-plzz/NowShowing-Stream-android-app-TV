package com.nowshowing.tv.library

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nowshowing.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class ServerRefused(val code: Int) : IOException("Server answered HTTP $code")

/** Shared by the providers; short timeouts because the viewer is waiting. */
internal val libraryHttp: OkHttpClient by lazy {
    OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build()
}

internal suspend fun OkHttpClient.json(request: Request): JsonObject = runInterruptible(Dispatchers.IO) {
    newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw ServerRefused(response.code)
        val text = response.body?.string().orEmpty()
        runCatching { JsonParser.parseString(text).asJsonObject }.getOrElse { throw IOException("Unexpected answer from server") }
    }
}

internal fun JsonObject.text(name: String): String? = get(name)?.takeIf { it.isJsonPrimitive }?.asString
internal fun JsonObject.number(name: String): Int? = get(name)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
internal fun JsonObject.objects(name: String): List<JsonObject> =
    get(name)?.takeIf { it.isJsonArray }?.asJsonArray?.filter { it.isJsonObject }?.map { it.asJsonObject }.orEmpty()

private fun authorization(deviceId: String, token: String? = null): String =
    "MediaBrowser Client=\"NowShowing TV\", Device=\"Android TV\", DeviceId=\"$deviceId\", " +
        "Version=\"${BuildConfig.VERSION_NAME}\"" + (token?.let { ", Token=\"$it\"" } ?: "")

object JellyfinLogin {
    /** Exchanges a password for a token. The password is never stored. */
    suspend fun signIn(
        url: String, username: String, password: String, deviceId: String, http: OkHttpClient = libraryHttp
    ): LibraryServer {
        val body = JsonObject().apply { addProperty("Username", username); addProperty("Pw", password) }
        val answer = http.json(
            Request.Builder().url("$url/Users/AuthenticateByName")
                .header("Authorization", authorization(deviceId))
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        )
        val token = answer.text("AccessToken")
        val userId = answer.getAsJsonObject("User")?.text("Id")
        if (token.isNullOrBlank() || userId.isNullOrBlank()) throw IOException("Unexpected answer from server")
        val name = runCatching {
            http.json(Request.Builder().url("$url/System/Info/Public").build()).text("ServerName")
        }.getOrNull()
        return LibraryServer(answer.text("ServerId") ?: url, name ?: url.toHttpUrl().host, url, userId, token)
    }
}

class JellyfinProvider(
    private val server: LibraryServer,
    private val deviceId: String,
    private val http: OkHttpClient = libraryHttp
) : PlaybackProvider {
    override val id = server.id
    override val name = server.name
    private val headers = mapOf("Authorization" to authorization(deviceId, server.token))

    override suspend fun find(request: TitleRequest): List<PlaybackCandidate> {
        val matches = get("Users/${server.userId}/Items") {
            addQueryParameter("searchTerm", request.title)
            addQueryParameter("includeItemTypes", if (request.isSeries) "Series" else "Movie")
            addQueryParameter("recursive", "true")
            addQueryParameter("fields", "ProviderIds,MediaSources,ProductionYear")
            addQueryParameter("limit", "25")
        }.objects("Items")
        val item = pickMatch(matches, request) ?: return emptyList()
        val playable = if (request.isSeries) episode(item, request) ?: return emptyList() else item
        return playable.objects("MediaSources").flatMap { candidates(playable.text("Id") ?: return emptyList(), it) }
    }

    private suspend fun episode(series: JsonObject, request: TitleRequest): JsonObject? =
        get("Shows/${series.text("Id")}/Episodes") {
            addQueryParameter("userId", server.userId)
            addQueryParameter("season", request.season.toString())
            addQueryParameter("fields", "MediaSources")
        }.objects("Items").firstOrNull {
            // Specials can be listed inside a season, so check the season as well.
            it.number("IndexNumber") == request.episode && (it.number("ParentIndexNumber") ?: request.season) == request.season &&
                it.text("LocationType") != "Virtual"
        }

    private fun candidates(itemId: String, source: JsonObject): List<PlaybackCandidate> {
        val sourceId = source.text("Id") ?: return emptyList()
        val video = source.objects("MediaStreams").firstOrNull { it.text("Type") == "Video" }
        val height = video?.number("Height")
        val direct = url("Videos/$itemId/stream") {
            addQueryParameter("static", "true")
            addQueryParameter("mediaSourceId", sourceId)
        }
        val transcode = url("Videos/$itemId/master.m3u8") {
            addQueryParameter("mediaSourceId", sourceId)
            addQueryParameter("deviceId", deviceId)
            addQueryParameter("playSessionId", UUID.randomUUID().toString())
            addQueryParameter("videoCodec", "h264")
            addQueryParameter("audioCodec", "aac")
            addQueryParameter("videoBitRate", "8000000")
            addQueryParameter("audioBitRate", "192000")
            addQueryParameter("transcodingMaxAudioChannels", "2")
            addQueryParameter("segmentContainer", "ts")
        }
        return listOf(
            PlaybackCandidate(id, name, direct.toString(), headers = headers, quality = height?.let { "${it}p" }.orEmpty()),
            PlaybackCandidate(id, name, transcode.toString(), isHls = true, headers = headers, quality = "Converted", isTranscode = true)
        )
    }

    private fun url(path: String, query: HttpUrl.Builder.() -> Unit): HttpUrl =
        "${server.url}/$path".toHttpUrl().newBuilder().apply(query).build()

    private suspend fun get(path: String, query: HttpUrl.Builder.() -> Unit): JsonObject =
        http.json(Request.Builder().url(url(path, query)).apply { headers.forEach { (k, v) -> header(k, v) } }.build())

    companion object {
        /** The IMDb id decides. Without one, title and year must both agree, so remakes are not confused. */
        internal fun pickMatch(items: List<JsonObject>, request: TitleRequest): JsonObject? {
            fun imdb(item: JsonObject) = item.getAsJsonObject("ProviderIds")?.entrySet()
                ?.firstOrNull { it.key.equals("Imdb", true) }?.value?.takeIf { it.isJsonPrimitive }?.asString
            return items.firstOrNull { imdb(it) == request.imdbId } ?: items.firstOrNull {
                imdb(it).isNullOrBlank() && request.year > 0 && it.number("ProductionYear") == request.year &&
                    simplify(it.text("Name").orEmpty()) == simplify(request.title)
            }
        }

        private fun simplify(title: String) = title.lowercase().filter { it.isLetterOrDigit() }
    }
}
