package com.vainve.androidmacnotify.ui.theme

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
    primary = RelayTextPrimary,
    onPrimary = RelayPrimaryInk,
    primaryContainer = RelaySurface2,
    onPrimaryContainer = RelayTextSecondary,
    secondary = RelayGreen,
    onSecondary = RelayPrimaryInk,
    secondaryContainer = RelayGreenDim,
    onSecondaryContainer = RelayGreen,
    tertiary = RelayAmber,
    onTertiary = RelayBlack,
    tertiaryContainer = RelayAmberDim,
    onTertiaryContainer = RelayAmber,
    error = RelayRed,
    onError = RelayBlack,
    errorContainer = RelayRedDim,
    onErrorContainer = RelayRed,
    background = RelayBlack,
    onBackground = RelayTextPrimary,
    surface = RelaySurface1,
    onSurface = RelayTextPrimary,
    surfaceVariant = RelaySurface2,
    onSurfaceVariant = RelayTextSecondary,
    outline = RelaySurface4,
    outlineVariant = RelaySurface3,
    surfaceTint = Color.Transparent,
)

private val LightColorScheme = lightColorScheme(
    primary = RelayLightOnSurface,
    onPrimary = Color.White,
    primaryContainer = RelayLightSurfaceVariant,
    onPrimaryContainer = RelayLightOnSurfaceVariant,
    secondary = Color(0xFF146C2E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F8DF),
    onSecondaryContainer = Color(0xFF14311E),
    tertiary = Color(0xFF8E5D00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEEBF),
    onTertiaryContainer = Color(0xFF49330A),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = RelayLightBackground,
    onBackground = RelayLightOnSurface,
    surface = RelayLightSurface,
    onSurface = RelayLightOnSurface,
    surfaceVariant = RelayLightSurfaceVariant,
    onSurfaceVariant = RelayLightOnSurfaceVariant,
    outline = Color(0xFFC6BEB4),
    outlineVariant = Color(0xFFD9D0C6),
    surfaceTint = Color.Transparent,
)

@Composable
fun AndroidMacNotifyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        content = content,
    )
}
