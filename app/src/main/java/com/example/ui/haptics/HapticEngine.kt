package com.example.ui.haptics

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

@Immutable
class HapticEngine(
  private val view: View?,
  private val composeHaptics: HapticFeedback?,
  val enabled: Boolean,
) {
  fun tick() {
    if (!enabled) return
    if (view != null) {
      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    } else {
      composeHaptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  fun click() {
    if (!enabled) return
    if (view != null) {
      view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    } else {
      composeHaptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  fun toggle(isOn: Boolean) {
    if (!enabled) return
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      view.performHapticFeedback(
        if (isOn) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
      )
    } else {
      click()
    }
  }

  fun confirm() {
    if (!enabled) return
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
      composeHaptics?.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  fun reject() {
    if (!enabled) return
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    } else {
      composeHaptics?.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  fun gestureStep() {
    if (!enabled) return
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
    } else {
      tick()
    }
  }

  fun heavyImpact() {
    if (!enabled) return
    composeHaptics?.performHapticFeedback(HapticFeedbackType.LongPress)
  }
}

val LocalHapticEngine = staticCompositionLocalOf { HapticEngine(null, null, true) }

@Composable
fun rememberHapticEngine(enabled: Boolean): HapticEngine {
  val view = LocalView.current
  val composeHaptics = LocalHapticFeedback.current
  return remember(view, composeHaptics, enabled) { HapticEngine(view, composeHaptics, enabled) }
}
