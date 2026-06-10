package com.example.shoutcastplayer.data.repository

import android.util.Log
import com.example.shoutcastplayer.data.api.RadioBrowserApi
import com.example.shoutcastplayer.data.db.FavoriteStation
import com.example.shoutcastplayer.data.db.FavoritesDao
import com.example.shoutcastplayer.data.model.StationDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RadioRepository @Inject constructor(
    private val api: RadioBrowserApi,
    private val favoritesDao: FavoritesDao
) {

    private data class CachedTags(val tags: List<com.example.shoutcastplayer.data.model.TagDto>, val fetchedAt: Long)

    @Volatile
    private var tagsCache: CachedTags? = null

    private companion object {
        const val MIN_PLAYABLE_BITRATE_KBPS = 64
        const val TAGS_CACHE_TTL_MS = 60L * 60L * 1000L
    }

    internal fun filterPlayableStations(stations: List<StationDto>): List<StationDto> {
        return stations.filter { station ->
            val streamUrl = station.urlResolved.ifBlank { station.url }
            station.bitrate > MIN_PLAYABLE_BITRATE_KBPS &&
                station.lastCheckOk == 1 &&
                streamUrl.startsWith("https://", ignoreCase = true)
        }
    }

    suspend fun getTopStations(offset: Int = 0): Result<List<StationDto>> {
        return try {
            val stations = filterPlayableStations(api.getTopStations(offset = offset))
            Log.d("SHOUTCAST", "RadioRepository: Fetched ${stations.size} top stations offset=$offset (filtered)")
            Result.success(stations)
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "top stations cancelled")
            throw e
        } catch (e: Exception) {
            Log.e("SHOUTCAST", "RadioRepository: Error fetching top stations: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getStationByUuid(uuid: String): Result<StationDto?> {
        return try {
            val raw = api.getStationByUuid(uuid)
            val match = raw.firstOrNull { it.stationUuid == uuid }
            val playable = match?.let { station ->
                val streamUrl = station.urlResolved.ifBlank { station.url }
                if (station.bitrate > MIN_PLAYABLE_BITRATE_KBPS &&
                    station.lastCheckOk == 1 &&
                    streamUrl.startsWith("https://", ignoreCase = true)
                ) station else null
            }
            if (playable == null) {
                Log.w("SHOUTCAST", "RadioRepository: getStationByUuid uuid=$uuid not playable or not found")
            } else {
                Log.d("SHOUTCAST", "RadioRepository: getStationByUuid uuid=$uuid resolved=${playable.name}")
            }
            Result.success(playable)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SHOUTCAST", "RadioRepository: Error fetching station by uuid=$uuid: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getStationsByTag(tag: String, offset: Int = 0): Result<List<StationDto>> {
        return try {
            val stations = filterPlayableStations(api.getStationsByTag(tag = tag, offset = offset))
            Result.success(stations)
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "stations-by-tag cancelled")
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchStations(name: String, offset: Int = 0): Result<List<StationDto>> {
        return try {
            val stations = filterPlayableStations(api.searchStations(name = name, offset = offset))
            Result.success(stations)
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "search cancelled")
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTags(): Result<List<com.example.shoutcastplayer.data.model.TagDto>> {
        val cached = tagsCache
        if (cached != null && System.currentTimeMillis() - cached.fetchedAt < TAGS_CACHE_TTL_MS) {
            Log.d("SHOUTCAST", "RadioRepository: Returning ${cached.tags.size} cached tags")
            return Result.success(cached.tags)
        }
        return try {
            val tags = api.getTags()
            tagsCache = CachedTags(tags, System.currentTimeMillis())
            Log.d("SHOUTCAST", "RadioRepository: Fetched ${tags.size} tags (cache miss)")
            Result.success(tags)
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "tags cancelled")
            throw e
        } catch (e: Exception) {
            Log.e("SHOUTCAST", "RadioRepository: Error fetching tags: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun getAllFavorites(): Flow<List<FavoriteStation>> = favoritesDao.getAllFavorites()

    suspend fun getFavorite(uuid: String): FavoriteStation? = favoritesDao.getFavoriteById(uuid)

    suspend fun isFavorite(stationUuid: String): Boolean {
        return favoritesDao.getFavoriteById(stationUuid) != null
    }

    suspend fun addFavorite(station: StationDto) {
        val favorite = FavoriteStation(
            stationUuid = station.stationUuid,
            name = station.name,
            url = station.urlResolved,
            urlRaw = station.url,
            homepage = station.homepage,
            favicon = station.favicon,
            tags = station.tags,
            country = station.country,
            bitrate = station.bitrate,
            codec = station.codec,
            language = station.language,
            state = station.state,
            lastCheckedOk = station.lastCheckOk == 1
        )
        favoritesDao.insertFavorite(favorite)
    }

    suspend fun removeFavorite(stationUuid: String) {
        favoritesDao.deleteFavoriteById(stationUuid)
    }
}
