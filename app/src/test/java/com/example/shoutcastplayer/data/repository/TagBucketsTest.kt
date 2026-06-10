package com.example.shoutcastplayer.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class TagBucketsTest {

    @Test
    fun `music keywords go to MUSIC bucket`() {
        assertEquals(Bucket.MUSIC, Tags.bucket("rock"))
        assertEquals(Bucket.MUSIC, Tags.bucket("Jazz"))
        assertEquals(Bucket.MUSIC, Tags.bucket("top 40 hits"))
        assertEquals(Bucket.MUSIC, Tags.bucket("musica latina"))
    }

    @Test
    fun `info keywords go to INFO bucket`() {
        assertEquals(Bucket.INFO, Tags.bucket("news"))
        assertEquals(Bucket.INFO, Tags.bucket("deportes"))
        assertEquals(Bucket.INFO, Tags.bucket("politica"))
        assertEquals(Bucket.INFO, Tags.bucket("clima"))
    }

    @Test
    fun `religion keywords go to RELIGION bucket`() {
        assertEquals(Bucket.RELIGION, Tags.bucket("christian"))
        assertEquals(Bucket.RELIGION, Tags.bucket("catolica"))
        assertEquals(Bucket.RELIGION, Tags.bucket("gospel worship"))
    }

    @Test
    fun `decade patterns go to DECADES bucket`() {
        assertEquals(Bucket.DECADES, Tags.bucket("80s"))
        assertEquals(Bucket.DECADES, Tags.bucket("1990s"))
        assertEquals(Bucket.DECADES, Tags.bucket("retro"))
        assertEquals(Bucket.DECADES, Tags.bucket("oldies"))
    }

    @Test
    fun `language or region keywords go to LANGUAGES bucket`() {
        assertEquals(Bucket.LANGUAGES, Tags.bucket("espanol"))
        assertEquals(Bucket.LANGUAGES, Tags.bucket("english"))
        assertEquals(Bucket.LANGUAGES, Tags.bucket("argentina"))
        assertEquals(Bucket.LANGUAGES, Tags.bucket("brasil"))
    }

    @Test
    fun `lifestyle keywords go to LIFESTYLE bucket`() {
        assertEquals(Bucket.LIFESTYLE, Tags.bucket("comedy"))
        assertEquals(Bucket.LIFESTYLE, Tags.bucket("kids"))
        assertEquals(Bucket.LIFESTYLE, Tags.bucket("educacion"))
    }

    @Test
    fun `unknown tag falls back to OTHER bucket`() {
        assertEquals(Bucket.OTHER, Tags.bucket("zzz-misc-xyz"))
    }

    @Test
    fun `case and accents are normalized`() {
        assertEquals(Bucket.MUSIC, Tags.bucket("ROCK"))
        assertEquals(Bucket.RELIGION, Tags.bucket("CATÓLICA"))
        assertEquals(Bucket.INFO, Tags.bucket("NOTICIAS"))
    }
}
