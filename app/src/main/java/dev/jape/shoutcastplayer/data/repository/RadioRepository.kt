package dev.jape.shoutcastplayer.data.repository

import android.util.Log
import dev.jape.shoutcastplayer.data.api.RadioBrowserApi
import dev.jape.shoutcastplayer.data.db.BlacklistDao
import dev.jape.shoutcastplayer.data.db.BlacklistedStation
import dev.jape.shoutcastplayer.data.db.FavoriteStation
import dev.jape.shoutcastplayer.data.db.FavoritesDao
import dev.jape.shoutcastplayer.data.model.StationDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One page of stations. [rawCount] is how many items the API returned *before* filtering,
 * which is what the next offset must advance by; [endReached] is true when the API returned
 * less than a full page.
 */
data class StationPage(
    val stations: List<StationDto>,
    val rawCount: Int,
    val endReached: Boolean
)

@Singleton
class RadioRepository @Inject constructor(
    private val api: RadioBrowserApi,
    private val favoritesDao: FavoritesDao,
    private val blacklistDao: BlacklistDao
) {

    private data class CachedTags(val tags: List<dev.jape.shoutcastplayer.data.model.TagDto>, val fetchedAt: Long)

    @Volatile
    private var tagsCache: CachedTags? = null

    private companion object {
        const val MIN_PLAYABLE_BITRATE_KBPS = 64
        const val PAGE_SIZE = 50
        const val TAGS_CACHE_TTL_MS = 60L * 60L * 1000L
    }

    internal fun filterPlayableStations(
        stations: List<StationDto>,
        blacklistedUuids: Set<String> = emptySet()
    ): List<StationDto> {
        return stations.filter { station ->
            if (station.stationUuid.isBlank()) return@filter false
            val streamUrl = station.urlResolved.ifBlank { station.url }
            station.stationUuid !in blacklistedUuids &&
                station.bitrate > MIN_PLAYABLE_BITRATE_KBPS &&
                station.lastCheckOk == 1 &&
                streamUrl.startsWith("https://", ignoreCase = true)
        }
    }

    private suspend fun toPage(raw: List<StationDto>): StationPage {
        val blacklisted = currentBlacklist()
        return StationPage(
            stations = filterPlayableStations(raw, blacklisted),
            rawCount = raw.size,
            endReached = raw.size < PAGE_SIZE
        )
    }

    private suspend fun currentBlacklist(): Set<String> =
        blacklistDao.observeUuids().first().toSet()

    suspend fun getTopStations(offset: Int = 0): Result<StationPage> {
        return try {
            val page = toPage(api.getTopStations(limit = PAGE_SIZE, offset = offset))
            Log.d("SHOUTCAST", "RadioRepository: Fetched top stations offset=$offset raw=${page.rawCount} kept=${page.stations.size}")
            Result.success(page)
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
            val blacklisted = currentBlacklist()
            if (uuid in blacklisted) {
                Log.w("SHOUTCAST", "RadioRepository: getStationByUuid uuid=$uuid is blacklisted, skipping")
                return Result.success(null)
            }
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

    suspend fun getStationsByTag(tag: String, offset: Int = 0): Result<StationPage> {
        return try {
            Result.success(toPage(api.getStationsByTag(tag = tag, limit = PAGE_SIZE, offset = offset)))
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "stations-by-tag cancelled")
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchStations(name: String, offset: Int = 0): Result<StationPage> {
        return try {
            Result.success(toPage(api.searchStations(name = name, limit = PAGE_SIZE, offset = offset)))
        } catch (e: CancellationException) {
            Log.i("SHOUTCAST", "search cancelled")
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTags(): Result<List<dev.jape.shoutcastplayer.data.model.TagDto>> {
        val cached = tagsCache
        if (cached != null && System.currentTimeMillis() - cached.fetchedAt < TAGS_CACHE_TTL_MS) {
            Log.d("SHOUTCAST", "RadioRepository: Returning ${cached.tags.size} cached tags")
            return Result.success(cached.tags)
        }
        return try {
            val tags = api.getTags().filter { it.name.isNotBlank() }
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

    fun observeBlacklistedUuids(): Flow<Set<String>> =
        blacklistDao.observeUuids().map { it.toSet() }

    fun observeAllBlacklisted(): Flow<List<BlacklistedStation>> = blacklistDao.observeAll()

    suspend fun isBlacklisted(stationUuid: String): Boolean = blacklistDao.isBlacklisted(stationUuid)

    suspend fun getBlacklistedById(stationUuid: String): BlacklistedStation? = blacklistDao.getById(stationUuid)

    suspend fun addToBlacklist(station: StationDto, errorCode: String? = null) {
        val streamUrl = station.urlResolved.ifBlank { station.url }
        val entry = BlacklistedStation(
            stationUuid = station.stationUuid,
            name = station.name,
            urlResolved = streamUrl,
            lastErrorCode = errorCode
        )
        blacklistDao.insert(entry)
        Log.d("SHOUTCAST", "RadioRepository: Added to blacklist uuid=${station.stationUuid} name=${station.name} errorCode=$errorCode")
    }

    suspend fun removeFromBlacklist(stationUuid: String) {
        blacklistDao.deleteById(stationUuid)
        Log.d("SHOUTCAST", "RadioRepository: Removed from blacklist uuid=$stationUuid")
    }
}
