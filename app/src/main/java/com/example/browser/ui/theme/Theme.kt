package com.example.browser.ui.theme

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

// Premium graphite palette — black / graphite / white + restrained accent
val BrowserBlack = Color(0xFF0A0A0B)
val BrowserGraphite = Color(0xFF141417)
val BrowserSurface = Color(0xFF1C1C1F)
val BrowserElevated = Color(0xFF242428)
val BrowserBorder = Color(0xFF2E2E33)
val BrowserMuted = Color(0xFF8B8B96)
val BrowserAccent = Color(0xFF6C9EFF)
val BrowserAccentDim = Color(0xFF3D5A80)
val BrowserSuccess = Color(0xFF3DDC97)
val BrowserDanger = Color(0xFFFF6B6B)

private val PremiumDark = darkColorScheme(
    primary = BrowserAccent,
    onPrimary = Color.White,
    primaryContainer = BrowserAccentDim,
    onPrimaryContainer = Color.White,
    secondary = BrowserMuted,
    onSecondary = Color.White,
    tertiary = BrowserSuccess,
    background = BrowserBlack,
    onBackground = Color(0xFFF2F2F5),
    surface = BrowserGraphite,
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = BrowserSurface,
    onSurfaceVariant = BrowserMuted,
    outline = BrowserBorder,
    outlineVariant = Color(0xFF3A3A40),
    error = BrowserDanger,
    onError = Color.White
)

private val PremiumAmoled = darkColorScheme(
    primary = BrowserAccent,
    onPrimary = Color.White,
    primaryContainer = BrowserAccentDim,
    onPrimaryContainer = Color.White,
    secondary = BrowserMuted,
    onSecondary = Color.White,
    tertiary = BrowserSuccess,
    background = Color.Black,
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = BrowserMuted,
    outline = Color(0xFF2A2A2A),
    outlineVariant = Color(0xFF333333),
    error = BrowserDanger,
    onError = Color.White
)

private val PremiumLight = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF64748B),
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun BrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        // Prefer curated premium palette over noisy dynamic colors by default
        pureBlack && darkTheme -> PremiumAmoled
        darkTheme && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            dynamicDarkColorScheme(LocalContext.current)
        }
        !darkTheme && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            dynamicLightColorScheme(LocalContext.current)
        }
        darkTheme -> PremiumDark
        else -> PremiumLight
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
