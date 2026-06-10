package com.example.shoutcastplayer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteStation(
    @PrimaryKey val stationUuid: String,
    val name: String,
    val url: String,
    val urlRaw: String? = null,
    val homepage: String? = null,
    val favicon: String? = null,
    val tags: String? = null,
    val country: String? = null,
    val bitrate: Int = 0,
    val codec: String? = null,
    val language: String? = null,
    val state: String? = null,
    val lastCheckedOk: Boolean? = null
)
