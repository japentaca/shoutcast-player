package dev.jape.shoutcastplayer.ui.navigation

import android.content.Context
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.jape.shoutcastplayer.ui.components.MiniPlayer
import dev.jape.shoutcastplayer.ui.screens.BlacklistScreen
import dev.jape.shoutcastplayer.ui.screens.CategoriesScreen
import dev.jape.shoutcastplayer.ui.screens.FavoritesScreen
import dev.jape.shoutcastplayer.ui.screens.HomeScreen
import dev.jape.shoutcastplayer.ui.screens.PlayerScreen
import dev.jape.shoutcastplayer.ui.viewmodel.BlacklistViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.FavoritesViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.PlayerViewModel
import dev.jape.shoutcastplayer.ui.viewmodel.SnackbarMessage
import dev.jape.shoutcastplayer.ui.viewmodel.StationListViewModel

private const val TRANSITION_DURATION = 300

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val stationListViewModel: StationListViewModel = hiltViewModel()
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val favoritesViewModel: FavoritesViewModel = hiltViewModel()
    val blacklistViewModel: BlacklistViewModel = hiltViewModel()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(playerViewModel, context) {
        playerViewModel.snackbarMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            showSnackbarFromMessage(context, snackbarHostState, msg)
        }
    }
    LaunchedEffect(blacklistViewModel, context) {
        blacklistViewModel.snackbarMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            showSnackbarFromMessage(context, snackbarHostState, msg)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.weight(1f)
        ) {
        composable(
            route = Screen.Home.route,
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            }
        ) {
            HomeScreen(
                stationListViewModel = stationListViewModel,
                playerViewModel = playerViewModel,
                favoritesViewModel = favoritesViewModel,
                blacklistViewModel = blacklistViewModel,
                navController = navController,
                snackbarHostState = snackbarHostState
            )
        }

        composable(
            route = Screen.Categories.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            }
        ) {
            CategoriesScreen(
                stationListViewModel = stationListViewModel,
                navController = navController
            )
        }

        composable(
            route = Screen.Favorites.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            }
        ) {
            FavoritesScreen(
                favoritesViewModel = favoritesViewModel,
                playerViewModel = playerViewModel,
                blacklistViewModel = blacklistViewModel,
                navController = navController
            )
        }

        composable(
            route = Screen.Player.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            }
        ) {
            PlayerScreen(
                playerViewModel = playerViewModel,
                favoritesViewModel = favoritesViewModel,
                blacklistViewModel = blacklistViewModel,
                navController = navController
            )
        }

        composable(
            route = Screen.Blacklist.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION)
                )
            }
        ) {
            BlacklistScreen(
                viewModel = blacklistViewModel,
                navController = navController
            )
        }
        }

        MiniPlayer(
            playerViewModel = playerViewModel,
            onClick = { navController.navigate(Screen.Player.route) }
        )
    }
}

private suspend fun showSnackbarFromMessage(
    context: Context,
    host: SnackbarHostState,
    msg: SnackbarMessage
) {
    val text = if (msg.args.isEmpty()) {
        context.getString(msg.textRes)
    } else {
        context.getString(msg.textRes, *msg.args.toTypedArray())
    }
    val action = msg.actionLabelRes?.let { context.getString(it) }
    val result = host.showSnackbar(
        message = text,
        actionLabel = action,
        withDismissAction = action == null
    )
    if (result == SnackbarResult.ActionPerformed) {
        msg.onAction?.invoke()
    }
}
