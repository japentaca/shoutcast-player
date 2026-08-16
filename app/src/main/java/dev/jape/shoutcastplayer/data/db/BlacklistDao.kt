package dev.jape.shoutcastplayer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlacklistDao {

    @Query("SELECT * FROM blacklisted_stations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlacklistedStation>>

    @Query("SELECT stationUuid FROM blacklisted_stations")
    fun observeUuids(): Flow<List<String>>

    @Query("SELECT * FROM blacklisted_stations WHERE stationUuid = :uuid")
    suspend fun getById(uuid: String): BlacklistedStation?

    @Query("SELECT EXISTS(SELECT 1 FROM blacklisted_stations WHERE stationUuid = :uuid)")
    suspend fun isBlacklisted(uuid: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(station: BlacklistedStation)

    @Query("DELETE FROM blacklisted_stations WHERE stationUuid = :uuid")
    suspend fun deleteById(uuid: String)
}
