package com.nowshowing.tv.data.repository

import android.content.Context
import com.nowshowing.tv.diagnostics.MetadataMetrics
import com.google.gson.Gson
import com.nowshowing.tv.data.api.ApiClient
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.db.NowShowingDatabase
import com.nowshowing.tv.data.db.WatchlistItem
import com.nowshowing.tv.data.model.OmdbSearchResponse
import com.nowshowing.tv.data.model.OmdbSeasonResponse
import com.nowshowing.tv.data.model.OmdbTitleDetail
import com.nowshowing.tv.data.model.isUsable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.nowshowing.tv.data.db.RecentItem

data class GenreRowSeed(
    val id: String,
    val label: String,
    val seed: List<String>
)

class MediaRepository(
    private val context: Context,
    private val api: com.nowshowing.tv.data.api.OmdbApiService = ApiClient.service,
    private val db: NowShowingDatabase = NowShowingDatabase.getInstance(context),
    private val catalog: suspend (Context) -> Map<String, List<String>> = CloudCatalog::sections
) {
    private val gson = Gson()
    suspend fun catalogSeeds(section: String, fallback: List<String>): List<String> =
        catalog(context)[section] ?: fallback
    suspend fun curatedMoodIds(mood: String): List<String> = catalogSeeds("mood_$mood",
        com.nowshowing.tv.domain.mood.MoodSeeds.ids[mood].orEmpty()).take(24)


    companion object {
        /** Details rarely change, and the free OMDb quota is small. */
        internal const val DETAIL_CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000L
        private val memoryCache = MetadataCache<OmdbTitleDetail>()
        internal fun clearMemoryCache() = memoryCache.clear()
        private val requestLocks = Array(64) { Mutex() }
        private val networkSlots = Semaphore(2)
        private val keySelection = com.nowshowing.tv.data.api.MetadataKeySelection()

        val TRENDING_SEED = listOf(
            "Dune: Part Two", "Oppenheimer", "The Bear", "Fallout", "Shogun",
            "Godzilla x Kong", "Civil War", "Baby Reindeer", "Ripley", "3 Body Problem"
        )

        val GENRE_ROWS = listOf(
            GenreRowSeed(
                id = "action",
                label = "Action & Adventure",
                seed = listOf("Avengers", "Mission Impossible", "John Wick", "Mad Max", "Fast Five", "Extraction", "The Bourne", "Gladiator")
            ),
            GenreRowSeed(
                id = "scifi",
                label = "Sci-Fi & Fantasy",
                seed = listOf("Dune", "Interstellar", "The Matrix", "Blade Runner", "Arrival", "Star Wars", "Guardians of the Galaxy", "Edge of Tomorrow")
            ),
            GenreRowSeed(
                id = "drama",
                label = "Acclaimed Drama",
                seed = listOf("Oppenheimer", "Parasite", "The Godfather", "Forrest Gump", "Whiplash", "Moonlight", "The Green Mile", "12 Angry Men")
            ),
            GenreRowSeed(
                id = "comedy",
                label = "Comedy",
                seed = listOf("Superbad", "Barbie", "The Grand Budapest Hotel", "Knives Out", "Booksmart", "Deadpool", "Free Guy", "Game Night")
            ),
            GenreRowSeed(
                id = "thriller",
                label = "Thrillers",
                seed = listOf("Se7en", "Gone Girl", "Prisoners", "Shutter Island", "Knives Out", "Fight Club", "Zodiac", "Nightcrawler")
            )
        )

        val POPULAR_MOVIES = listOf(
            "Inception", "The Matrix", "Interstellar", "The Avengers", "Avatar",
            "Titanic", "Jurassic Park", "Forrest Gump", "The Lion King", "Gladiator",
            "Pulp Fiction", "Fight Club", "The Lord of the Rings", "Star Wars", "Dune",
            "Parasite", "The Dark Knight", "Oppenheimer", "Barbie", "Top Gun: Maverick",
            "Everything Everywhere All at Once", "Spider-Man: No Way Home",
            "Black Panther", "Joker", "Knives Out", "Get Out", "La La Land",
            "The Grand Budapest Hotel", "Mad Max: Fury Road", "Whiplash", "Arrival", "Coco"
        )

        val POPULAR_TV = listOf(
            "Breaking Bad", "Game of Thrones", "The Office", "Friends", "The Simpsons",
            "Stranger Things", "The Mandalorian", "The Crown", "Westworld", "Chernobyl",
            "The Witcher", "Black Mirror", "Succession", "The Last of Us", "House of the Dragon",
            "Squid Game", "Ozark", "Better Call Saul", "Ted Lasso", "Severance",
            "Andor", "The Bear", "White Lotus", "Peaky Blinders", "Dark", "Money Heist", "Fleabag"
        )
    }

    private fun failureOf(e: Exception): MetadataFailure = when {
        e is MetadataUnavailable -> e.failure
        e is java.io.IOException -> MetadataFailure.NETWORK
        // OMDb answers 401 both for a bad key and for a good key that is out of requests for the day.
        e is retrofit2.HttpException && e.code() == 401 -> classifyMetadataError(
            runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        ).takeIf { it == MetadataFailure.QUOTA } ?: MetadataFailure.KEY
        e is retrofit2.HttpException && e.code() == 429 -> MetadataFailure.QUOTA
        else -> MetadataFailure.SERVICE
    }

    private suspend fun <T> request(fetch: suspend (String) -> T, error: (T) -> String?): T =
        networkSlots.withPermit {
            MetadataHealth.check()
            val generation = MetadataHealth.generation
            val keys = ApiClient.metadataKeys(context)
            // Only a rejected/invalid credential permits failover. Quota, network, service and
            // no-results responses do not become a reason to cycle credentials.
            repeat(keys.size) {
                val key = keySelection.next(keys, generation)
                    ?: run {
                        if (MetadataHealth.generation == generation) MetadataHealth.record(MetadataFailure.KEY)
                        throw MetadataUnavailable(MetadataFailure.KEY)
                    }
                try {
                    MetadataMetrics.requests.incrementAndGet()
                    val started = android.os.SystemClock.elapsedRealtime()
                    val result = fetch(key)
                    error(result)?.let { throw MetadataUnavailable(classifyMetadataError(it)) }
                    MetadataMetrics.success(android.os.SystemClock.elapsedRealtime() - started)
                    if (MetadataHealth.generation == generation) MetadataHealth.success()
                    return@withPermit result
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (e: Exception) {
                    val failure = failureOf(e)
                    if (failure == MetadataFailure.KEY && MetadataHealth.generation == generation) {
                        keySelection.reject(key, keys, generation)
                    } else {
                        if (MetadataHealth.generation == generation) MetadataHealth.record(failure)
                        throw MetadataUnavailable(failure)
                    }
                }
            }
            if (MetadataHealth.generation == generation) MetadataHealth.record(MetadataFailure.KEY)
            throw MetadataUnavailable(MetadataFailure.KEY)
        }

    suspend fun search(query: String, page: Int = 1, type: String? = null, year: Int? = null): OmdbSearchResponse =
        withContext(Dispatchers.IO) {
            val cacheKey = "search_${query.trim().lowercase()}_${page}_${type.orEmpty()}" + (year?.let { "_year_$it" } ?: "")
            requestLocks[(cacheKey.hashCode() and Int.MAX_VALUE) % requestLocks.size].withLock {
                fun cached(stale: Boolean): OmdbSearchResponse? = db.getCachedPayload(cacheKey, stale)?.let {
                    runCatching { gson.fromJson(it, OmdbSearchResponse::class.java) }.getOrNull()
                }
                cached(false)?.let { return@withContext it }
                try {
                    val response = request({ key -> api.searchTitles(
                        apiKey = key, query = query, page = page,
                        type = type?.takeUnless { it.isBlank() || it == "all" }, year = year
                    ) }) { if (it.response == "False") it.error ?: "Service error" else null }
                    db.setCachedPayload(cacheKey, gson.toJson(response), 60 * 60 * 1000L)
                    response
                } catch (failure: MetadataUnavailable) {
                    if (failure.failure != MetadataFailure.NO_RESULTS) cached(true)?.let {
                        MetadataMetrics.staleHits.incrementAndGet(); MetadataHealth.stale(); return@withContext it.copy(isStale = true)
                    }
                    OmdbSearchResponse(null, "0", "False", failure.failure.message)
                }
            }
        }

    private suspend fun cachedDetail(key: String, fetch: suspend (String) -> OmdbTitleDetail): OmdbTitleDetail? =
        withContext(Dispatchers.IO) {
            // Striped locks bound synchronization memory and coalesce matching concurrent lookups.
            requestLocks[(key.hashCode() and Int.MAX_VALUE) % requestLocks.size].withLock {
                memoryCache.get(key)?.let { MetadataMetrics.memoryHits.incrementAndGet(); return@withContext it }
                db.getCachedPayload(key)?.let { json ->
                    try {
                        val detail = gson.fromJson(json, OmdbTitleDetail::class.java)
                        if (detail != null && detail.isUsable()) {
                            MetadataMetrics.diskHits.incrementAndGet()
                            // Disk expiry stays authoritative; do not extend it in the memory tier.
                            return@withContext detail
                        }
                    } catch (_: Exception) { /* Invalid cached JSON: refetch. */ }
                }
                try {
                    val detail = request(fetch) { if (it.response == "False") it.error ?: "Service error" else null }
                    if (!detail.isUsable()) return@withContext null
                    db.setCachedPayload(key, gson.toJson(detail), DETAIL_CACHE_TTL_MS)
                    memoryCache.put(key, detail)
                    if (detail.imdbID.isNotBlank()) {
                        val idKey = "details_${detail.imdbID}"
                        db.setCachedPayload(idKey, gson.toJson(detail), DETAIL_CACHE_TTL_MS)
                        memoryCache.put(idKey, detail)
                    }
                    detail
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: MetadataUnavailable) {
                    if (failure.failure == MetadataFailure.NO_RESULTS) return@withContext null
                    db.getCachedPayload(key, allowStale = true)?.let { json ->
                        runCatching { gson.fromJson(json, OmdbTitleDetail::class.java) }.getOrNull()?.takeIf { it.isUsable() }?.let {
                            MetadataMetrics.staleHits.incrementAndGet(); MetadataHealth.stale(); return@withContext it
                        }
                    }
                    null
                }
            }
        }

    suspend fun getDetails(imdbId: String): OmdbTitleDetail? = cachedDetail("details_$imdbId") { key ->
        api.getDetails(apiKey = key, imdbId = imdbId)
    }

    suspend fun getDetailsByTitle(title: String, type: String? = null): OmdbTitleDetail? {
        if (title.matches(Regex("tt[0-9]{7,10}"))) return getDetails(title)?.takeIf { type == null || type == "all" || it.type == type }
        val normalizedType = type?.takeUnless { it.isBlank() || it == "all" }
        // Keep v1 disk-cache keys so upgrading does not discard warm metadata.
        val key = "title_${title.trim()}_${normalizedType ?: ""}"
        return cachedDetail(key) { credential ->
            api.getDetailsByTitle(credential, title.trim(), normalizedType)
        }
    }

    suspend fun lookupTitles(titles: List<String>, type: String? = null): List<OmdbTitleDetail> =
        coroutineScope {
            val deferred = titles.distinct().map { title ->
                async { getDetailsByTitle(title, type) }
            }
            deferred.awaitAll().filterNotNull().distinctBy { it.imdbID }
        }

    /** Publish warm cache first without network; then bounded batches in original seed order. */
    suspend fun lookupTitlesProgressively(
        titles: List<String>, type: String? = null,
        publish: suspend (List<OmdbTitleDetail>) -> Unit
    ): List<OmdbTitleDetail> {
        val seeds = titles.distinct()
        val resolved = linkedMapOf<String, OmdbTitleDetail>()
        withContext(Dispatchers.IO) {
            seeds.forEach { title ->
                val key = if (title.matches(Regex("tt[0-9]{7,10}"))) "details_$title" else "title_${title.trim()}_${type?.takeUnless { it.isBlank() || it == "all" }.orEmpty()}"
                val detail = memoryCache.get(key) ?: db.getCachedPayload(key)?.let {
                    runCatching { gson.fromJson(it, OmdbTitleDetail::class.java) }.getOrNull()
                }
                if (detail != null && detail.isUsable() && (type == null || type == "all" || detail.type == type)) resolved[title] = detail
            }
        }
        fun snapshot() = seeds.mapNotNull { resolved[it] }.distinctBy { it.imdbID }
        if (resolved.isNotEmpty()) publish(snapshot())
        seeds.filterNot { it in resolved }.chunked(2).forEach { batch ->
            val details = coroutineScope { batch.map { title -> async { title to getDetailsByTitle(title, type) } }.awaitAll() }
            details.forEach { (title, detail) -> if (detail != null) resolved[title] = detail }
            if (resolved.isNotEmpty()) publish(snapshot())
        }
        return snapshot()
    }

    suspend fun getSeason(imdbId: String, season: Int): OmdbSeasonResponse? = withContext(Dispatchers.IO) {
        val cacheKey = "season_${imdbId}_$season"
        val cachedJson = db.getCachedPayload(cacheKey)
        if (cachedJson != null) {
            try {
                return@withContext gson.fromJson(cachedJson, OmdbSeasonResponse::class.java)
            } catch (_: Exception) {}
        }

        try {
            requestLocks[(cacheKey.hashCode() and Int.MAX_VALUE) % requestLocks.size].withLock {
                db.getCachedPayload(cacheKey)?.let {
                    runCatching { gson.fromJson(it, OmdbSeasonResponse::class.java) }.getOrNull()?.let { return@withContext it }
                }
                val response = request({ key -> api.getSeason(key, imdbId, season) }) {
                    if (it.response == "False") it.error ?: "Service error" else null
                }
                db.setCachedPayload(cacheKey, gson.toJson(response), 7 * 24 * 60 * 60 * 1000L)
                response
            }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (failure: MetadataUnavailable) {
            if (failure.failure == MetadataFailure.NO_RESULTS) return@withContext null
            db.getCachedPayload(cacheKey, true)?.let {
                runCatching { gson.fromJson(it, OmdbSeasonResponse::class.java) }.getOrNull()?.also { MetadataHealth.stale() }
            }
        }
    }

    suspend fun cachedCandidates(): List<OmdbTitleDetail> = withContext(Dispatchers.IO) {
        db.cachedDetailPayloads().mapNotNull {
            runCatching { gson.fromJson(it, OmdbTitleDetail::class.java) }.getOrNull()
        }.filter { it.isUsable() }
            .distinctBy { it.imdbID }.take(100)
    }

    suspend fun moodCandidates(mood: String): List<OmdbTitleDetail> {
        val cached = cachedCandidates()
        // Small authored seed pool, hydrated sequentially through the existing global request gate.
        val ids = curatedMoodIds(mood)
        val known = cached.map { it.imdbID }.toSet()
        val additions = ids.filterNot { it in known }.mapNotNull { getDetails(it) }
        return (cached + additions).distinctBy { it.imdbID }
    }

    suspend fun relatedTitles(detail: OmdbTitleDetail): List<OmdbTitleDetail> = withContext(Dispatchers.Default) {
        val seeds = catalogSeeds(if (detail.type == "series") "series" else "movies", emptyList()).take(8)
        val hydrated = lookupTitles(seeds, detail.type)
        (cachedCandidates() + hydrated).distinctBy { it.imdbID }.map { it to com.nowshowing.tv.domain.recommendation.LocalRelevance.relatedScore(detail, it) }
            .filter { it.second > 0 }.sortedWith(compareByDescending<Pair<OmdbTitleDetail, Int>> { it.second }
                .thenBy { it.first.imdbID }).take(6).map { it.first }
    }

    suspend fun clearMetadataCache() = withContext(Dispatchers.IO) {
        // Serialize against every repository read/write so cleared entries cannot be repopulated by in-flight requests.
        suspend fun clearAt(index: Int) {
            if (index == requestLocks.size) { db.clearMetadata(); memoryCache.clear() }
            else requestLocks[index].withLock { clearAt(index + 1) }
        }
        clearAt(0)
    }

    // =========================================================================
    // Watchlist & History
    // =========================================================================

    suspend fun getRecentlyOpened(): List<RecentItem> = withContext(Dispatchers.IO) { db.getRecentlyOpened() }

    suspend fun recordRecentlyOpened(item: RecentItem) = withContext(Dispatchers.IO) { db.upsertRecentlyOpened(item) }

    suspend fun removeRecentlyOpened(imdbId: String) = withContext(Dispatchers.IO) { db.removeRecentlyOpened(imdbId) }

    suspend fun setRecentlyWatched(imdbId: String, watched: Boolean) =
        withContext(Dispatchers.IO) { db.setRecentlyWatched(imdbId, watched) }

    suspend fun getWatchlist(): List<WatchlistItem> = withContext(Dispatchers.IO) {
        db.getWatchlist()
    }

    suspend fun isInWatchlist(imdbId: String): Boolean = withContext(Dispatchers.IO) {
        db.isInWatchlist(imdbId)
    }

    suspend fun toggleWatchlist(detail: OmdbTitleDetail): Boolean = withContext(Dispatchers.IO) {
        val inList = db.isInWatchlist(detail.imdbID)
        if (inList) {
            db.removeFromWatchlist(detail.imdbID)
            false
        } else {
            db.addToWatchlist(
                WatchlistItem(
                    imdbID = detail.imdbID,
                    title = detail.title,
                    poster = if (detail.poster != "N/A") detail.poster ?: "" else "",
                    year = detail.year,
                    type = detail.type ?: "movie"
                )
            )
            true
        }
    }

    suspend fun removeFromWatchlist(imdbId: String) = withContext(Dispatchers.IO) {
        db.removeFromWatchlist(imdbId)
    }

    suspend fun addToWatchlist(item: WatchlistItem) = withContext(Dispatchers.IO) {
        db.addToWatchlist(item)
    }

    suspend fun getContinueWatching(): List<ContinueItem> = withContext(Dispatchers.IO) {
        db.getContinueWatching()
    }

    suspend fun updateContinueWatching(
        imdbId: String,
        title: String,
        poster: String,
        year: String,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        positionMs: Long = 0L,
        durationMs: Long = 0L
    ) = withContext(Dispatchers.IO) {
        db.upsertContinueWatching(
            ContinueItem(
                imdbID = imdbId,
                title = title,
                poster = poster,
                year = year,
                type = type,
                season = season,
                episode = episode,
                positionMs = positionMs,
                durationMs = durationMs
            )
        )
    }

    suspend fun removeFromContinueWatching(imdbId: String) = withContext(Dispatchers.IO) {
        db.removeFromContinueWatching(imdbId)
    }

    suspend fun getRecentSearches(): List<String> = withContext(Dispatchers.IO) {
        db.getRecentSearches()
    }

    suspend fun addRecentSearch(query: String) = withContext(Dispatchers.IO) {
        db.addRecentSearch(query)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        db.clearSearchHistory()
    }

    // =========================================================================
    // Watched Episodes & Library Backup
    // =========================================================================

    suspend fun isEpisodeWatched(imdbId: String, season: Int, episode: Int): Boolean = withContext(Dispatchers.IO) {
        db.isEpisodeWatched(imdbId, season, episode)
    }

    suspend fun getWatchedEpisodes(imdbId: String): Set<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        db.getWatchedEpisodes(imdbId)
    }

    suspend fun setEpisodeWatched(imdbId: String, season: Int, episode: Int, watched: Boolean) = withContext(Dispatchers.IO) {
        db.setEpisodeWatched(imdbId, season, episode, watched)
    }

    suspend fun markPreviousEpisodesWatched(
        imdbId: String,
        upToSeason: Int,
        upToEpisode: Int,
        seasonEpisodeCounts: Map<Int, Int> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        db.markPreviousEpisodesWatched(imdbId, upToSeason, upToEpisode, seasonEpisodeCounts)
    }

    suspend fun exportLibraryJson(): String = withContext(Dispatchers.IO) {
        val backup = db.exportLibrary()
        gson.toJson(backup)
    }

    suspend fun importLibraryJson(jsonString: String): com.nowshowing.tv.data.db.LibraryImportResult = withContext(Dispatchers.IO) {
        if (jsonString.length > 5 * 1024 * 1024) throw IllegalArgumentException("Backup file exceeds 5MB limit")
        val backup = runCatching {
            val json = com.google.gson.JsonParser.parseString(jsonString).asJsonObject
            gson.fromJson(com.nowshowing.tv.data.db.ShrunkBackup.restoreKeys(json), com.nowshowing.tv.data.db.LibraryBackup::class.java)
        }.getOrNull()
            ?: throw IllegalArgumentException("Malformed library backup JSON")
        if (backup.version != 1) throw IllegalArgumentException("Unsupported backup version: ${backup.version}")
        db.importLibrary(backup)
    }

    suspend fun resetAppData(keepWatchlist: Boolean) = withContext(Dispatchers.IO) {
        db.resetData(keepWatchlist)
        clearMetadataCache()
    }

    suspend fun testMetadataKey(key: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = key.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(IllegalArgumentException("Key cannot be empty"))
        try {
            val res = api.getDetails(apiKey = trimmed, imdbId = "tt0111161")
            if (res.title.isNotBlank() && res.title != "N/A") {
                Result.success("Key verified! Resolved \"${res.title}\" (${res.year})")
            } else {
                Result.failure(IllegalStateException("OMDb rejected key: title not returned"))
            }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (e: Exception) {
            val message = when (val failure = failureOf(e)) {
                MetadataFailure.KEY -> "OMDb does not accept this key."
                MetadataFailure.QUOTA -> "This key has no requests left today. Try again tomorrow."
                else -> failure.message
            }
            Result.failure(IllegalStateException(message))
        }
    }
}
