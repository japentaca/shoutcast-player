package com.example.shoutcastplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.shoutcastplayer.data.model.TagDto
import com.example.shoutcastplayer.ui.navigation.Screen
import com.example.shoutcastplayer.ui.viewmodel.RadioViewModel
import java.text.Normalizer

private data class CategoryNode(
    val key: String,
    val title: String,
    val tag: TagDto? = null,
    val children: List<CategoryNode> = emptyList()
)

private data class MutableCategoryNode(
    val key: String,
    val title: String,
    var tag: TagDto? = null,
    val children: MutableMap<String, MutableCategoryNode> = linkedMapOf()
)

private data class CategoryRow(
    val node: CategoryNode,
    val depth: Int
)

private val frequencyTagRegex = Regex(
    pattern = "^\\d{2,3}(?:[.,]\\d{1,2})?\\s*(?:fm|am|mhz|khz)$",
    option = RegexOption.IGNORE_CASE
)

private fun isFrequencyTag(tagName: String): Boolean {
    return frequencyTagRegex.matches(tagName.trim())
}

private fun sortKey(title: String): Pair<Int, String> {
    val normalized = title.trim().lowercase()
    val startsWithLetter = normalized.firstOrNull()?.isLetter() == true
    return (if (startsWithLetter) 0 else 1) to normalized
}

private val bucketOrder = listOf(
    "Musica",
    "Informacion y Debate",
    "Religion y Espiritualidad",
    "Decadas y Retro",
    "Idiomas y Regiones",
    "Cultura y Estilo de Vida",
    "Otros"
)

private val bucketOrderMap = bucketOrder.withIndex().associate { it.value to it.index }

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

private val decadeTagRegex = Regex("\\b(?:\\d{2}s|\\d{4}s?)\\b")

private fun normalizeText(text: String): String {
    val lowerText = text.lowercase()
    val decomposed = Normalizer.normalize(lowerText, Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{M}+"), "")
}

private fun containsAnyKeyword(text: String, keywords: List<String>): Boolean {
    return keywords.any { keyword -> text.contains(keyword) }
}

private fun bucketForTag(tagName: String): String {
    val normalized = normalizeText(tagName)

    return when {
        decadeTagRegex.containsMatchIn(normalized) || normalized.contains("retro") || normalized.contains("oldies") -> "Decadas y Retro"
        containsAnyKeyword(normalized, religionKeywords) -> "Religion y Espiritualidad"
        containsAnyKeyword(normalized, infoKeywords) -> "Informacion y Debate"
        containsAnyKeyword(normalized, musicKeywords) -> "Musica"
        containsAnyKeyword(normalized, languageRegionKeywords) -> "Idiomas y Regiones"
        containsAnyKeyword(normalized, lifestyleKeywords) -> "Cultura y Estilo de Vida"
        else -> "Otros"
    }
}

private fun splitCategoryName(rawName: String): List<String> {
    val trimmed = rawName.trim()
    if (trimmed.isBlank()) {
        return emptyList()
    }

    val parts = trimmed.split(Regex("\\s*(?:/|>|\\|)\\s*"))
        .map { it.trim() }
        .filter { it.isNotBlank() }

    return if (parts.isEmpty()) listOf(trimmed) else parts
}

private fun buildCategoryTree(tags: List<TagDto>): List<CategoryNode> {
    val root = MutableCategoryNode(key = "", title = "")

    tags.forEach { tag ->
        if (isFrequencyTag(tag.name)) {
            return@forEach
        }

        val normalizedSegments = splitCategoryName(tag.name).ifEmpty { listOf(tag.name.trim()) }
        val segments = listOf(bucketForTag(tag.name)) + normalizedSegments

        var currentNode = root
        var path = ""

        segments.forEachIndexed { index, segment ->
            path = if (path.isEmpty()) segment else "$path/$segment"
            val normalizedKey = path.lowercase()

            val childNode = currentNode.children.getOrPut(normalizedKey) {
                MutableCategoryNode(key = normalizedKey, title = segment)
            }

            if (index == segments.lastIndex) {
                childNode.tag = tag
            }

            currentNode = childNode
        }
    }

    fun toImmutable(node: MutableCategoryNode): List<CategoryNode> {
        val sortedChildren = if (node.key.isEmpty()) {
            node.children.values.sortedWith(
                compareBy<MutableCategoryNode> { bucketOrderMap[it.title] ?: Int.MAX_VALUE }
                    .thenBy { sortKey(it.title).first }
                    .thenBy { sortKey(it.title).second }
            )
        } else {
            node.children.values.sortedWith(
                compareBy<MutableCategoryNode> { sortKey(it.title).first }
                    .thenBy { sortKey(it.title).second }
            )
        }

        return sortedChildren
            .map { child ->
                CategoryNode(
                    key = child.key,
                    title = child.title,
                    tag = child.tag,
                    children = toImmutable(child)
                )
            }
    }

    return toImmutable(root)
}

private fun flattenCategoryTree(
    nodes: List<CategoryNode>,
    expandedKeys: Set<String>,
    depth: Int = 0
): List<CategoryRow> {
    return buildList {
        nodes.forEach { node ->
            add(CategoryRow(node = node, depth = depth))
            if (node.children.isNotEmpty() && expandedKeys.contains(node.key)) {
                addAll(flattenCategoryTree(node.children, expandedKeys, depth + 1))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: RadioViewModel,
    navController: NavController
) {
    val tags by viewModel.tags.collectAsState()
    val categoryTree = remember(tags) { buildCategoryTree(tags) }
    var expandedKeys by remember { mutableStateOf(emptySet<String>()) }
    val visibleRows = remember(categoryTree, expandedKeys) {
        flattenCategoryTree(categoryTree, expandedKeys)
    }

    LaunchedEffect(Unit) {
        viewModel.loadTags()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browse Styles") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            items(visibleRows, key = { it.node.key }) { row ->
                val node = row.node
                val hasChildren = node.children.isNotEmpty()
                val isExpanded = expandedKeys.contains(node.key)

                val toggleExpand = {
                    expandedKeys = if (isExpanded) {
                        expandedKeys - node.key
                    } else {
                        expandedKeys + node.key
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when {
                                node.tag != null -> {
                                    viewModel.getStationsByTag(node.tag.name)
                                    navController.navigate(Screen.Home.route) {
                                        popUpTo(Screen.Home.route) { inclusive = true }
                                    }
                                }

                                hasChildren -> toggleExpand()
                            }
                        }
                        .padding(
                            start = (16 + (row.depth * 16)).dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = 12.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasChildren) {
                        IconButton(
                            onClick = toggleExpand,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                                contentDescription = if (isExpanded) "Collapse" else "Expand"
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(24.dp))
                    }

                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )

                    node.tag?.let { tag ->
                        Text(
                            text = "${tag.stationCount} stations",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
