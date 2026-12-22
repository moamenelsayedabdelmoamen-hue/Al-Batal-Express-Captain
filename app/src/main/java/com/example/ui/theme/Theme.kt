package com.example.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val DarkColorScheme = darkColorScheme(
    primary = ExpressRed,
    onPrimary = Color.White,
    primaryContainer = ExpressRedDark,
    onPrimaryContainer = Color.White,
    secondary = HeroYellow,
    onSecondary = Color.Black,
    secondaryContainer = HeroYellowDark,
    onSecondaryContainer = Color.White,
    tertiary = StatusOnlineGreen,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = DarkCardBorder
)

private val LightColorScheme = lightColorScheme(
    primary = ExpressRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = ExpressRedDark,
    secondary = HeroYellowDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF0C2),
    onSecondaryContainer = Color(0xFF2B2000),
    tertiary = StatusOnlineGreen,
    onTertiary = Color.White,
    background = Color(0xFFF6F6F9),
    onBackground = Color(0xFF141418),
    surface = Color.White,
    onSurface = Color(0xFF141418),
    surfaceVariant = Color(0xFFECEEF4),
    onSurfaceVariant = Color(0xFF525466),
    outline = Color(0xFFD4D7E2)
)

object AppThemePreferences {
    private const val PREFS_NAME = "elbatal_theme_prefs"
    private const val KEY_DARK_THEME = "is_dark_theme"

    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _isDarkTheme.value = prefs.getBoolean(KEY_DARK_THEME, true)
    }

    fun setDarkTheme(context: Context, darkTheme: Boolean) {
        _isDarkTheme.value = darkTheme
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_THEME, darkTheme)
            .apply()
    }
}

@Composable
fun ElBatalTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
