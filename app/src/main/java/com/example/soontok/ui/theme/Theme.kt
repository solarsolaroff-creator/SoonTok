package com.example.soontok.ui.theme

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
import com.example.soontok.data.ModSettings

private val M3Dark = darkColorScheme(primary = Purple80, secondary = PurpleGrey80, tertiary = Pink80)
private val M3Light = lightColorScheme(primary = Purple40, secondary = PurpleGrey40, tertiary = Pink40)

private val M2Light = lightColorScheme(
    primary = Color(0xFF1976D2), onPrimary = Color.White,
    secondary = Color(0xFF03DAC6), onSecondary = Color.Black,
    tertiary = Color(0xFF018786),
    background = Color(0xFFF5F5F5), surface = Color.White,
)
private val M2Dark = darkColorScheme(
    primary = Color(0xFF90CAF9), onPrimary = Color.Black,
    secondary = Color(0xFF03DAC6), onSecondary = Color.Black,
    tertiary = Color(0xFF03DAC6),
    background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
)

private val BlueLight = lightColorScheme(primary = Color(0xFF0061A4), secondary = Color(0xFF535F70), tertiary = Color(0xFF6B5778))
private val BlueDark = darkColorScheme(primary = Color(0xFF9ECAFF), secondary = Color(0xFFBBC7DB), tertiary = Color(0xFFD6BEE4))

private val PrimerLight = lightColorScheme(
    primary = Color(0xFF0969DA), onPrimary = Color.White,
    secondary = Color(0xFF656D76), onSecondary = Color.White,
    tertiary = Color(0xFF1A7F37),
    background = Color(0xFFF6F8FA), surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAEEF2), onSurface = Color(0xFF1F2328)
)
private val PrimerDark = darkColorScheme(
    primary = Color(0xFF2F81F7), onPrimary = Color.White,
    secondary = Color(0xFF8B949E), onSecondary = Color.Black,
    tertiary = Color(0xFF3FB950),
    background = Color(0xFF0D1117), surface = Color(0xFF161B22),
    surfaceVariant = Color(0xFF21262D), onSurface = Color(0xFFE6EDF3)
)

private val WindowsLight = lightColorScheme(
    primary = Color(0xFF0078D4), onPrimary = Color.White,
    secondary = Color(0xFF4C4C4C), onSecondary = Color.White,
    tertiary = Color(0xFF005A9E),
    background = Color(0xFFF3F3F3), surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAEAEA), onSurface = Color(0xFF1A1A1A)
)
private val WindowsDark = darkColorScheme(
    primary = Color(0xFF60CDFF), onPrimary = Color.Black,
    secondary = Color(0xFFB0B0B0), onSecondary = Color.Black,
    tertiary = Color(0xFF4CC2FF),
    background = Color(0xFF202020), surface = Color(0xFF2D2D2D),
    surfaceVariant = Color(0xFF3A3A3A), onSurface = Color(0xFFFFFFFF)
)

@Composable
fun SoonTokTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val style = ModSettings.uiStyle
    val context = LocalContext.current
    val colorScheme = when (style) {
        "m2" -> if (darkTheme) M2Dark else M2Light
        "m3_blue" -> if (darkTheme) BlueDark else BlueLight
        "m3_pink" -> if (darkTheme) M3Dark else M3Light
        "primer" -> if (darkTheme) PrimerDark else PrimerLight
        "windows" -> if (darkTheme) WindowsDark else WindowsLight
        "m3_dynamic" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (darkTheme) M3Dark else M3Light
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (darkTheme) M3Dark else M3Light
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
