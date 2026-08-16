package dev.jape.shoutcastplayer.ui.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Favorites : Screen("favorites")
    object Player : Screen("player")
    object Categories : Screen("categories")
    object Blacklist : Screen("blacklist")
}
