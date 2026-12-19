package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class MacroCategory(val label: String) {
  ALL("All"),
  SYSTEM("System"),
  UI_GESTURE("UI & Taps"),
  SCRIPTS("Scripts"),
  BATTERY("Battery"),
  PRODUCTIVITY("Productivity"),
}

@Serializable
enum class TriggerType(
  val title: String,
  val subtitle: String,
  val category: String,
) {
  BATTERY_LEVEL("Battery Level", "Fires when battery crosses a threshold", "Power"),
  CHARGING_STATE("Charger Connected", "Fires when power cable is plugged or unplugged", "Power"),
  WIFI_STATE("Wi-Fi State", "Fires when Wi-Fi connects or disconnects", "Connectivity"),
  SCREEN_STATE("Screen On / Off", "Fires when display wakes or locks", "Device"),
  APP_LAUNCHED("App Launched", "Fires when a target app enters foreground", "UI & Apps"),
  TIME_INTERVAL("Clock Schedule", "Runs automatically at a set time (HH:MM:SS)", "Schedule"),
  NOTIFICATION_RECEIVED("Notification Received", "Matches incoming app notifications", "UI & Apps"),
  SHAKE_DEVICE("Shake Device", "Fires on brisk accelerometer shake gesture", "Sensors"),
  HEADSET_PLUG("Audio / Headset Plug", "Fires when headphones connect or disconnect", "Device"),
  MANUAL_QUICK("Manual / Quick Run", "Triggered directly from dashboard or shortcut", "Manual"),
}

