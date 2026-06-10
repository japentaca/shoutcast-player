package com.example.shoutcastplayer.ui.viewmodel

sealed class LoadState<out T> {
    data object Loading : LoadState<Nothing>()
    data class Content<T>(val data: T) : LoadState<T>()
    data object Empty : LoadState<Nothing>()
    data class Error(val message: String) : LoadState<Nothing>()
}
