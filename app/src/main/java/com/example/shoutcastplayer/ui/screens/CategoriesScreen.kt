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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.shoutcastplayer.R
import com.example.shoutcastplayer.data.model.TagDto
import com.example.shoutcastplayer.data.repository.Bucket
import com.example.shoutcastplayer.data.repository.Tags
import com.example.shoutcastplayer.ui.components.EmptyState
import com.example.shoutcastplayer.ui.components.ErrorState
import com.example.shoutcastplayer.ui.components.LoadingState
import com.example.shoutcastplayer.ui.navigation.Screen
import com.example.shoutcastplayer.ui.viewmodel.LoadState
import com.example.shoutcastplayer.ui.viewmodel.StationListViewModel

private data class CategoryNode(
    val key: String,
    val title: String,
    val bucketKey: Bucket? = null,
    val tag: TagDto? = null,
    val children: List<CategoryNode> = emptyList()
)

private data class MutableCategoryNode(
    val key: String,
    val title: String,
    val bucketKey: Bucket? = null,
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
    Bucket.MUSIC,
    Bucket.INFO,
    Bucket.RELIGION,
    Bucket.DECADES,
    Bucket.LANGUAGES,
    Bucket.LIFESTYLE,
    Bucket.OTHER
)

private val bucketOrderMap = bucketOrder.withIndex().associate { it.value to it.index }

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
        val bucketKey = Tags.bucket(tag.name)
        val segments = listOf(bucketKey.name) + normalizedSegments

        var currentNode = root
        var path = ""

        segments.forEachIndexed { index, segment ->
            path = if (path.isEmpty()) segment else "$path/$segment"
            val normalizedKey = path.lowercase()

            val childNode = currentNode.children.getOrPut(normalizedKey) {
                MutableCategoryNode(
                    key = normalizedKey,
                    title = segment,
                    bucketKey = if (index == 0) bucketKey else null
                )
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
                compareBy<MutableCategoryNode> { bucketOrderMap[it.bucketKey] ?: Int.MAX_VALUE }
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
                    bucketKey = child.bucketKey,
                    tag = child.tag,
                    children = toImmutable(child)
                )
            }
    }

    return toImmutable(root)
}

@Composable
private fun bucketTitle(key: Bucket): String = when (key) {
    Bucket.MUSIC -> stringResource(R.string.bucket_music)
    Bucket.INFO -> stringResource(R.string.bucket_info)
    Bucket.RELIGION -> stringResource(R.string.bucket_religion)
    Bucket.DECADES -> stringResource(R.string.bucket_decades)
    Bucket.LANGUAGES -> stringResource(R.string.bucket_languages)
    Bucket.LIFESTYLE -> stringResource(R.string.bucket_lifestyle)
    Bucket.OTHER -> stringResource(R.string.bucket_other)
}

@Composable
private fun nodeTitle(node: CategoryNode): String {
    return node.bucketKey?.let { bucketTitle(it) } ?: node.title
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
    stationListViewModel: StationListViewModel,
    navController: NavController
) {
    val tags by stationListViewModel.tags.collectAsState()
    val tagsLoadState by stationListViewModel.tagsLoadState.collectAsState()
    val categoryTree = remember(tags) { buildCategoryTree(tags) }
    var expandedKeys by remember { mutableStateOf(emptySet<String>()) }
    val visibleRows = remember(categoryTree, expandedKeys) {
        flattenCategoryTree(categoryTree, expandedKeys)
    }

    LaunchedEffect(Unit) {
        stationListViewModel.loadTags()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        when (val state = tagsLoadState) {
            is LoadState.Loading -> LoadingState(modifier = Modifier.padding(paddingValues))
            is LoadState.Error -> ErrorState(
                message = state.message.ifBlank { stringResource(R.string.state_error_generic) },
                onRetry = { stationListViewModel.retryTags() },
                modifier = Modifier.padding(paddingValues)
            )
            is LoadState.Empty -> EmptyState(
                message = stringResource(R.string.state_empty_categories),
                modifier = Modifier.padding(paddingValues)
            )
            is LoadState.Content -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(visibleRows, key = { it.node.key }) { row ->
                    val node = row.node
                    val hasChildren = node.children.isNotEmpty()
                    val isExpanded = expandedKeys.contains(node.key)
                    val displayTitle = nodeTitle(node)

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
                                        stationListViewModel.getStationsByTag(node.tag.name)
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
                                    contentDescription = if (isExpanded) stringResource(R.string.cd_collapse) else stringResource(R.string.cd_expand)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(24.dp))
                        }

                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                        )

                        node.tag?.let { tag ->
                            Text(
                                text = stringResource(R.string.stations_count, tag.stationCount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
