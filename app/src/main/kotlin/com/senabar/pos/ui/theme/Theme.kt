package com.senabar.pos.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@Immutable
data class SenaSemanticColors(
  val successFg: Color,
  val successBg: Color,
  val warningFg: Color,
  val warningBg: Color,
  val dangerFg: Color,
  val dangerBg: Color,
  val infoFg: Color,
  val infoBg: Color,
  val barFg: Color,
  val barBg: Color,
  val kitchenFg: Color,
  val kitchenBg: Color
)

private val LightSemanticColors = SenaSemanticColors(
  successFg = StatusSuccess,
  successBg = StatusSuccessLight,
  warningFg = StatusWarning,
  warningBg = StatusWarningLight,
  dangerFg = StatusDanger,
  dangerBg = StatusDangerLight,
  infoFg = StatusInfo,
  infoBg = StatusInfoLight,
  barFg = BarStationTeal,
  barBg = BarStationTealLight,
  kitchenFg = KitchenStationForest,
  kitchenBg = KitchenStationForestLight
)

private val DarkSemanticColors = SenaSemanticColors(
  successFg = StatusSuccessDarkFg,
  successBg = StatusSuccessDarkBg,
  warningFg = StatusWarningDarkFg,
  warningBg = StatusWarningDarkBg,
  dangerFg = StatusDangerDarkFg,
  dangerBg = StatusDangerDarkBg,
  infoFg = StatusInfoDarkFg,
  infoBg = StatusInfoDarkBg,
  barFg = BarStationTealDarkFg,
  barBg = BarStationTealDarkBg,
  kitchenFg = KitchenStationDarkFg,
  kitchenBg = KitchenStationDarkBg
)

val LocalSenaColors = staticCompositionLocalOf { LightSemanticColors }

object SenaBarTheme {
  val colors: SenaSemanticColors
    @Composable get() = LocalSenaColors.current
}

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

private val SenaBarDarkColorScheme = darkColorScheme(
  primary = SenaDarkPrimary,
  onPrimary = SenaDarkOnPrimary,
  primaryContainer = SenaDarkPrimaryContainer,
  onPrimaryContainer = SenaDarkOnPrimaryContainer,
  secondary = SenaDarkSecondary,
  onSecondary = SenaDarkOnSecondary,
  secondaryContainer = SenaDarkSecondaryContainer,
  onSecondaryContainer = SenaDarkOnSecondaryContainer,
  tertiary = SenaDarkTertiary,
  onTertiary = SenaDarkOnTertiary,
  tertiaryContainer = SenaDarkPrimaryContainer,
  onTertiaryContainer = SenaDarkOnPrimaryContainer,
  background = SenaDarkBackground,
  onBackground = SenaDarkOnSurface,
  surface = SenaDarkSurface,
  onSurface = SenaDarkOnSurface,
  surfaceVariant = SenaDarkSurfaceVariant,
  onSurfaceVariant = SenaDarkOnSurfaceVariant,
  outline = SenaDarkOutline,
  error = SenaDarkError,
  onError = SenaDarkOnError,
  errorContainer = SenaDarkErrorContainer,
  onErrorContainer = SenaDarkOnErrorContainer
)

// Consistent Typography Scale designed for 360dp-412dp phone screens & up to 1.3x fontScale
val SenaBarTypography = Typography(
  headlineMedium = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 28.sp
  ),
  headlineSmall = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 25.sp
  ),
  titleLarge = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 17.sp,
    lineHeight = 23.sp
  ),
  titleMedium = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp
  ),
  titleSmall = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  bodyLarge = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp
  ),
  bodyMedium = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  bodySmall = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp
  ),
  labelLarge = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  labelMedium = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 15.sp
  ),
  labelSmall = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 14.sp
  )
)

@Composable
fun SenaBarPosTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) SenaBarDarkColorScheme else SenaBarLightColorScheme
  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      @Suppress("DEPRECATION")
      window.statusBarColor = if (darkTheme) SenaDarkBackground.toArgb() else SenaGreenPrimary.toArgb()
      @Suppress("DEPRECATION")
      window.navigationBarColor = if (darkTheme) SenaDarkSurface.toArgb() else SenaSurface.toArgb()
      val insetsController = WindowCompat.getInsetsController(window, view)
      insetsController.isAppearanceLightStatusBars = false
      insetsController.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  CompositionLocalProvider(LocalSenaColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = SenaBarTypography,
      content = content
    )
  }
}
