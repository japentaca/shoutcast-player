package dev.jape.shoutcastplayer.data.repository

import dev.jape.shoutcastplayer.data.api.RadioBrowserApi
import dev.jape.shoutcastplayer.data.db.BlacklistDao
import dev.jape.shoutcastplayer.data.db.BlacklistedStation
import dev.jape.shoutcastplayer.data.db.FavoriteStation
import dev.jape.shoutcastplayer.data.db.FavoritesDao
import dev.jape.shoutcastplayer.data.model.StationDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioRepositoryTest {

    private class FakeFavoritesDao : FavoritesDao {
        override fun getAllFavorites(): Flow<List<FavoriteStation>> = flowOf(emptyList())
        override suspend fun getFavoriteById(uuid: String): FavoriteStation? = null
        override fun observeFavoriteById(uuid: String): Flow<FavoriteStation?> = flowOf(null)
        override suspend fun insertFavorite(station: FavoriteStation) {}
        override suspend fun deleteFavorite(station: FavoriteStation) {}
        override suspend fun deleteFavoriteById(uuid: String) {}
    }

    private class FakeBlacklistDao : BlacklistDao {
        override fun observeAll(): Flow<List<BlacklistedStation>> = flowOf(emptyList())
        override fun observeUuids(): Flow<List<String>> = flowOf(emptyList())
        override suspend fun getById(uuid: String): BlacklistedStation? = null
        override suspend fun isBlacklisted(uuid: String): Boolean = false
        override suspend fun insert(station: BlacklistedStation) {}
        override suspend fun deleteById(uuid: String) {}
    }

    private var uuidCounter = 0

    private fun station(
        bitrate: Int = 128,
        lastCheckOk: Int = 1,
        url: String = "https://stream.example/$uuidCounter",
        urlResolved: String = ""
    ): StationDto {
        val current = uuidCounter++
        return StationDto(
            stationUuid = "u-$current",
            name = "S$current",
            url = url,
            urlResolved = urlResolved,
            homepage = "",
            favicon = "",
            tags = "",
            country = "",
            state = "",
            language = "",
            votes = 0,
            codec = "MP3",
            bitrate = bitrate,
            lastCheckOk = lastCheckOk
        )
    }

    private fun newRepo(): RadioRepository {
        val unusedApi: RadioBrowserApi = object : RadioBrowserApi {
            override suspend fun getTopStations(limit: Int, offset: Int, hideBroken: Boolean, isHttps: Boolean) = error("unused")
            override suspend fun getStationsByTag(tag: String, limit: Int, offset: Int, order: String, reverse: Boolean, hideBroken: Boolean, isHttps: Boolean) = error("unused")
            override suspend fun searchStations(name: String, limit: Int, offset: Int, order: String, reverse: Boolean, hideBroken: Boolean, isHttps: Boolean) = error("unused")
            override suspend fun getStationByUuid(uuid: String) = error("unused")
            override suspend fun getTags(order: String, reverse: Boolean, hideBroken: Boolean, limit: Int) = error("unused")
        }
        return RadioRepository(api = unusedApi, favoritesDao = FakeFavoritesDao(), blacklistDao = FakeBlacklistDao())
    }

    @Test
    fun `https, 128kbps, ok=1 is kept`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 128, lastCheckOk = 1, url = "https://x/y", urlResolved = ""))
        )
        assertEquals(1, out.size)
    }

    @Test
    fun `http only is dropped`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 128, lastCheckOk = 1, url = "http://x/y", urlResolved = ""))
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun `bitrate 32 is dropped`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 32, lastCheckOk = 1, url = "https://x/y", urlResolved = ""))
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun `lastCheckOk=0 is dropped`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 128, lastCheckOk = 0, url = "https://x/y", urlResolved = ""))
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun `missing url is dropped`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 128, lastCheckOk = 1, url = "", urlResolved = ""))
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun `urlResolved takes precedence and https case-insensitive is kept`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(bitrate = 128, lastCheckOk = 1, url = "http://fallback", urlResolved = "HTTPS://resolved"))
        )
        assertEquals(1, out.size)
    }

    @Test
    fun `blank uuid is dropped`() {
        val out = newRepo().filterPlayableStations(
            listOf(station(url = "https://x/y").copy(stationUuid = ""))
        )
        assertTrue(out.isEmpty())
    }
}
