package com.example.shoutcastplayer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = RadioOrange,
    onPrimary = Color.White,
    secondary = RadioTeal,
    onSecondary = Color(0xFF0A0E27),
    tertiary = RadioAmber,
    onTertiary = Color(0xFF0A0E27),
    background = MidnightBlue,
    onBackground = Color(0xFFE8EAF0),
    surface = DeepNavy,
    onSurface = Color(0xFFE8EAF0),
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB0B8CC),
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = RadioOrangeLight,
    onPrimary = Color.White,
    secondary = RadioTealLight,
    onSecondary = Color.White,
    tertiary = RadioAmberLight,
    onTertiary = Color.White,
    background = WarmWhite,
    onBackground = Color(0xFF1C1B1F),
    surface = SurfaceLight,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = Color(0xFF5C5B60),
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun ShoutcastPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
