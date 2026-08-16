package dev.jape.shoutcastplayer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.jape.shoutcastplayer.R
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.ui.components.BlockStationDialog
import dev.jape.shoutcastplayer.ui.components.EmptyState
import dev.jape.shoutcastplayer.ui.components.ErrorState
import dev.jape.shoutcastplayer.ui.components.LoadingState
import dev.jape.shoutcastplayer.ui.components.NotificationPermissionAction
import dev.jape.shoutcastplayer.ui.components.StationItem
import dev.jape.shoutcastplayer.ui.navigation.Screen
import dev.jape.shoutcastplayer.ui.viewmodel.BlacklistViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.FavoritesViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.ListSource
import dev.jape.shoutcastplayer.ui.viewmodel.LoadState
import dev.jape.shoutcastplayer.ui.viewmodel.PlayerViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.StationListViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    stationListViewModel: StationListViewModel,
    playerViewModel: PlayerViewModel,
    favoritesViewModel: FavoritesViewModel,
    blacklistViewModel: BlacklistViewModel,
    navController: NavController,
    snackbarHostState: SnackbarHostState
) {
    val homeLoadState by stationListViewModel.homeLoadState.collectAsState()
    val currentSource by stationListViewModel.currentSource.collectAsState()
    val currentStation by playerViewModel.currentStation.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val favorites by favoritesViewModel.favorites.collectAsState()
    val blacklistedUuids by playerViewModel.blacklistedUuids.collectAsState()
    val favoriteIds = remember(favorites) { favorites.map { it.stationUuid }.toSet() }
    val isLoadingMore by stationListViewModel.isLoadingMore.collectAsState()
    val hasMore by stationListViewModel.hasMore.collectAsState()
    val listState = rememberLazyListState()
    val vmSearchQuery by stationListViewModel.searchQuery.collectAsState()
    var searchQuery by remember(vmSearchQuery) { mutableStateOf(vmSearchQuery) }
    var stationToBlock by remember { mutableStateOf<StationDto?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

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
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Radio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.home_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                scrollBehavior = scrollBehavior,
                actions = {
                    NotificationPermissionAction()
                    if (currentStation != null) {
                        IconButton(onClick = { navController.navigate(Screen.Player.route) }) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.cd_now_playing),
                                tint = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    IconButton(onClick = { navController.navigate(Screen.Favorites.route) }) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = stringResource(R.string.cd_favorites),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cd_categories)) },
                                leadingIcon = { Icon(Icons.Default.List, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    navController.navigate(Screen.Categories.route)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cd_blacklist)) },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    navController.navigate(Screen.Blacklist.route)
                                }
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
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
                        items(state.data, key = { it.stationUuid }) { station ->
                            StationItem(
                                station = station,
                                isFavorite = station.stationUuid in favoriteIds,
                                isBlacklisted = station.stationUuid in blacklistedUuids,
                                onClick = {
                                    playerViewModel.playStation(station)
                                    navController.navigate(Screen.Player.route)
                                },
                                onLongClick = { stationToBlock = station }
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

    stationToBlock?.let { station ->
        BlockStationDialog(
            station = station,
            onConfirm = {
                blacklistViewModel.addToBlacklist(station)
                stationToBlock = null
            },
            onDismiss = { stationToBlock = null }
        )
    }
}
