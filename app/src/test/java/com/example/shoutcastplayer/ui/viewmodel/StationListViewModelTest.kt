package com.example.shoutcastplayer.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.shoutcastplayer.data.api.RadioBrowserApi
import com.example.shoutcastplayer.data.db.FavoriteStation
import com.example.shoutcastplayer.data.db.FavoritesDao
import com.example.shoutcastplayer.data.model.StationDto
import com.example.shoutcastplayer.data.model.TagDto
import com.example.shoutcastplayer.data.repository.RadioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StationListViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeFavoritesDao : FavoritesDao {
        override fun getAllFavorites(): Flow<List<FavoriteStation>> = flowOf(emptyList())
        override suspend fun getFavoriteById(uuid: String): FavoriteStation? = null
        override fun observeFavoriteById(uuid: String): Flow<FavoriteStation?> = flowOf(null)
        override suspend fun insertFavorite(station: FavoriteStation) {}
        override suspend fun deleteFavorite(station: FavoriteStation) {}
        override suspend fun deleteFavoriteById(uuid: String) {}
    }

    private class FakeApi(
        val top: List<StationDto> = emptyList(),
        val search: Map<String, List<StationDto>> = emptyMap(),
        val byTag: Map<String, List<StationDto>> = emptyMap(),
        val tags: List<TagDto> = emptyList(),
        val failSearch: String? = null
    ) : RadioBrowserApi {
        override suspend fun getTopStations(
            limit: Int,
            offset: Int,
            hideBroken: Boolean,
            isHttps: Boolean
        ): List<StationDto> = top

        override suspend fun getStationsByTag(
            tag: String,
            limit: Int,
            offset: Int,
            order: String,
            reverse: Boolean,
            hideBroken: Boolean,
            isHttps: Boolean
        ): List<StationDto> = byTag[tag].orEmpty()

        override suspend fun searchStations(
            name: String,
            limit: Int,
            offset: Int,
            order: String,
            reverse: Boolean,
            hideBroken: Boolean,
            isHttps: Boolean
        ): List<StationDto> {
            failSearch?.let { throw RuntimeException(it) }
            return search[name].orEmpty()
        }

        override suspend fun getStationByUuid(uuid: String): List<StationDto> = emptyList()
        override suspend fun getTags(
            order: String,
            reverse: Boolean,
            hideBroken: Boolean,
            limit: Int
        ): List<TagDto> = tags
    }

    private fun station(uuid: String) = StationDto(
        stationUuid = uuid,
        name = "S-$uuid",
        url = "https://x/$uuid",
        urlResolved = "https://x/$uuid",
        homepage = "",
        favicon = "",
        tags = "",
        country = "",
        state = "",
        language = "",
        votes = 0,
        codec = "MP3",
        bitrate = 128,
        lastCheckOk = 1
    )

    private fun tag(name: String, count: Int = 0) = TagDto(name = name, stationCount = count)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init loads top stations and transitions Loading to Content`() = runTest(dispatcher) {
        val api = FakeApi(top = listOf(station("a"), station("b")))
        val vm = StationListViewModel(
            repository = RadioRepository(api, FakeFavoritesDao()),
            savedStateHandle = SavedStateHandle()
        )

        vm.homeLoadState.test {
            assertEquals(LoadState.Loading, awaitItem())
            advanceUntilIdle()
            val content = awaitItem()
            assertTrue("expected Content, got $content", content is LoadState.Content)
            assertEquals(2, (content as LoadState.Content).data.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `searchStations debounces and transitions Loading to Content`() = runTest(dispatcher) {
        val api = FakeApi(search = mapOf("rock" to listOf(station("r1"), station("r2"))))
        val vm = StationListViewModel(
            repository = RadioRepository(api, FakeFavoritesDao()),
            savedStateHandle = SavedStateHandle()
        )
        advanceUntilIdle()

        vm.onSearchQueryChanged("r")
        vm.onSearchQueryChanged("ro")
        vm.onSearchQueryChanged("roc")
        vm.onSearchQueryChanged("rock")

        advanceTimeBy(500)
        advanceUntilIdle()

        assertEquals(ListSource.Search("rock"), vm.currentSource.value)
        val state = vm.homeLoadState.value
        assertTrue("expected Content, got $state", state is LoadState.Content)
        assertEquals(2, (state as LoadState.Content).data.size)
    }

    @Test
    fun `searchStations failure transitions Loading to Error`() = runTest(dispatcher) {
        val api = FakeApi(failSearch = "boom")
        val vm = StationListViewModel(
            repository = RadioRepository(api, FakeFavoritesDao()),
            savedStateHandle = SavedStateHandle()
        )
        advanceUntilIdle()

        vm.onSearchQueryChanged("rock")
        advanceUntilIdle()

        val state = vm.homeLoadState.value
        assertTrue("expected Error, got $state", state is LoadState.Error)
        assertEquals("boom", (state as LoadState.Error).message)
    }

    @Test
    fun `loadTags transitions Loading to Content`() = runTest(dispatcher) {
        val api = FakeApi(tags = listOf(tag("rock"), tag("jazz")))
        val vm = StationListViewModel(
            repository = RadioRepository(api, FakeFavoritesDao()),
            savedStateHandle = SavedStateHandle()
        )
        advanceUntilIdle()

        vm.loadTags()
        advanceUntilIdle()

        val state = vm.tagsLoadState.value
        assertTrue("expected Content, got $state", state is LoadState.Content)
        assertEquals(2, (state as LoadState.Content).data.size)
    }
}
