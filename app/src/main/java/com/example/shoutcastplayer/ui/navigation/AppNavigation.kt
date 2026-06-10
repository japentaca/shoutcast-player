package com.example.shoutcastplayer.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.shoutcastplayer.ui.components.MiniPlayer
import com.example.shoutcastplayer.ui.screens.CategoriesScreen
import com.example.shoutcastplayer.ui.screens.FavoritesScreen
import com.example.shoutcastplayer.ui.screens.HomeScreen
import com.example.shoutcastplayer.ui.screens.PlayerScreen
import com.example.shoutcastplayer.ui.viewmodel.FavoritesViewModel
import com.example.shoutcastplayer.ui.viewmodel.PlayerViewModel
import com.example.shoutcastplayer.ui.viewmodel.StationListViewModel

private const val TRANSITION_DURATION = 300

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val stationListViewModel: StationListViewModel = hiltViewModel()
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val favoritesViewModel: FavoritesViewModel = hiltViewModel()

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
                navController = navController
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
