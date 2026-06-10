package com.example.shoutcastplayer.data.repository

import java.text.Normalizer

enum class Bucket { MUSIC, INFO, RELIGION, DECADES, LANGUAGES, LIFESTYLE, OTHER }

object Tags {

    private val decadeTagRegex = Regex("\\b(?:\\d{2}s|\\d{4}s?)\\b")

    private val musicKeywords = listOf(
        "music", "musica", "rock", "pop", "jazz", "blues", "clasica", "classical", "metal",
        "rap", "hip hop", "hiphop", "reggae", "latin", "salsa", "bachata", "cumbia", "country",
        "folk", "indie", "punk", "electronic", "dance", "house", "techno", "trance", "ambient",
        "soul", "rnb", "disco", "kpop", "jpop", "hits", "top 40", "top40"
    )

    private val infoKeywords = listOf(
        "news", "noticias", "talk", "debate", "sports", "deportes", "politica", "politics",
        "economy", "business", "trafico", "traffic", "weather", "clima"
    )

    private val religionKeywords = listOf(
        "christian", "cristiana", "catolica", "catholic", "gospel", "religion", "religiosa",
        "islam", "quran", "bible", "worship", "evangel"
    )

    private val languageRegionKeywords = listOf(
        "espanol", "spanish", "english", "french", "francais", "deutsch", "german", "italian",
        "portugues", "portuguese", "arabic", "hindi", "turkish", "latino", "brasil", "mexico",
        "argentina", "colombia", "chile", "peru", "usa", "uk"
    )

    private val lifestyleKeywords = listOf(
        "comedy", "humor", "kids", "children", "infantil", "culture", "cultura", "education",
        "educacion", "community", "comunidad", "entretenimiento", "entertainment"
    )

    fun bucket(tagName: String): Bucket {
        val normalized = normalize(tagName)
        return when {
            decadeTagRegex.containsMatchIn(normalized) ||
                normalized.contains("retro") ||
                normalized.contains("oldies") -> Bucket.DECADES
            containsAny(normalized, religionKeywords) -> Bucket.RELIGION
            containsAny(normalized, infoKeywords) -> Bucket.INFO
            containsAny(normalized, musicKeywords) -> Bucket.MUSIC
            containsAny(normalized, languageRegionKeywords) -> Bucket.LANGUAGES
            containsAny(normalized, lifestyleKeywords) -> Bucket.LIFESTYLE
            else -> Bucket.OTHER
        }
    }

    private fun normalize(text: String): String {
        val lower = text.lowercase()
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{M}+"), "")
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean {
        return keywords.any { text.contains(it) }
    }
}