@Serializable
enum class ActionType(
  val title: String,
  val subtitle: String,
  val category: String,
) {
  // System Settings
  SET_BRIGHTNESS("Set Brightness", "Adjust system display brightness (0-100%)", "System"),
  SET_AUTO_ROTATE("Auto-Rotate", "Enable or disable screen rotation", "System"),
  SET_DND_MODE("Do Not Disturb", "Toggle interruption policy filter", "System"),
  SET_VOLUME("Set Volume", "Adjust Media, Ring, or Alarm volume %", "System"),
  TOGGLE_FLASHLIGHT("Flashlight Torch", "Turn device camera torch on, off, or toggle", "System"),

  // UI & User Behavior Automation (AccessibilityService)
  SCREEN_TAP("Click", "Click at exact (X, Y) screen coordinates", "Clicks"),
  LONG_PRESS("Long Click", "Press and hold at (X, Y) for custom duration", "Clicks"),
  CONTEXT_CLICK(
    "Right Click / Context Click",
    "Trigger context click or secondary menu at node / (X, Y)",
    "Clicks",
  ),
  COPY_TEXT("Copy", "Copy selected text from the focused field", "Clipboard"),
  CUT_TEXT("Cut", "Cut selected text from the focused field", "Clipboard"),
  PASTE_TEXT("Paste", "Paste clipboard content into the focused field", "Clipboard"),
  CLEAR_SELECTION("Clear Selection", "Clear active text selection on screen", "Clipboard"),
  SCREEN_SWIPE("Gesture", "Perform a swipe gesture from start to end point", "Gestures"),
  SCROLL("Scroll", "Scroll screen up, down, left, or right", "Gestures"),
  GESTURE_SEQUENCE(
    "Gesture Sequence",
    "Execute a chained sequence of tap/swipe gestures",
    "Gestures",
  ),
  PRESS_ENTER("Press Enter", "Send Enter / IME submit action to focused field", "Input"),
  PINCH_ZOOM(
    "Pinch Zoom",
    "Two-finger pinch in (zoom out) or spread (zoom in)",
    "Gestures",
  ),
  TWO_FINGER_ROTATE(
    "Two-Finger Rotate",
    "Rotate with two fingers clockwise or counter-clockwise",
    "Gestures",
  ),
  CLICK_NODE_BY_TEXT("Click UI Element", "Find button/text on screen and click it", "UI & Gestures"),
  INPUT_TEXT("Auto-Type Text", "Inject text into the focused input field", "UI & Gestures"),
  GLOBAL_BACK("Press Back", "Perform system Back navigation", "UI & Gestures"),
  GLOBAL_HOME("Press Home", "Navigate to device Home launcher", "UI & Gestures"),
  OPEN_QUICK_SETTINGS("Quick Settings", "Pull down system Quick Settings shade", "UI & Gestures"),

  // Tasks, Flow & Custom Scripts
  RUN_CUSTOM_SCRIPT("Run Custom Script", "Execute PulseScript automation code", "Scripts"),
  WAIT_DELAY("Wait / Delay", "Pause macro pipeline for N milliseconds", "Flow"),
  WAIT_FOR_ELEMENT("Wait for Element", "Wait until text or element appears on screen", "Flow"),
  WAIT_ELEMENT_GONE("Wait Until Disappears", "Wait until text or loading spinner disappears", "Flow"),
  IF_EXISTS_CLICK("If Exists, Click", "Click element if visible within timeout, else skip", "UI & Gestures"),
  SCROLL_UNTIL_FOUND("Scroll Until Found", "Scroll repeatedly until target text appears", "Gestures"),
  IF_CONDITION("If / Else Check", "Branch or skip steps by text, app, variable, or state", "Logic"),
  LOOP_REPEAT("Loop / Repeat", "Repeat previous steps N times or until text appears", "Logic"),
  RUN_MACRO("Run Another Macro", "Execute another saved macro as a sub-routine", "Logic"),
  STOP_MACRO("Stop Macro", "Stop execution immediately with optional message", "Logic"),
  PAUSE_FOR_USER("Pause for User", "Pause for captcha/OTP until user continues", "Flow"),
  WAIT_FOR_NETWORK("Wait for Network", "Wait until internet connectivity returns", "Network"),
  WAIT_FOR_OTP("Wait for OTP", "Wait for SMS/notification OTP and enter it securely", "Input"),
  READ_AND_FILL_MY_DATA("Fill from My Data / Clipboard", "Fetch from a My Data table, profile, or clipboard and fill an input", "Data"),
  READ_SCREEN_TEXT("Read Screen Text", "Extract UI element text into a variable", "Data"),
  SCREEN_TEXT_OCR("Read All Visible Text", "Capture visible screen text into a variable", "Data"),
  SET_VARIABLE("Set / Modify Variable", "Assign, math, replace, or regex a variable", "Data"),
  SET_CLIPBOARD("Set Clipboard", "Copy custom text or {{var}} to clipboard", "Clipboard"),
  GET_CLIPBOARD("Read Clipboard", "Read clipboard text into a variable", "Clipboard"),
  SELECT_ALL("Select All", "Select all text in the focused field", "Input"),
  CLEAR_FIELD("Clear Text Field", "Clear all text in the focused input field", "Input"),
  DISMISS_KEYBOARD("Dismiss Keyboard", "Hide the on-screen soft keyboard", "Input"),
  PRESS_KEY("Press Key", "Send Tab, Backspace, Escape, Volume, or Media key", "Input"),
  SHOW_NOTIFICATION("Show Notification", "Post rich local alert notification", "Alerts"),
  HAPTIC_VIBRATE("Vibrate Pattern", "Trigger custom device vibration pulse", "Alerts"),
  LAUNCH_APP("Open App", "Open an installed app by name or package", "Apps"),
  FORCE_STOP_APP("Force Stop App", "Stop a running app via Shizuku or App Info", "Apps"),
  OPEN_URL_INTENT("Open URL / Deep Link", "Open a web URL, deep link, or intent URI", "Apps"),
  CLEAR_APP_DATA("Clear App Data", "Reset an app's storage via Shizuku or Accessibility", "Apps"),
  GLOBAL_RECENTS("Open Recents", "Open Android app switcher / recents screen", "Navigation"),
  GLOBAL_NOTIFICATIONS("Notification Shade", "Pull down the system notification shade", "Navigation"),
  GLOBAL_LOCK_SCREEN("Lock Screen", "Turn off and lock the device screen", "Navigation"),
  GLOBAL_SPLIT_SCREEN("Split Screen", "Toggle split-screen multi-window mode", "Navigation"),
  MEDIA_CONTROL("Media Control", "Play/Pause, Next, Previous, or Stop media", "System"),
  SET_RINGER_MODE("Ringer Mode", "Set Normal, Vibrate, or Silent ringer mode", "System"),
  KEEP_SCREEN_ON("Screen Timeout", "Adjust display sleep timeout duration", "System"),
  DEVICE_TOGGLE("Device Toggle", "Toggle Wi-Fi, Bluetooth, Data, Location, or Dark Mode", "System"),
  AIRPLANE_MODE("Airplane Mode", "Toggle device Airplane Mode on or off", "System"),
  HTTP_WEBHOOK("HTTP GET Webhook", "Call a REST endpoint in background", "Network"),
  HTTP_REQUEST("HTTP POST / PUT Request", "Send REST request with headers/body and save response", "Network"),
  FILE_OPERATION("Read / Write File", "Read, write, or append a private macro file", "Files"),
  SHARE_OR_SEND("Share / Email / Dial", "Share text, compose email/SMS, or open dialer", "Apps"),
}

