package com.example.data.local

import com.example.domain.model.ActionType
import com.example.domain.model.ConstraintType
import com.example.domain.model.CustomScript
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroConstraint
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import java.util.UUID

object StarterCatalog {
  fun starterScripts(now: Long = System.currentTimeMillis()): List<CustomScript> =
    listOf(
      CustomScript(
        name = "Smart Focus Sequence",
        description = "Dims screen, enables DND, waits 600ms, and sends a focus confirmation alert.",
        code =
          """
          // PulseScript: Smart Focus Sequence
          let targetBrightness = 25
          let level = battery()
          log("Starting Focus Sequence at " + level + "% battery")
          setBrightness(targetBrightness)
          setDnd(true)
          vibrate(80)
          wait(600)
          if (level < 25) {
              notify("Focus + Saver", "Low battery (" + level + "%). Brightness set to 25%.")
          } else {
              notify("Deep Focus Active", "DND enabled and display dimmed.")
          }
          log("Focus sequence completed.")
          """
            .trimIndent(),
        runCount = 3,
        lastRunAt = now - 3_600_000L,
        lastStatus = "Completed in 640ms",
        lastOutput = "[00:00] Starting Focus Sequence at 82% battery\n[00:01] Focus sequence completed.",
        updatedAt = now - 10_000L,
      ),
      CustomScript(
        name = "UI Scroll & Tap Bot",
        description = "Repeats an automated vertical swipe and screen tap gesture loop via Accessibility.",
        code =
          """
          // PulseScript: Automated UI Behavior Loop
          let passes = 2
          log("Executing " + passes + " UI scroll passes...")
          repeat(passes) {
              swipe(540, 1550, 540, 650, 320)
              wait(450)
              tap(540, 1180)
              wait(300)
          }
          vibrate(50)
          log("UI behavior loop finished.")
          """
            .trimIndent(),
        runCount = 1,
        lastRunAt = now - 7_200_000L,
        lastStatus = "Ready",
        lastOutput = "Tap 'Run Script' to execute gestures via Accessibility Engine.",
        updatedAt = now - 20_000L,
      ),
      CustomScript(
        name = "System & Network Probe",
        description = "Inspects battery, charging state, and calls a lightweight HTTP health check.",
        code =
          """
          // PulseScript: Telemetry & Webhook Probe
          let pct = battery()
          let charging = isCharging()
          log("Battery: " + pct + "% | Charging: " + charging)
          let resp = httpGet("https://httpbin.org/uuid")
          log("HTTP Response: " + resp)
          notify("Telemetry Sync", "Battery " + pct + "% checked.")
          """
            .trimIndent(),
        runCount = 0,
        lastRunAt = null,
        lastStatus = "Ready",
        lastOutput = "",
        updatedAt = now - 30_000L,
      ),
    )

