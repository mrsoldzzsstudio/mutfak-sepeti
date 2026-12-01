package com.mutfaksepeti.core.designsystem.theme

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

// Brand: warm kitchen green (trust, savings) + saffron accent (Aktüel / deals).
private val Green40 = Color(0xFF2E6B3F)
private val Green80 = Color(0xFF94D5A0)
private val Green90 = Color(0xFFB0F1BB)
private val Saffron40 = Color(0xFF9A5B00)
private val Saffron80 = Color(0xFFFFB866)
private val Saffron90 = Color(0xFFFFDDB8)
private val Cream99 = Color(0xFFFFFBF5)

private val LightColors = lightColorScheme(
    primary = Green40,
    onPrimary = Color.White,
    primaryContainer = Green90,
    onPrimaryContainer = Color(0xFF00210B),
    secondary = Saffron40,
    onSecondary = Color.White,
    secondaryContainer = Saffron90,
    onSecondaryContainer = Color(0xFF2F1500),
    background = Cream99,
    surface = Cream99,
)

private val DarkColors = darkColorScheme(
    primary = Green80,
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF13522A),
    onPrimaryContainer = Green90,
    secondary = Saffron80,
    onSecondary = Color(0xFF4C2700),
    secondaryContainer = Color(0xFF6D3A00),
    onSecondaryContainer = Saffron90,
)

/** Semantic colors for freshness badges and savings, independent of dynamic color. */
object MsColors {
    val Savings = Color(0xFF1B7F3B)
    val Aktuel = Color(0xFFC25E00)
    val Community = Color(0xFF3B5BA9)
    val Verified = Color(0xFF1B7F3B)
    val Estimated = Color(0xFF7A7A7A)
}

@Composable
fun MutfakSepetiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Brand colors by default; dynamic color can be enabled later via remote config.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
