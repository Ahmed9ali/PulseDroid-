package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.ActionType

/**
 * Selects a descriptive Material icon for a macro action based on its type and name/label.
 * Direction and keyword cues in [label] refine the icon for custom or recorded actions.
 */
fun resolveActionIcon(type: ActionType, label: String = type.title): ImageVector {
  val name = label.lowercase()

  if (type == ActionType.SCROLL || type == ActionType.SCROLL_UNTIL_FOUND || "scroll" in name) {
    if (type == ActionType.SCROLL_UNTIL_FOUND && "up" !in name && "down" !in name && "left" !in name && "right" !in name) {
      return Icons.Filled.FindInPage
    }
    return when {
      "up" in name -> Icons.Filled.ArrowUpward
      "down" in name -> Icons.Filled.ArrowDownward
      "left" in name -> Icons.AutoMirrored.Filled.ArrowBack
      "right" in name -> Icons.AutoMirrored.Filled.ArrowForward
      else -> Icons.Filled.SwapVert
    }
  }

  return when (type) {
    ActionType.SCREEN_TAP -> Icons.Filled.TouchApp
    ActionType.LONG_PRESS -> Icons.Filled.AdsClick
    ActionType.CONTEXT_CLICK -> Icons.Filled.Mouse
    ActionType.COPY_TEXT -> Icons.Filled.ContentCopy
    ActionType.CUT_TEXT -> Icons.Filled.ContentCut
    ActionType.PASTE_TEXT -> Icons.Filled.ContentPaste
    ActionType.CLEAR_SELECTION -> Icons.Filled.Deselect
    ActionType.SET_CLIPBOARD -> Icons.Filled.ContentPasteGo
    ActionType.GET_CLIPBOARD -> Icons.Filled.Assignment
    ActionType.SCREEN_SWIPE -> Icons.Filled.Swipe
    ActionType.SCROLL -> Icons.Filled.SwapVert
    ActionType.SCROLL_UNTIL_FOUND -> Icons.Filled.FindInPage
    ActionType.GESTURE_SEQUENCE -> Icons.Filled.Gesture
    ActionType.PRESS_ENTER -> Icons.AutoMirrored.Filled.KeyboardReturn
    ActionType.SELECT_ALL -> Icons.Filled.SelectAll
    ActionType.CLEAR_FIELD -> Icons.Filled.Backspace
    ActionType.DISMISS_KEYBOARD -> Icons.Filled.KeyboardHide
    ActionType.PRESS_KEY -> Icons.Filled.Keyboard
    ActionType.PINCH_ZOOM -> Icons.Filled.Pinch
    ActionType.TWO_FINGER_ROTATE -> Icons.Filled.Rotate90DegreesCw
    ActionType.CLICK_NODE_BY_TEXT -> Icons.Filled.SmartButton
    ActionType.INPUT_TEXT -> Icons.Filled.TextFields
    ActionType.GLOBAL_BACK -> Icons.AutoMirrored.Filled.ArrowBack
    ActionType.GLOBAL_HOME -> Icons.Filled.Home
    ActionType.GLOBAL_RECENTS -> Icons.Filled.ViewAgenda
    ActionType.GLOBAL_NOTIFICATIONS -> Icons.Filled.Notifications
    ActionType.GLOBAL_LOCK_SCREEN -> Icons.Filled.Lock
    ActionType.GLOBAL_SPLIT_SCREEN -> Icons.Filled.Splitscreen
    ActionType.OPEN_QUICK_SETTINGS -> Icons.Filled.Settings
    ActionType.RUN_CUSTOM_SCRIPT -> Icons.Filled.Terminal
    ActionType.WAIT_DELAY -> Icons.Filled.HourglassBottom
    ActionType.WAIT_FOR_ELEMENT -> Icons.Filled.HourglassTop
    ActionType.WAIT_ELEMENT_GONE -> Icons.Filled.VisibilityOff
    ActionType.IF_EXISTS_CLICK -> Icons.Filled.AdsClick
    ActionType.IF_CONDITION -> Icons.AutoMirrored.Filled.CallSplit
    ActionType.LOOP_REPEAT -> Icons.Filled.Loop
    ActionType.RUN_MACRO -> Icons.AutoMirrored.Filled.PlaylistPlay
    ActionType.STOP_MACRO -> Icons.Filled.StopCircle
    ActionType.PAUSE_FOR_USER -> Icons.Filled.PauseCircle
    ActionType.WAIT_FOR_NETWORK -> Icons.Filled.Wifi
    ActionType.WAIT_FOR_OTP -> Icons.Filled.Sms
    ActionType.READ_AND_FILL_MY_DATA -> Icons.Filled.TableChart
    ActionType.READ_SCREEN_TEXT -> Icons.Filled.FindInPage
    ActionType.SCREEN_TEXT_OCR -> Icons.Filled.DocumentScanner
    ActionType.SET_VARIABLE -> Icons.Filled.DataObject
    ActionType.SHOW_NOTIFICATION -> Icons.Filled.NotificationsActive
    ActionType.HAPTIC_VIBRATE -> Icons.Filled.Vibration
    ActionType.LAUNCH_APP -> Icons.Filled.Apps
    ActionType.FORCE_STOP_APP -> Icons.Filled.Cancel
    ActionType.OPEN_URL_INTENT -> Icons.AutoMirrored.Filled.OpenInNew
    ActionType.CLEAR_APP_DATA -> Icons.Filled.CleaningServices
    ActionType.AIRPLANE_MODE -> Icons.Filled.AirplanemodeActive
    ActionType.DEVICE_TOGGLE -> Icons.Filled.ToggleOn
    ActionType.MEDIA_CONTROL -> Icons.Filled.MusicNote
    ActionType.SET_RINGER_MODE -> Icons.AutoMirrored.Filled.VolumeUp
    ActionType.KEEP_SCREEN_ON -> Icons.Filled.Timer
    ActionType.HTTP_WEBHOOK -> Icons.Filled.Language
    ActionType.HTTP_REQUEST -> Icons.Filled.CloudUpload
    ActionType.FILE_OPERATION -> Icons.Filled.Description
    ActionType.SHARE_OR_SEND -> Icons.Filled.Share
    ActionType.SET_BRIGHTNESS -> Icons.Filled.Brightness6
    ActionType.SET_AUTO_ROTATE -> Icons.Filled.ScreenRotation
    ActionType.SET_DND_MODE -> Icons.Filled.DoNotDisturbOn
    ActionType.SET_VOLUME -> Icons.AutoMirrored.Filled.VolumeUp
    ActionType.TOGGLE_FLASHLIGHT -> Icons.Filled.FlashlightOn
  }
}
