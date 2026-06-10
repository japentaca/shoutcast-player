package com.example.shoutcastplayer.data.model

import com.google.gson.annotations.SerializedName

data class StationDto(
    @SerializedName("stationuuid") val stationUuid: String,
    @SerializedName("name") val name: String,
    @SerializedName("url") val url: String,
    @SerializedName("url_resolved") val urlResolved: String,
    @SerializedName("homepage") val homepage: String,
    @SerializedName("favicon") val favicon: String,
    @SerializedName("tags") val tags: String,
    @SerializedName("country") val country: String,
    @SerializedName("countrycode") val countrycode: String? = null,
    @SerializedName("state") val state: String,
    @SerializedName("language") val language: String,
    @SerializedName("votes") val votes: Int,
    @SerializedName("codec") val codec: String,
    @SerializedName("bitrate") val bitrate: Int,
    @SerializedName("lastcheckok") val lastCheckOk: Int = 1
)
