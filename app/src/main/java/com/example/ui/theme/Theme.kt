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

private val CustomDarkColorScheme = darkColorScheme(
  primary = GreenNeon,
  secondary = GreenEmerald,
  tertiary = GreenGlow,
  background = DarkBackground,
  surface = DarkSurface,
  onPrimary = DarkBackground,
  onSecondary = DarkBackground,
  onBackground = TextSlate100,
  onSurface = TextSlate100,
  surfaceVariant = DarkSurfaceGlass,
  onSurfaceVariant = TextSlate300
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force Dark Theme for the Immersive experience
  dynamicColor: Boolean = false, // Disable dynamic pastels to preserve the cyberpunk aesthetic
  content: @Composable () -> Unit,
) {
  val colorScheme = CustomDarkColorScheme // Always use our custom aesthetic

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
