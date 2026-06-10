package com.example.shoutcastplayer.ui

import androidx.compose.runtime.compositionLocalOf
import coil.ImageLoader

val LocalAppImageLoader = compositionLocalOf<ImageLoader> {
    error("ImageLoader not provided. Wrap your content in CompositionLocalProvider(LocalAppImageLoader provides ...).")
}
