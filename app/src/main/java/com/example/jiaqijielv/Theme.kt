package com.example.jiaqijielv

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat

internal val palette = listOf(
    Color(0xFF6688E8), Color(0xFF36A889), Color(0xFFF0A44B),
    Color(0xFFAA83D8), Color(0xFFE47D91), Color(0xFF58AFC4),
    Color(0xFF82939F), Color(0xFFCC9B65)
)
internal val primaryBlue = Color(0xFF627FE0)

/** Theme-aware replacements for the old hardcoded light colors. */
internal val bg: Color @Composable get() = MaterialTheme.colorScheme.background
internal val ink: Color @Composable get() = MaterialTheme.colorScheme.onBackground
internal val muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val cardColor: Color @Composable get() = MaterialTheme.colorScheme.surface

private val lightScheme = lightColorScheme(
    primary = primaryBlue,
    background = Color(0xFFF4F6FB),
    surface = Color.White,
    onBackground = Color(0xFF20283A),
    onSurface = Color(0xFF20283A),
    onSurfaceVariant = Color(0xFF7C879B),
    surfaceVariant = Color(0xFFDDE2EF)
)
private val darkScheme = darkColorScheme(
    primary = Color(0xFF8FA8F0),
    background = Color(0xFF11151F),
    surface = Color(0xFF1C2230),
    onBackground = Color(0xFFE6EAF2),
    onSurface = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF9AA6BC),
    surfaceVariant = Color(0xFF2A3247)
)

/** mode: "system" | "light" | "dark" */
@Composable
fun RhythmTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val scheme = if (dark) darkScheme else lightScheme
    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = scheme.background.toArgb()
        window.navigationBarColor = scheme.background.toArgb()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