@Serializable
enum class ConstraintType(
  val title: String,
  val subtitle: String,
) {
  BATTERY_ABOVE("Battery Above %", "Only run when battery exceeds threshold"),
  ONLY_WHILE_CHARGING("While Charging", "Only run when device is plugged in"),
  WIFI_CONNECTED("Wi-Fi Connected", "Require active Wi-Fi connection"),
  SCREEN_IS_ON("Screen Is On", "Only run while display is awake"),
  TIME_WINDOW("Time Window", "Only run between start and end hour (24h)"),
  WEEKDAY_ONLY("Weekdays Only", "Skip execution on Saturday and Sunday"),
}

@Serializable
data class MacroTrigger(
  val id: String,
  val type: TriggerType,
  val label: String,
  val summary: String,
  val params: Map<String, String> = emptyMap(),
  val isEnabled: Boolean = true,
)

@Serializable
data class MacroAction(
  val id: String,
  val type: ActionType,
  val label: String,
  val summary: String,
  val params: Map<String, String> = emptyMap(),
  val isEnabled: Boolean = true,
)

@Serializable
data class MacroConstraint(
  val id: String,
  val type: ConstraintType,
  val label: String,
  val summary: String,
  val params: Map<String, String> = emptyMap(),
  val isEnabled: Boolean = true,
)

@Serializable
data class Macro(
  val id: Long = 0,
  val name: String,
  val description: String,
  val category: MacroCategory = MacroCategory.SYSTEM,
  val isEnabled: Boolean = true,
  val isFavorite: Boolean = false,
  val triggers: List<MacroTrigger> = emptyList(),
  val actions: List<MacroAction> = emptyList(),
  val constraints: List<MacroConstraint> = emptyList(),
  val localVariables: List<com.example.data.preferences.GlobalVariableItem> = emptyList(),
  val dataSourceType: String = "",
  val dataSourceId: String = "",
  val runCount: Int = 0,
  val lastRunAt: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class CustomScript(
  val id: Long = 0,
  val name: String,
  val description: String,
  val code: String,
  val runCount: Int = 0,
  val lastRunAt: Long? = null,
  val lastStatus: String = "Ready",
  val lastOutput: String = "",
  val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
enum class ExecutionStatus {
  SUCCESS,
  PARTIAL,
  SKIPPED_CONSTRAINT,
  FAILED,
}

@Serializable
data class ExecutionLog(
  val id: Long = 0,
  val macroId: Long?,
  val macroName: String,
  val triggerSummary: String,
  val status: ExecutionStatus,
  val durationMs: Long,
  val details: String,
  val timestamp: Long = System.currentTimeMillis(),
)
