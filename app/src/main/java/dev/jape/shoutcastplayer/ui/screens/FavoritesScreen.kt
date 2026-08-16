package dev.jape.shoutcastplayer.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController

import dev.jape.shoutcastplayer.R
import dev.jape.shoutcastplayer.data.db.FavoriteStation
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.ui.components.BlockStationDialog
import dev.jape.shoutcastplayer.ui.components.EmptyState
import dev.jape.shoutcastplayer.ui.components.StationItem
import dev.jape.shoutcastplayer.ui.viewmodel.BlacklistViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.FavoritesViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    favoritesViewModel: FavoritesViewModel,
    playerViewModel: PlayerViewModel,
    blacklistViewModel: BlacklistViewModel,
    navController: NavController
) {
    val favorites by favoritesViewModel.favorites.collectAsState()
    val blacklistedUuids by playerViewModel.blacklistedUuids.collectAsState()
    var stationToBlock by remember { mutableStateOf<StationDto?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.favorites_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        if (favorites.isEmpty()) {
            EmptyState(
                message = stringResource(R.string.favorites_empty),
                modifier = Modifier.padding(paddingValues)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(favorites, key = { it.stationUuid }) { favorite ->
                    val isBlacklisted = favorite.stationUuid in blacklistedUuids
                    StationItem(
                        station = favorite.toStationItemModel(),
                        isBlacklisted = isBlacklisted,
                        onClick = {
                            if (!isBlacklisted) {
                                playerViewModel.playFavorite(favorite.stationUuid)
                                navController.navigate(dev.jape.shoutcastplayer.ui.navigation.Screen.Player.route)
                            }
                        },
                        onLongClick = { stationToBlock = favorite.toStationItemModel() }
                    )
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

private fun FavoriteStation.toStationItemModel(): StationDto =
    StationDto(
        stationUuid = stationUuid,
        name = name,
        url = urlRaw.orEmpty(),
        urlResolved = url,
        homepage = homepage.orEmpty(),
        favicon = favicon.orEmpty(),
        tags = tags.orEmpty(),
        country = country.orEmpty(),
        countrycode = null,
        state = state.orEmpty(),
        language = language.orEmpty(),
        votes = 0,
        codec = codec.orEmpty(),
        bitrate = bitrate,
        lastCheckOk = if (lastCheckedOk == true) 1 else 0
    )
