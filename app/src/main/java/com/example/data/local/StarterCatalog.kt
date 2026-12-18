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

  val starterMacroNames =
    listOf(
      "Night Owl Dim & Silence",
      "Auto-Tap & Feed Scroller",
      "Power Dock Boost",
      "Shake Torch Toggle",
      "Scripted Focus Routine",
    )

  fun starterMacros(@Suppress("UNUSED_PARAMETER") now: Long = System.currentTimeMillis()): List<Macro> =
    emptyList()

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