  fun starterMacros(now: Long = System.currentTimeMillis()): List<Macro> =
    listOf(
      Macro(
        name = "Night Owl Dim & Silence",
        description = "Automatically dims display, silences interruptions, and confirms with a gentle pulse.",
        category = MacroCategory.SYSTEM,
        isEnabled = true,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.SCREEN_STATE,
              label = "Screen Turns On",
              summary = "State: Screen On",
              params = mapOf("state" to "ON"),
            )
          ),
        actions =
          listOf(
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SET_BRIGHTNESS,
              label = "Set Brightness to 20%",
              summary = "Level: 20%",
              params = mapOf("percent" to "20"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SET_DND_MODE,
              label = "Enable Do Not Disturb",
              summary = "DND: On",
              params = mapOf("enabled" to "true"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.HAPTIC_VIBRATE,
              label = "Haptic Pulse (60ms)",
              summary = "Duration: 60ms",
              params = mapOf("durationMs" to "60"),
            ),
          ),
        constraints =
          listOf(
            MacroConstraint(
              id = UUID.randomUUID().toString(),
              type = ConstraintType.TIME_WINDOW,
              label = "22:00 – 06:30 Window",
              summary = "22:00 to 06:30",
              params = mapOf("startHour" to "22", "endHour" to "6"),
            )
          ),
        runCount = 12,
        lastRunAt = now - 1_800_000L,
        createdAt = now - 86_400_000L,
        updatedAt = now - 1_000L,
      ),
      Macro(
        name = "Auto-Tap & Feed Scroller",
        description = "Automates screen tap + smooth vertical swipe gesture sequence via Accessibility.",
        category = MacroCategory.UI_GESTURE,
        isEnabled = true,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.MANUAL_QUICK,
              label = "Quick Run Gesture",
              summary = "Manual / Quick Tile",
            )
          ),
        actions =
          listOf(
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SCREEN_TAP,
              label = "Tap Center Card (540, 1180)",
              summary = "X: 540, Y: 1180 • 60ms",
              params = mapOf("x" to "540", "y" to "1180", "durationMs" to "60"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.WAIT_DELAY,
              label = "Wait 450ms",
              summary = "Delay: 450ms",
              params = mapOf("delayMs" to "450"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SCREEN_SWIPE,
              label = "Swipe Up Gesture",
              summary = "(540,1600) → (540,560) • 320ms",
              params =
                mapOf(
                  "startX" to "540",
                  "startY" to "1600",
                  "endX" to "540",
                  "endY" to "560",
                  "durationMs" to "320",
                ),
            ),
          ),
        constraints =
          listOf(
            MacroConstraint(
              id = UUID.randomUUID().toString(),
              type = ConstraintType.SCREEN_IS_ON,
              label = "Screen Is Awake",
              summary = "Requires display on",
            )
          ),
        runCount = 7,
        lastRunAt = now - 5_400_000L,
        createdAt = now - 172_800_000L,
        updatedAt = now - 2_000L,
      ),
      Macro(
        name = "Power Dock Boost",
        description = "Boosts brightness and media volume automatically when charger connects.",
        category = MacroCategory.BATTERY,
        isEnabled = true,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.CHARGING_STATE,
              label = "Power Connected",
              summary = "State: Charging",
              params = mapOf("charging" to "true"),
            )
          ),
        actions =
          listOf(
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SET_BRIGHTNESS,
              label = "Set Brightness to 85%",
              summary = "Level: 85%",
              params = mapOf("percent" to "85"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SET_VOLUME,
              label = "Media Volume 75%",
              summary = "Stream: MEDIA • 75%",
              params = mapOf("stream" to "MEDIA", "percent" to "75"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SHOW_NOTIFICATION,
              label = "Notify: Power Dock Ready",
              summary = "Title: Power Dock Ready",
              params =
                mapOf(
                  "title" to "Power Dock Ready",
                  "body" to "Brightness set to 85% and media volume to 75%.",
                ),
            ),
          ),
        constraints = emptyList(),
        runCount = 5,
        lastRunAt = now - 10_800_000L,
        createdAt = now - 259_200_000L,
        updatedAt = now - 3_000L,
      ),
      Macro(
        name = "Shake Torch Toggle",
        description = "Toggles the flashlight torch with tactile feedback when you shake the phone.",
        category = MacroCategory.PRODUCTIVITY,
        isEnabled = false,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.SHAKE_DEVICE,
              label = "Shake Gesture Detected",
              summary = "Sensitivity: Medium",
              params = mapOf("threshold" to "14.5"),
            )
          ),
        actions =
          listOf(
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.TOGGLE_FLASHLIGHT,
              label = "Toggle Flashlight",
              summary = "Mode: TOGGLE",
              params = mapOf("mode" to "TOGGLE"),
            ),
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.HAPTIC_VIBRATE,
              label = "Vibrate 90ms",
              summary = "Duration: 90ms",
              params = mapOf("durationMs" to "90"),
            ),
          ),
        constraints =
          listOf(
            MacroConstraint(
              id = UUID.randomUUID().toString(),
              type = ConstraintType.BATTERY_ABOVE,
              label = "Battery > 10%",
              summary = "Min: 10%",
              params = mapOf("minPercent" to "10"),
            )
          ),
        runCount = 4,
        lastRunAt = now - 28_800_000L,
        createdAt = now - 345_600_000L,
        updatedAt = now - 4_000L,
      ),
      Macro(
        name = "Scripted Focus Routine",
        description = "Runs the custom 'Smart Focus Sequence' script every 60 minutes on Wi-Fi.",
        category = MacroCategory.SCRIPTS,
        isEnabled = true,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.TIME_INTERVAL,
              label = "Every 60 Minutes",
              summary = "Interval: 60 min",
              params = mapOf("intervalMinutes" to "60"),
            )
          ),
        actions =
          listOf(
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.RUN_CUSTOM_SCRIPT,
              label = "Run Smart Focus Sequence",
              summary = "Script: Smart Focus Sequence",
              params =
                mapOf(
                  "scriptName" to "Smart Focus Sequence",
                  "code" to
                    "let level = battery()\nlog(\"Scheduled check: battery=\" + level + \"%\")\nnotify(\"PulseMacro Focus\", \"Routine active at \" + level + \"% battery.\")",
                ),
            )
          ),
        constraints =
          listOf(
            MacroConstraint(
              id = UUID.randomUUID().toString(),
              type = ConstraintType.WIFI_CONNECTED,
              label = "Wi-Fi Connected",
              summary = "Requires Wi-Fi",
            )
          ),
        runCount = 2,
        lastRunAt = now - 3_600_000L,
        createdAt = now - 400_000_000L,
        updatedAt = now - 5_000L,
      ),
    )

  fun starterLogs(now: Long = System.currentTimeMillis()): List<ExecutionLog> =
    listOf(
      ExecutionLog(
        macroId = 1L,
        macroName = "Night Owl Dim & Silence",
        triggerSummary = "Screen Turns On",
        status = ExecutionStatus.SUCCESS,
        durationMs = 142L,
        details = "Brightness -> 20% • DND -> Enabled • Haptic Pulse 60ms",
        timestamp = now - 1_800_000L,
      ),
      ExecutionLog(
        macroId = 2L,
        macroName = "Auto-Tap & Feed Scroller",
        triggerSummary = "Manual / Quick Run",
        status = ExecutionStatus.SUCCESS,
        durationMs = 835L,
        details = "Tap (540, 1180) • Wait 450ms • Swipe (540,1600 -> 540,560)",
        timestamp = now - 5_400_000L,
      ),
      ExecutionLog(
        macroId = 3L,
        macroName = "Power Dock Boost",
        triggerSummary = "Charger Connected",
        status = ExecutionStatus.SUCCESS,
        durationMs = 96L,
        details = "Brightness -> 85% • Media Volume -> 75% • Notification posted",
        timestamp = now - 10_800_000L,
      ),
    )
}
