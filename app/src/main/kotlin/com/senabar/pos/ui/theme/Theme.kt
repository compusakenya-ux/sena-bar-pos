package com.senabar.pos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val SenaBarLightColorScheme = lightColorScheme(
  primary = SenaGreenPrimary,
  onPrimary = Color.White,
  primaryContainer = SenaMintContainer,
  onPrimaryContainer = SenaGreenDeep,
  secondary = SenaTealSecondary,
  onSecondary = Color.White,
  secondaryContainer = SenaTealContainer,
  onSecondaryContainer = SenaTealSecondary,
  tertiary = SenaGreenVibrant,
  onTertiary = Color.White,
  tertiaryContainer = SenaMintContainer,
  onTertiaryContainer = SenaGreenDeep,
  background = SenaBackground,
  onBackground = TextPrimary,
  surface = SenaSurface,
  onSurface = TextPrimary,
  surfaceVariant = SenaSurfaceVariant,
  onSurfaceVariant = TextSecondary,
  outline = SenaOutline,
  error = StatusDanger,
  onError = Color.White,
  errorContainer = StatusDangerLight,
  onErrorContainer = StatusDanger
)

val SenaBarTypography = Typography(
  headlineMedium = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 30.sp
  ),
  headlineSmall = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 26.sp
  ),
  titleLarge = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp
  ),
  titleMedium = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp
  ),
  bodyLarge = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 21.sp
  ),
  bodyMedium = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  labelLarge = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp
  ),
  labelSmall = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp
  )
)

@Composable
fun SenaBarPosTheme(content: @Composable () -> Unit) {
  // Strictly crisp Green Light UI for high-contrast bar & restaurant counter readability
  MaterialTheme(
    colorScheme = SenaBarLightColorScheme,
    typography = SenaBarTypography,
    content = content
  )
}
