package com.nowshowing.tv.data.catalog

import android.content.Context
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Reader

/** One row of the bundled index. Posters, plots and ratings come from OMDb when a card is on screen. */
data class IndexedTitle(
    val imdbId: String,
    val title: String,
    val isSeries: Boolean,
    val year: Int,
    val genres: List<String>,
    val languages: List<String>,
    val countries: List<String>,
    /** Number of Wikipedia language editions covering the title. */
    val popularity: Int
) {
    val type: String get() = if (isSeries) "series" else "movie"
}

enum class TitleSort(val label: String) { POPULAR("Best known"), NEWEST("Newest"), OLDEST("Oldest"), TITLE("Title A–Z") }

data class YearRange(val label: String, val from: Int, val to: Int) {
    val key: String get() = "$from-$to"
}

/** Null means "any". Every set of values matches when the title has at least one of them. */
data class TitleFilter(
    val isSeries: Boolean? = null,
    val genre: String? = null,
    val years: YearRange? = null,
    val languages: Set<String> = emptySet(),
    val countries: Set<String> = emptySet(),
    val sort: TitleSort = TitleSort.POPULAR
) {
    fun matches(title: IndexedTitle): Boolean =
        (isSeries == null || title.isSeries == isSeries) &&
            (genre == null || genre in title.genres) &&
            (years == null || title.year in years.from..years.to) &&
            (languages.isEmpty() || title.languages.any { it in languages }) &&
            (countries.isEmpty() || title.countries.any { it in countries })
}

class TitleIndex(val genres: List<String>, val titles: List<IndexedTitle>) {

    fun query(filter: TitleFilter): List<IndexedTitle> {
        val matching = titles.filter(filter::matches)
        return when (filter.sort) {
            TitleSort.POPULAR -> matching // The file is stored in this order.
            TitleSort.NEWEST -> matching.sortedByDescending { it.year }
            TitleSort.OLDEST -> matching.sortedBy { it.year }
            TitleSort.TITLE -> matching.sortedBy { it.title.lowercase() }
        }
    }

    /** Languages with enough titles to be worth offering, most common first. */
    val languages: List<String> by lazy { common { it.languages } }
    val countries: List<String> by lazy { common { it.countries } }

    val genreCounts: Map<String, Int> by lazy { titles.flatMap { it.genres }.groupingBy { it }.eachCount() }

    private fun common(values: (IndexedTitle) -> List<String>): List<String> =
        titles.flatMap(values).groupingBy { it }.eachCount()
            .filterValues { it >= MIN_FACET_SIZE }.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }

    companion object {
        const val ASSET = "catalog/titles.json"
        private const val MIN_FACET_SIZE = 10
        private val lock = Mutex()
        @Volatile private var loaded: TitleIndex? = null

        suspend fun load(context: Context): TitleIndex = loaded ?: lock.withLock {
            loaded ?: withContext(Dispatchers.IO) {
                context.assets.open(ASSET).bufferedReader().use(::parse)
            }.also { loaded = it }
        }

        /** Streams the file so a low-memory TV never holds the whole JSON tree. */
        fun parse(reader: Reader): TitleIndex {
            var genres = emptyList<String>()
            val titles = ArrayList<IndexedTitle>(6000)
            // Languages and countries repeat thousands of times; keep one String of each.
            val pool = HashMap<String, String>()
            val json = JsonReader(reader)
            json.beginObject()
            while (json.hasNext()) when (json.nextName()) {
                "version" -> require(json.nextInt() == 1) { "Unsupported title index version" }
                "genres" -> genres = json.strings(pool)
                "titles" -> {
                    json.beginArray()
                    while (json.hasNext()) titles += json.title(genres, pool)
                    json.endArray()
                }
                else -> json.skipValue()
            }
            json.endObject()
            return TitleIndex(genres, titles)
        }

        private fun JsonReader.title(genres: List<String>, pool: MutableMap<String, String>): IndexedTitle {
            beginArray()
            val row = IndexedTitle(
                imdbId = nextString(),
                title = nextString(),
                isSeries = nextInt() == 1,
                year = nextInt(),
                genres = buildList { beginArray(); while (hasNext()) add(genres[nextInt()]); endArray() },
                languages = strings(pool),
                countries = strings(pool),
                popularity = nextInt()
            )
            endArray()
            return row
        }

        private fun JsonReader.strings(pool: MutableMap<String, String>): List<String> = buildList {
            beginArray()
            while (hasNext()) nextString().let { add(pool.getOrPut(it) { it }) }
            endArray()
        }
    }
}

