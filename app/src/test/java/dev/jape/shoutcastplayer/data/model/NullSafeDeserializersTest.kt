package dev.jape.shoutcastplayer.data.model

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NullSafeDeserializersTest {

    private val gson = GsonBuilder()
        .registerTypeAdapter(StationDto::class.java, StationDtoDeserializer())
        .registerTypeAdapter(TagDto::class.java, TagDtoDeserializer())
        .create()

    @Test
    fun `null and missing station fields become empty strings, not nulls`() {
        val json = """[{"stationuuid":"u1","name":null,"url":"https://a","tags":null,"bitrate":null}]"""
        val list: List<StationDto> = gson.fromJson(json, object : TypeToken<List<StationDto>>() {}.type)
        val s = list.single()
        assertEquals("u1", s.stationUuid)
        assertEquals("", s.name)
        assertEquals("", s.tags)
        assertEquals("", s.favicon)        // missing key
        assertEquals("", s.urlResolved)    // missing key
        assertEquals(0, s.bitrate)
        assertEquals(1, s.lastCheckOk)     // default honoured when missing
        assertNull(s.countrycode)
    }

    @Test
    fun `null tag name becomes empty string`() {
        val list: List<TagDto> = gson.fromJson("""[{"name":null,"stationcount":5}]""", object : TypeToken<List<TagDto>>() {}.type)
        assertEquals("", list.single().name)
        assertEquals(5, list.single().stationCount)
    }
}
