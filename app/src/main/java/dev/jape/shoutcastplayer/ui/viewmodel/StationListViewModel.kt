package dev.jape.shoutcastplayer.ui.viewmodel

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.data.model.TagDto
import dev.jape.shoutcastplayer.data.repository.RadioRepository
import dev.jape.shoutcastplayer.data.repository.StationPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class ListSource {
    data object Top : ListSource()
    data class Search(val query: String) : ListSource()
    data class Tag(val name: String) : ListSource()
}

@OptIn(FlowPreview::class)
@HiltViewModel
class StationListViewModel @Inject constructor(
    private val repository: RadioRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _stations = MutableStateFlow<List<StationDto>>(emptyList())
    val stations: StateFlow<List<StationDto>> = _stations.asStateFlow()

    private val _homeLoadState = MutableStateFlow<LoadState<List<StationDto>>>(LoadState.Loading)
    val homeLoadState: StateFlow<LoadState<List<StationDto>>> = _homeLoadState.asStateFlow()

    private val _tags = MutableStateFlow<List<TagDto>>(emptyList())
    val tags: StateFlow<List<TagDto>> = _tags.asStateFlow()

    private val _tagsLoadState = MutableStateFlow<LoadState<List<TagDto>>>(LoadState.Loading)
    val tagsLoadState: StateFlow<LoadState<List<TagDto>>> = _tagsLoadState.asStateFlow()

    private val _searchQuery = MutableStateFlow(savedStateHandle.get<String>(KEY_SEARCH_QUERY).orEmpty())
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _currentSource = MutableStateFlow<ListSource>(restoreSourceFromHandle())
    val currentSource: StateFlow<ListSource> = _currentSource.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasMore = MutableStateFlow(true)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    /** Offset in the API's *unfiltered* result set; advanced by StationPage.rawCount. */
    private var currentOffset: Int = 0

    private var lastQuery: String = when (val src = _currentSource.value) {
        is ListSource.Search -> src.query
        else -> ""
    }
    private var lastTag: String = when (val src = _currentSource.value) {
        is ListSource.Tag -> src.name
        else -> ""
    }

    init {
        when (val src = _currentSource.value) {
            is ListSource.Search -> executeSearch(src.query, persist = false)
            is ListSource.Tag -> loadTagInternal(src.name, persist = false)
            ListSource.Top -> loadTopStations(persist = false)
        }
        searchJob = viewModelScope.launch {
            _searchQuery
                .drop(1) // initial value is already handled by the load above
                .debounce(400)
                .distinctUntilChanged()
                .filter { it.isEmpty() || it.length >= 2 }
                .collectLatest { query ->
                    if (query.isEmpty()) {
                        loadTopStations()
                    } else {
                        executeSearch(query)
                    }
                }
        }
    }

    fun loadTopStations() {
        loadTopStations(persist = true)
    }

    private fun loadTopStations(persist: Boolean) {
        Log.d("SHOUTCAST", "loadTopStations called")
        resetPagination()
        _currentSource.value = ListSource.Top
        lastQuery = ""
        lastTag = ""
        if (persist) {
            savedStateHandle[KEY_SEARCH_QUERY] = ""
            savedStateHandle[KEY_LAST_TAG] = ""
            savedStateHandle[KEY_SOURCE_KIND] = SOURCE_TOP
        }
        loadFirstPage("loadTopStations") { offset -> repository.getTopStations(offset = offset) }
    }

    fun loadTags() {
        _tagsLoadState.value = LoadState.Loading
        viewModelScope.launch {
            repository.getTags()
                .onSuccess {
                    _tags.value = it
                    _tagsLoadState.value = if (it.isEmpty()) LoadState.Empty else LoadState.Content(it)
                }
                .onFailure {
                    Log.e("SHOUTCAST", "loadTags failed", it)
                    _tags.value = emptyList()
                    _tagsLoadState.value = LoadState.Error(it.message.orEmpty())
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        savedStateHandle[KEY_SEARCH_QUERY] = query
    }

    fun searchStations(query: String) {
        executeSearch(query)
    }

    fun getStationsByTag(tag: String) {
        loadTagInternal(tag, persist = true)
    }

    private fun loadTagInternal(tag: String, persist: Boolean) {
        resetPagination()
        _currentSource.value = ListSource.Tag(tag)
        lastQuery = ""
        lastTag = tag
        if (persist) {
            savedStateHandle[KEY_SEARCH_QUERY] = ""
            savedStateHandle[KEY_LAST_TAG] = tag
            savedStateHandle[KEY_SOURCE_KIND] = SOURCE_TAG
            _searchQuery.value = ""
        }
        loadFirstPage("getStationsByTag") { offset -> repository.getStationsByTag(tag = tag, offset = offset) }
    }

    fun clearFilter() {
        _searchQuery.value = ""
        savedStateHandle[KEY_SEARCH_QUERY] = ""
        savedStateHandle[KEY_LAST_TAG] = ""
        savedStateHandle[KEY_SOURCE_KIND] = SOURCE_TOP
        loadTopStations(persist = false)
    }

    fun retry() {
        when (val src = _currentSource.value) {
            ListSource.Top -> loadTopStations(persist = false)
            is ListSource.Search -> if (src.query.isNotBlank()) {
                executeSearch(src.query, persist = false)
            } else {
                loadTopStations(persist = false)
            }
            is ListSource.Tag -> if (src.name.isNotBlank()) {
                loadTagInternal(src.name, persist = false)
            } else {
                loadTopStations(persist = false)
            }
        }
    }

    fun retryTags() {
        loadTags()
    }

    private fun executeSearch(query: String) {
        executeSearch(query, persist = true)
    }

    private fun executeSearch(query: String, persist: Boolean) {
        Log.d("SHOUTCAST", "executeSearch query='$query'")
        resetPagination()
        _currentSource.value = ListSource.Search(query)
        lastQuery = query
        lastTag = ""
        if (persist) {
            savedStateHandle[KEY_SEARCH_QUERY] = query
            savedStateHandle[KEY_LAST_TAG] = ""
            savedStateHandle[KEY_SOURCE_KIND] = SOURCE_SEARCH
        }
        loadFirstPage("searchStations") { offset -> repository.searchStations(name = query, offset = offset) }
    }

    fun loadMore() {
        if (_isLoadingMore.value || !_hasMore.value) return
        if (_homeLoadState.value !is LoadState.Content) return
        val src = _currentSource.value
        val nextOffset = currentOffset
        Log.d("SHOUTCAST", "loadMore: source=$src offset=$nextOffset")
        _isLoadingMore.value = true
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            val result = when (src) {
                ListSource.Top -> repository.getTopStations(offset = nextOffset)
                is ListSource.Search -> repository.searchStations(name = src.query, offset = nextOffset)
                is ListSource.Tag -> repository.getStationsByTag(tag = src.name, offset = nextOffset)
            }
            result
                .onSuccess { applyPage(it, replace = false) }
                .onFailure {
                    Log.e("SHOUTCAST", "loadMore failed", it)
                }
            _isLoadingMore.value = false
        }
    }

    /**
     * Loads the first page of a new source, cancelling any in-flight load so a slow response
     * for an older query can't overwrite the current one. If every station of a page is
     * filtered out but the API has more, it keeps fetching (bounded) instead of showing
     * "empty" while results actually exist.
     */
    private fun loadFirstPage(label: String, fetch: suspend (offset: Int) -> Result<StationPage>) {
        _homeLoadState.value = LoadState.Loading
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            var attempts = 0
            var replace = true
            while (true) {
                val result = fetch(currentOffset)
                val page = result.getOrElse {
                    Log.e("SHOUTCAST", "$label failed", it)
                    _stations.value = emptyList()
                    _hasMore.value = false
                    _homeLoadState.value = LoadState.Error(it.message.orEmpty())
                    return@launch
                }
                applyPage(page, replace = replace)
                replace = false
                attempts++
                Log.d("SHOUTCAST", "$label page: raw=${page.rawCount} kept=${page.stations.size} total=${_stations.value.size}")
                if (_stations.value.isNotEmpty() || page.endReached || attempts >= MAX_EMPTY_PAGE_FETCHES) break
            }
        }
    }

    private fun resetPagination() {
        loadJob?.cancel()
        loadJob = null
        currentOffset = 0
        _hasMore.value = true
        _isLoadingMore.value = false
        loadMoreJob?.cancel()
        loadMoreJob = null
    }

    private fun applyPage(page: StationPage, replace: Boolean) {
        val merged = if (replace) page.stations else _stations.value + page.stations
        val updated = merged.distinctBy { it.stationUuid }
        currentOffset += page.rawCount
        _hasMore.value = !page.endReached
        _stations.value = updated
        _homeLoadState.value = if (updated.isEmpty()) LoadState.Empty else LoadState.Content(updated)
    }

    private fun restoreSourceFromHandle(): ListSource {
        val kind = savedStateHandle.get<String>(KEY_SOURCE_KIND) ?: SOURCE_TOP
        val lastTag = savedStateHandle.get<String>(KEY_LAST_TAG).orEmpty()
        val lastQuery = savedStateHandle.get<String>(KEY_SEARCH_QUERY).orEmpty()
        return when (kind) {
            SOURCE_TAG -> if (lastTag.isNotBlank()) ListSource.Tag(lastTag) else ListSource.Top
            SOURCE_SEARCH -> if (lastQuery.isNotBlank()) ListSource.Search(lastQuery) else ListSource.Top
            else -> ListSource.Top
        }
    }

    private companion object {
        const val KEY_SEARCH_QUERY = "search_query"
        const val KEY_LAST_TAG = "last_tag"
        const val KEY_SOURCE_KIND = "source_kind"
        const val SOURCE_TOP = "top"
        const val SOURCE_SEARCH = "search"
        const val SOURCE_TAG = "tag"
        const val MAX_EMPTY_PAGE_FETCHES = 3
    }
}
