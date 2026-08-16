package dev.jape.shoutcastplayer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blacklisted_stations")
data class BlacklistedStation(
    @PrimaryKey val stationUuid: String,
    val name: String,
    val urlResolved: String,
    val lastErrorCode: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
