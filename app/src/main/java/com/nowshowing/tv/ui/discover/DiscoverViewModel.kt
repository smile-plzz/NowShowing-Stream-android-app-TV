package com.nowshowing.tv.ui.discover

import android.app.Application
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nowshowing.tv.data.catalog.BrowseCollection
import com.nowshowing.tv.data.catalog.BrowseCollections
import com.nowshowing.tv.data.catalog.IndexedTitle
import com.nowshowing.tv.data.catalog.TitleFilter
import com.nowshowing.tv.data.catalog.TitleIndex
import com.nowshowing.tv.data.model.OmdbTitleDetail
import com.nowshowing.tv.data.repository.MediaRepository
import com.nowshowing.tv.diagnostics.CrashDiagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class DiscoverUiState(
    val index: TitleIndex? = null,
    val genres: List<BrowseCollection> = emptyList(),
    val failed: Boolean = false,
    val collection: BrowseCollection? = null,
    val filter: TitleFilter = TitleFilter(),
    val titles: List<IndexedTitle> = emptyList()
)

class DiscoverViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: MediaRepository = MediaRepository(application),
    val currentYear: Int = Calendar.getInstance().get(Calendar.YEAR)
) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(DiscoverUiState())
    val state = _state.asStateFlow()
    private var filterJob: Job? = null

    /** OMDb details for cards that have been on screen. */
    val details = mutableStateMapOf<String, OmdbTitleDetail>()

    init { load() }

    fun load() {
        viewModelScope.launch {
            try {
                val index = TitleIndex.load(getApplication())
                val genres = withContext(Dispatchers.Default) { BrowseCollections.genres(index) }
                _state.update { it.copy(index = index, genres = genres, failed = false) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                CrashDiagnostics.record(getApplication(), "Title index could not be read", e)
                _state.update { it.copy(failed = true) }
            }
        }
    }

    /** Keeps the viewer's own filters when the same collection is shown again after Back. */
    fun open(key: String) {
        val current = _state.value
        val index = current.index ?: return
        if (current.collection?.key == key) return
        val collection = BrowseCollections.find(index, key, currentYear) ?: return
        show(collection, collection.filter)
    }

    fun apply(filter: TitleFilter) = show(_state.value.collection, filter)

    /** Publishes the collection together with its titles, so an empty result is never shown in between. */
    private fun show(collection: BrowseCollection?, filter: TitleFilter) {
        val index = _state.value.index ?: return
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            val titles = withContext(Dispatchers.Default) { index.query(filter) }
            _state.update { it.copy(collection = collection, filter = filter, titles = titles) }
        }
    }

    fun resetFilters() { _state.value.collection?.let { apply(it.filter) } }

    /** Called while a card is on screen; cancelled when it scrolls away, so fast scrolling costs no requests. */
    suspend fun loadDetail(imdbId: String) {
        if (imdbId in details) return
        repository.getDetails(imdbId)?.let { details[imdbId] = it }
    }
}