/** A named starting point for browsing: a genre, a part of the world, or an authored collection. */
data class BrowseCollection(val key: String, val title: String, val subtitle: String, val filter: TitleFilter)

object BrowseCollections {

    fun genres(index: TitleIndex): List<BrowseCollection> = index.genres.map { genre ->
        BrowseCollection("genre-$genre", genre, "${index.genreCounts[genre] ?: 0} titles", TitleFilter(genre = genre))
    }

    val worlds = listOf(
        BrowseCollection("world-hollywood", "Hollywood", "American film", TitleFilter(isSeries = false, countries = setOf("United States"))),
        BrowseCollection("world-british", "British", "Film and television from the UK", TitleFilter(countries = setOf("United Kingdom"))),
        BrowseCollection("world-south-asia", "South Asian", "Hindi, Bangla, Urdu, Tamil, Telugu and more", TitleFilter(
            languages = setOf("Hindi", "Bangla", "Urdu", "Tamil", "Telugu", "Malayalam", "Kannada", "Marathi", "Punjabi"))),
        BrowseCollection("world-korean", "Korean", "K-drama and Korean film", TitleFilter(languages = setOf("Korean"))),
        BrowseCollection("world-anime", "Anime", "Japanese animation", TitleFilter(genre = "Animation", languages = setOf("Japanese"))),
        BrowseCollection("world-japanese", "Japanese", "Film and series in Japanese", TitleFilter(languages = setOf("Japanese"))),
        BrowseCollection("world-chinese", "Chinese", "Mandarin and Cantonese", TitleFilter(
            languages = setOf("Chinese", "Mandarin", "Cantonese"))),
        BrowseCollection("world-french", "French", "Film and series in French", TitleFilter(languages = setOf("French"))),
        BrowseCollection("world-spanish", "Spanish", "Spain and Latin America", TitleFilter(languages = setOf("Spanish"))),
        BrowseCollection("world-turkish", "Turkish", "Turkish drama and film", TitleFilter(languages = setOf("Turkish")))
    )

    fun featured(currentYear: Int) = listOf(
        BrowseCollection("pick-new", "New releases", "${currentYear - 1} and $currentYear",
            TitleFilter(years = YearRange("${currentYear - 1}–$currentYear", currentYear - 1, currentYear), sort = TitleSort.POPULAR)),
        BrowseCollection("pick-binge", "Weekend binge", "The best-known series", TitleFilter(isSeries = true)),
        BrowseCollection("pick-family", "Family night", "Something for everyone", TitleFilter(isSeries = false, genre = "Family")),
        BrowseCollection("pick-modern", "Modern classics", "1980 to 2005", TitleFilter(isSeries = false, years = YearRange("1980–2005", 1980, 2005))),
        BrowseCollection("pick-golden", "Golden age", "Film before 1960", TitleFilter(isSeries = false, years = YearRange("Before 1960", 0, 1959))),
        BrowseCollection("pick-crime", "Crime files", "Crime series", TitleFilter(isSeries = true, genre = "Crime"))
    )

    fun find(index: TitleIndex, key: String, currentYear: Int): BrowseCollection? =
        (worlds + featured(currentYear)).firstOrNull { it.key == key } ?: genres(index).firstOrNull { it.key == key }

    fun yearRanges(currentYear: Int): List<YearRange> = buildList {
        for (year in currentYear downTo currentYear - 2) add(YearRange("$year", year, year))
        for (decade in currentYear / 10 * 10 downTo 1960 step 10) add(YearRange("${decade}s", decade, decade + 9))
        add(YearRange("Before 1960", 0, 1959))
    }
}
