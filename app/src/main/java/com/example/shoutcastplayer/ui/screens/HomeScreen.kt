package com.example.shoutcastplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.shoutcastplayer.R
import com.example.shoutcastplayer.ui.components.EmptyState
import com.example.shoutcastplayer.ui.components.ErrorState
import com.example.shoutcastplayer.ui.components.LoadingState
import com.example.shoutcastplayer.ui.components.NotificationPermissionAction
import com.example.shoutcastplayer.ui.components.StationItem
import com.example.shoutcastplayer.ui.navigation.Screen
import com.example.shoutcastplayer.ui.viewmodel.FavoritesViewModel
import com.example.shoutcastplayer.ui.viewmodel.ListSource
import com.example.shoutcastplayer.ui.viewmodel.LoadState
import com.example.shoutcastplayer.ui.viewmodel.PlayerViewModel
import com.example.shoutcastplayer.ui.viewmodel.StationListViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    stationListViewModel: StationListViewModel,
    playerViewModel: PlayerViewModel,
    favoritesViewModel: FavoritesViewModel,
    navController: NavController
) {
    val homeLoadState by stationListViewModel.homeLoadState.collectAsState()
    val currentSource by stationListViewModel.currentSource.collectAsState()
    val currentStation by playerViewModel.currentStation.collectAsState()
    val favorites by favoritesViewModel.favorites.collectAsState()
    val favoriteIds = remember(favorites) { favorites.map { it.stationUuid }.toSet() }
    val isLoadingMore by stationListViewModel.isLoadingMore.collectAsState()
    val hasMore by stationListViewModel.hasMore.collectAsState()
    val listState = rememberLazyListState()
    val vmSearchQuery by stationListViewModel.searchQuery.collectAsState()
    var searchQuery by remember(vmSearchQuery) { mutableStateOf(vmSearchQuery) }

    val reachedEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, hasMore, isLoadingMore) {
        if (reachedEnd && hasMore && !isLoadingMore) {
            stationListViewModel.loadMore()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    NotificationPermissionAction()
                    if (currentStation != null) {
                        IconButton(onClick = { navController.navigate(Screen.Player.route) }) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.cd_now_playing),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    IconButton(onClick = { navController.navigate(Screen.Categories.route) }) {
                        Icon(
                            Icons.Default.List,
                            contentDescription = stringResource(R.string.cd_categories),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = { navController.navigate(Screen.Favorites.route) }) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = stringResource(R.string.cd_favorites),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    stationListViewModel.onSearchQueryChanged(it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )

            val filterLabel: String? = when (val src = currentSource) {
                ListSource.Top -> null
                is ListSource.Search -> stringResource(R.string.filter_chip_search, src.query)
                is ListSource.Tag -> stringResource(R.string.filter_chip_tag, src.name)
            }
            if (filterLabel != null) {
                AssistChip(
                    onClick = {
                        searchQuery = ""
                        stationListViewModel.clearFilter()
                    },
                    label = { Text(filterLabel) },
                    trailingIcon = {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.filter_clear),
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState
            ) {
                when (val state = homeLoadState) {
                    is LoadState.Loading -> item {
                        LoadingState(modifier = Modifier.fillParentMaxSize())
                    }
                    is LoadState.Error -> item {
                        ErrorState(
                            message = state.message.ifBlank { stringResource(R.string.state_error_generic) },
                            onRetry = { stationListViewModel.retry() }
                        )
                    }
                    is LoadState.Empty -> item {
                        EmptyState(message = stringResource(R.string.state_empty_search))
                    }
                    is LoadState.Content -> {
                        items(state.data) { station ->
                            StationItem(
                                station = station,
                                isFavorite = station.stationUuid in favoriteIds,
                                onClick = {
                                    playerViewModel.playStation(station)
                                    navController.navigate(Screen.Player.route)
                                }
                            )
                        }
                        if (isLoadingMore) {
                            item {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                ) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
