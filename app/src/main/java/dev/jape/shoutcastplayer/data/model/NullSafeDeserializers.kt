package dev.jape.shoutcastplayer.data.model

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.lang.reflect.Type

/*
 * Gson ignores Kotlin nullability: a JSON `null` (or a missing key) ends up as `null` inside a
 * non-null `String` field, which later crashes with an NPE far away from the parsing code
 * (e.g. `Text(text = station.tags)` while rendering a list). It also skips constructor defaults.
 *
 * These deserializers read every field defensively so the DTOs always honour their declared
 * types. Entries without an id/name come out blank and are dropped by the repository.
 */

private fun JsonObject.str(key: String): String {
    val e = get(key) ?: return ""
    return if (e.isJsonNull || !e.isJsonPrimitive) "" else e.asString
}

private fun JsonObject.strOrNull(key: String): String? {
    val e = get(key) ?: return null
    return if (e.isJsonNull || !e.isJsonPrimitive) null else e.asString
}

private fun JsonObject.int(key: String, default: Int): Int {
    val e = get(key) ?: return default
    if (e.isJsonNull || !e.isJsonPrimitive) return default
    return runCatching { e.asInt }.getOrDefault(default)
}

class StationDtoDeserializer : JsonDeserializer<StationDto> {
    override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): StationDto {
        val o = if (json.isJsonObject) json.asJsonObject else JsonObject()
        return StationDto(
            stationUuid = o.str("stationuuid"),
            name = o.str("name"),
            url = o.str("url"),
            urlResolved = o.str("url_resolved"),
            homepage = o.str("homepage"),
            favicon = o.str("favicon"),
            tags = o.str("tags"),
            country = o.str("country"),
            countrycode = o.strOrNull("countrycode"),
            state = o.str("state"),
            language = o.str("language"),
            votes = o.int("votes", 0),
            codec = o.str("codec"),
            bitrate = o.int("bitrate", 0),
            lastCheckOk = o.int("lastcheckok", 1)
        )
    }
}

class TagDtoDeserializer : JsonDeserializer<TagDto> {
    override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): TagDto {
        val o = if (json.isJsonObject) json.asJsonObject else JsonObject()
        return TagDto(
            name = o.str("name"),
            stationCount = o.int("stationcount", 0)
        )
    }
}
