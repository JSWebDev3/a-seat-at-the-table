package com.seatatthetable.app.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Brand palette: lavender (Social Good card), mint, peach and sand from the competition brief.
private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4B8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DAF3),
    onPrimaryContainer = Color(0xFF1F1442),
    secondary = Color(0xFF2E7D6B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB3E3D2),
    onSecondaryContainer = Color(0xFF00201A),
    tertiary = Color(0xFF9A4A2E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF8D9CC),
    onTertiaryContainer = Color(0xFF3A1407),
    background = Color(0xFFF4F1EC),
    onBackground = Color(0xFF1C1B1A),
    surface = Color(0xFFF4F1EC),
    onSurface = Color(0xFF1C1B1A),
    surfaceVariant = Color(0xFFE9E3DA),
    onSurfaceVariant = Color(0xFF4A4640),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F6),
    surfaceContainer = Color(0xFFF1EDE6),
    surfaceContainerHigh = Color(0xFFEBE6DE),
    surfaceContainerHighest = Color(0xFFE5DFD6),
    outlineVariant = Color(0xFFD6CFC4),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCBBEF0),
    onPrimary = Color(0xFF30245A),
    primaryContainer = Color(0xFF443871),
    onPrimaryContainer = Color(0xFFE8DEFF),
    secondary = Color(0xFF8FD3BC),
    onSecondary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF005143),
    onSecondaryContainer = Color(0xFFB3F0DA),
    tertiary = Color(0xFFFFB59A),
    onTertiary = Color(0xFF5C1A05),
    tertiaryContainer = Color(0xFF5C3324),
    onTertiaryContainer = Color(0xFFFFDBCE),
    background = Color(0xFF1A1917),
    onBackground = Color(0xFFE8E3DC),
    surface = Color(0xFF1A1917),
    onSurface = Color(0xFFE8E3DC),
    surfaceVariant = Color(0xFF3A3632),
    onSurfaceVariant = Color(0xFFCDC6BC),
    surfaceContainerLowest = Color(0xFF141311),
    surfaceContainerLow = Color(0xFF1F1E1B),
    surfaceContainer = Color(0xFF242220),
    surfaceContainerHigh = Color(0xFF2E2C29),
    surfaceContainerHighest = Color(0xFF393633),
    outlineVariant = Color(0xFF4A4640),
)

/**
 * Material 3 Expressive theme with the expressive motion scheme (springy, physics based).
 * Brand colours by default so the app matches the competition look; set [dynamicColor] to use
 * the user's wallpaper colours on Android 12+.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SeatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
