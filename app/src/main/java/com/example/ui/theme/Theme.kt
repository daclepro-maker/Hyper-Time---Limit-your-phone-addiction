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

private val DarkBlueColorScheme = darkColorScheme(
  primary = ElectricBlue,
  onPrimary = BrightWhite,
  secondary = SteelGrey,
  onSecondary = BrightWhite,
  tertiary = IceCyan,
  onTertiary = DarkBackground,
  background = DarkBackground,
  onBackground = BrightWhite,
  surface = DeepNavySurface,
  onSurface = BrightWhite,
  surfaceVariant = CardNavy,
  onSurfaceVariant = BrightWhite,
  error = WarningRed
)

private val LightBlueColorScheme = darkColorScheme( // Keep dark blue base for both light & dark system modes to preserve aesthetic
  primary = ElectricBlue,
  onPrimary = BrightWhite,
  secondary = SteelGrey,
  onSecondary = BrightWhite,
  tertiary = IceCyan,
  onTertiary = DarkBackground,
  background = DarkBackground,
  onBackground = BrightWhite,
  surface = DeepNavySurface,
  onSurface = BrightWhite,
  surfaceVariant = CardNavy,
  onSurfaceVariant = BrightWhite,
  error = WarningRed
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Disable dynamic color to ensure consistent premium blue experience
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkBlueColorScheme else LightBlueColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
