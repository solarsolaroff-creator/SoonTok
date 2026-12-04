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
