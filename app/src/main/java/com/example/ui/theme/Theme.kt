package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = GoldPrimary,
    secondary = GoldLight,
    tertiary = IslamicGreenLight,
    background = DarkDeepBg,
    surface = DarkCardBg,
    onBackground = SoftText,
    onSurface = SoftText,
    onPrimary = DarkDeepBg
  )

private val LightColorScheme =
  lightColorScheme(
    primary = GoldPrimary,
    secondary = GoldLight,
    tertiary = IslamicGreen,
    background = DarkDeepBg,
    surface = DarkCardBg,
    onBackground = SoftText,
    onSurface = SoftText,
    onPrimary = DarkDeepBg
  )


@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Force our custom spiritual colors by default instead of system-dynamic overrides
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
