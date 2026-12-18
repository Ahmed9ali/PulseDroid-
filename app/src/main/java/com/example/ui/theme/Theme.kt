package com.example.ui.theme

import android.app.Activity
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.preferences.ThemeMode

@Immutable
data class PulseSemanticColors(
  val triggerAccent: Color,
  val triggerContainer: Color,
  val actionAccent: Color,
  val actionContainer: Color,
  val constraintAccent: Color,
  val constraintContainer: Color,
  val scriptAccent: Color,
  val scriptContainer: Color,
)

val LocalPulseColors = staticCompositionLocalOf {
  PulseSemanticColors(
    triggerAccent = TriggerAccentLight,
    triggerContainer = TriggerContainerLight,
    actionAccent = ActionAccentLight,
    actionContainer = ActionContainerLight,
    constraintAccent = ConstraintAccentLight,
    constraintContainer = ConstraintContainerLight,
    scriptAccent = ScriptAccentLight,
    scriptContainer = ScriptContainerLight,
  )
}

private val ExpressiveDarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
  )

private val ExpressiveLightColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
  )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulseMacroTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      isDark -> ExpressiveDarkColorScheme
      else -> ExpressiveLightColorScheme
    }

  val semanticColors =
    if (isDark) {
      PulseSemanticColors(
        triggerAccent = TriggerAccentDark,
        triggerContainer = TriggerContainerDark,
        actionAccent = ActionAccentDark,
        actionContainer = ActionContainerDark,
        constraintAccent = ConstraintAccentDark,
        constraintContainer = ConstraintContainerDark,
        scriptAccent = ScriptAccentDark,
        scriptContainer = ScriptContainerDark,
      )
    } else {
      PulseSemanticColors(
        triggerAccent = TriggerAccentLight,
        triggerContainer = TriggerContainerLight,
        actionAccent = ActionAccentLight,
        actionContainer = ActionContainerLight,
        constraintAccent = ConstraintAccentLight,
        constraintContainer = ConstraintContainerLight,
        scriptAccent = ScriptAccentLight,
        scriptContainer = ScriptContainerLight,
      )
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
      }
    }
  }

  CompositionLocalProvider(LocalPulseColors provides semanticColors) {
    MaterialExpressiveTheme(
      colorScheme = colorScheme,
      motionScheme = MotionScheme.expressive(),
      shapes = ExpressiveShapes,
      typography = ExpressiveTypography,
      content = content,
    )
  }
}
