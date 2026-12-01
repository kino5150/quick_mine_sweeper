package com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun Easy_mine_sweeperTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val mono = if (darkTheme) DarkMono else LightMono

    // Material3 の部品（Slider など）もモノトーンに揃える
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = mono.ink,
            onPrimary = mono.background,
            secondary = mono.ink,
            onSecondary = mono.background,
            background = mono.background,
            onBackground = mono.ink,
            surface = mono.surface,
            onSurface = mono.ink,
            surfaceVariant = mono.line,
            onSurfaceVariant = mono.inkSoft,
            outline = mono.line,
            error = mono.accent,
        )
    } else {
        lightColorScheme(
            primary = mono.ink,
            onPrimary = mono.background,
            secondary = mono.ink,
            onSecondary = mono.background,
            background = mono.background,
            onBackground = mono.ink,
            surface = mono.surface,
            onSurface = mono.ink,
            surfaceVariant = mono.line,
            onSurfaceVariant = mono.inkSoft,
            outline = mono.line,
            error = mono.accent,
        )
    }

    CompositionLocalProvider(LocalMono provides mono) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
