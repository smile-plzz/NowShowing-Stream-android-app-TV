package com.nowshowing.tv.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.db.RecentItem
import com.nowshowing.tv.data.model.OmdbTitleDetail
import com.nowshowing.tv.data.repository.GenreRowSeed
import com.nowshowing.tv.data.repository.MediaRepository
import com.nowshowing.tv.data.repository.MetadataHealth
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class GenreRowState(val seed: GenreRowSeed, val items: List<OmdbTitleDetail>)

data class HomeUiState(
    val isLoading: Boolean = true,
    val heroTitle: OmdbTitleDetail? = null,
    val continueWatching: List<ContinueItem> = emptyList(),
    val recentlyOpened: List<RecentItem> = emptyList(),
    val trending: List<OmdbTitleDetail> = emptyList(),
    val genreRows: List<GenreRowState> = MediaRepository.GENRE_ROWS.take(3).map { GenreRowState(it, emptyList()) },
    val popularMovies: List<OmdbTitleDetail> = emptyList(),
    val popularTv: List<OmdbTitleDetail> = emptyList(),
    val message: String? = null,
    val hiddenShelves: Set<String> = emptySet(),
    val shelfOrder: List<String> = emptyList()
)

/** Starts every shelf load at once and returns when all finish; total time is about the slowest shelf, not the sum. */
internal suspend fun runShelvesConcurrently(vararg shelves: suspend () -> Unit) = coroutineScope {
    shelves.forEach { shelf -> launch { shelf() } }
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)
    private val shelfPrefs = HomeShelfPrefs(application)
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var historyRefreshJob: Job? = null

    init {
        viewModelScope.launch { MetadataHealth.failure.collect { failure ->
            _uiState.update { it.copy(message = failure?.message) }
        } }
        loadHomeData()
    }

    fun retryMetadata() { MetadataHealth.retry(); loadHomeData() }

    fun refreshHistory() {
        historyRefreshJob?.cancel()
        historyRefreshJob = viewModelScope.launch {
            val recent = repository.getRecentlyOpened()
            val native = repository.getContinueWatching()
            _uiState.update { it.copy(recentlyOpened = recent, continueWatching = native) }
            syncShelfPrefs()
        }
    }

    /** Applies Settings > Home shelves. Newly shown shelves that never loaded trigger a load. */
    private fun syncShelfPrefs() {
        val hidden = shelfPrefs.hidden()
        val s = _uiState.value
        val needsLoad = !s.isLoading && loadJob?.isActive != true && (
            (HomeShelves.TRENDING !in hidden && s.trending.isEmpty()) ||
            (HomeShelves.POP_MOVIES !in hidden && s.popularMovies.isEmpty()) ||
            (HomeShelves.POP_TV !in hidden && s.popularTv.isEmpty()) ||
            s.genreRows.any { it.seed.id !in hidden && it.items.isEmpty() })
        val order = shelfPrefs.order()
        if (hidden != s.hiddenShelves || order != s.shelfOrder) _uiState.update { it.copy(hiddenShelves = hidden, shelfOrder = order) }
        if (needsLoad) loadHomeData()
    }

    fun removeRecent(imdbId: String) {
        viewModelScope.launch { repository.removeRecentlyOpened(imdbId); refreshHistory() }
    }

    fun markWatched(item: RecentItem) {
        viewModelScope.launch { repository.setRecentlyWatched(item.imdbID, !item.watched); refreshHistory() }
    }

    fun removeContinue(imdbId: String) {
        viewModelScope.launch { repository.removeFromContinueWatching(imdbId); refreshHistory() }
    }

    fun loadHomeData() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = null) }
            refreshHistory()
            try {
            // Each shelf publishes independently. Network concurrency is bounded in the repository.
            // Order = start priority; the repository limiter bounds real network concurrency.
            val hidden = shelfPrefs.hidden()
            _uiState.update { it.copy(hiddenShelves = hidden, shelfOrder = shelfPrefs.order()) }
            runShelvesConcurrently(
                {
                    if (HomeShelves.TRENDING in hidden) return@runShelvesConcurrently
                    repository.lookupTitlesProgressively(repository.catalogSeeds("featured", MediaRepository.TRENDING_SEED)) { titles ->
                        _uiState.update { it.copy(trending = titles.ifEmpty { it.trending }, heroTitle = titles.firstOrNull() ?: it.heroTitle) }
                    }
                },
                *MediaRepository.GENRE_ROWS.take(3).map { seed ->
                    suspend shelf@{
                        if (seed.id in hidden) return@shelf
                        repository.lookupTitlesProgressively(repository.catalogSeeds(seed.id, seed.seed)) { titles ->
                            _uiState.update { s ->
                                s.copy(genreRows = s.genreRows.map { if (it.seed.id == seed.id) GenreRowState(seed, titles.ifEmpty { it.items }) else it })
                            }
                        }
                        Unit
                    }
                }.toTypedArray(),
                {
                    if (HomeShelves.POP_MOVIES in hidden) return@runShelvesConcurrently
                    repository.lookupTitlesProgressively(repository.catalogSeeds("movies", MediaRepository.POPULAR_MOVIES).take(8), "movie") { titles ->
                        _uiState.update { it.copy(popularMovies = titles.ifEmpty { it.popularMovies }) }
                    }
                },
                {
                    if (HomeShelves.POP_TV in hidden) return@runShelvesConcurrently
                    repository.lookupTitlesProgressively(repository.catalogSeeds("series", MediaRepository.POPULAR_TV).take(8), "series") { titles ->
                        _uiState.update { it.copy(popularTv = titles.ifEmpty { it.popularTv }) }
                    }
                }
            )
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
            } catch (e: Exception) {
                com.nowshowing.tv.diagnostics.CrashDiagnostics.record(getApplication(), "Home loading failed", e)
                _uiState.update { it.copy(isLoading = false, message = "Could not load titles. Please retry.") }
                return@launch
            }
            _uiState.update {
                val hasTitles = it.trending.isNotEmpty() || it.genreRows.any { row -> row.items.isNotEmpty() } ||
                    it.popularMovies.isNotEmpty() || it.popularTv.isNotEmpty()
                it.copy(isLoading = false, message = (MetadataHealth.failure.value?.message ?: if (hasTitles) null else "Could not load titles. Check your connection and try again.")?.let { message ->
                    if (MetadataHealth.usedStaleCache) "$message Showing expired cached metadata (up to 30 days after expiry)." else message
                })
            }
        }
    }
}
