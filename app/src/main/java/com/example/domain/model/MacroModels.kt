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
  SHOW_NOTIFICATION("Show Notification", "Post rich local alert notification", "Alerts"),
  HAPTIC_VIBRATE("Vibrate Pattern", "Trigger custom device vibration pulse", "Alerts"),
  LAUNCH_APP("Launch App", "Open an installed app by package name", "Apps"),
  HTTP_WEBHOOK("HTTP GET Webhook", "Call a REST endpoint in background", "Network"),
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
