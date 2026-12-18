package com.example.engine

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class ScheduleFrequency(val label: String) {
  ONCE("One Time"),
  DAILY("Daily"),
  WEEKDAYS("Chosen Weekdays"),
}

@Serializable
data class ScheduledRunItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val isEnabled: Boolean = true,
  val frequency: ScheduleFrequency = ScheduleFrequency.DAILY,
  val hour: Int = 9,
  val minute: Int = 0,
  /** Calendar.SUNDAY (1) .. Calendar.SATURDAY (7) */
  val weekdays: Set<Int> =
    setOf(
      Calendar.MONDAY,
      Calendar.TUESDAY,
      Calendar.WEDNESDAY,
      Calendar.THURSDAY,
      Calendar.FRIDAY,
    ),
  /** Snapshot of the script steps in PulseScript DSL so scheduled runs survive app restart/reboot. */
  val scriptPulseText: String = "",
  val targetPackage: String = "",
  val profileId: String? = null,
  val tableId: String? = null,
  val useAllRows: Boolean = true,
  val startRow: Int = 1,
  val endRow: Int = 10,
  val runMode: String = RepeatRunMode.ONCE_PROFILE.name,
  val generatedCount: Int = 1,
  val untilText: String = "",
  val failPolicy: String = RepeatFailPolicy.SKIP.name,
  val retryCount: Int = 2,
  val clearAppDataBeforeRow: Boolean = false,
  val clearAppDataPackage: String = "",
  val nextTriggerAtMs: Long? = null,
  val isInexactAlarm: Boolean = false,
  val lastRunAtMs: Long? = null,
  val lastResult: String = "Never run",
)

object ScheduleCalculator {
  private val ORDERED_DAYS =
    listOf(
      Calendar.MONDAY to "Mon",
      Calendar.TUESDAY to "Tue",
      Calendar.WEDNESDAY to "Wed",
      Calendar.THURSDAY to "Thu",
      Calendar.FRIDAY to "Fri",
      Calendar.SATURDAY to "Sat",
      Calendar.SUNDAY to "Sun",
    )

  fun formatTime(hour: Int, minute: Int): String {
    val safeH = hour.coerceIn(0, 23)
    val safeM = minute.coerceIn(0, 59)
    val amPm = if (safeH < 12) "AM" else "PM"
    val h12 =
      when {
        safeH == 0 -> 12
        safeH > 12 -> safeH - 12
        else -> safeH
      }
    return String.format(Locale.US, "%d:%02d %s", h12, safeM, amPm)
  }

  fun formatWeekdaysSummary(item: ScheduledRunItem): String =
    when (item.frequency) {
      ScheduleFrequency.ONCE -> "One time"
      ScheduleFrequency.DAILY -> "Every day"
      ScheduleFrequency.WEEKDAYS -> {
        val labels = ORDERED_DAYS.filter { it.first in item.weekdays }.map { it.second }
        if (labels.isEmpty()) "No days selected" else labels.joinToString(", ")
      }
    }

  /**
   * Computes the next trigger epoch millis strictly after [nowMs], or null if [item] cannot fire
   * (e.g. disabled or WEEKDAYS with no selected days).
   */
  fun computeNextTriggerMs(
    item: ScheduledRunItem,
    nowMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long? {
    if (!item.isEnabled) return null
    val safeHour = item.hour.coerceIn(0, 23)
    val safeMinute = item.minute.coerceIn(0, 59)

    val candidate =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, safeHour)
        set(Calendar.MINUTE, safeMinute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }

    return when (item.frequency) {
      ScheduleFrequency.ONCE,
      ScheduleFrequency.DAILY -> {
        if (candidate.timeInMillis <= nowMs) {
          candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        candidate.timeInMillis
      }
      ScheduleFrequency.WEEKDAYS -> {
        val validDays = item.weekdays.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
        if (validDays.isEmpty()) return null
        if (candidate.timeInMillis <= nowMs) {
          candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        for (offset in 0..7) {
          if (candidate.get(Calendar.DAY_OF_WEEK) in validDays) {
            return candidate.timeInMillis
          }
          candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        null
      }
    }
  }
}

data class SchedulePreflightReport(
  val accessibilityEnabled: Boolean,
  val screenCanWake: Boolean,
  val deviceLockedWithPinOrKeyguard: Boolean,
  val batteryOptimizationIgnored: Boolean,
  val exactAlarmsAllowed: Boolean,
  val notificationsAllowed: Boolean,
) {
  val criticalFailures: List<String>
    get() = buildList {
      if (!accessibilityEnabled) add("Accessibility Service is disabled")
      if (!screenCanWake) add("Device cannot wake the screen automatically")
    }

  val warnings: List<String>
    get() = buildList {
      if (deviceLockedWithPinOrKeyguard) {
        add("Device is locked (PIN/pattern/keyguard active) — unlock or disable lock for unattended runs")
      }
      if (!batteryOptimizationIgnored) {
        add("Battery optimization is active — exempt PulseDroid so alarms fire reliably")
      }
      if (!exactAlarmsAllowed) {
        add("Exact alarm permission is not granted (Android 12+)")
      }
      if (!notificationsAllowed) {
        add("Notifications are disabled — you won't see run alerts")
      }
    }

  val canRunUnattended: Boolean
    get() = criticalFailures.isEmpty()
}

object SchedulePreflightChecker {
  fun evaluate(context: Context): SchedulePreflightReport {
    val accessibilityOk = PulseAccessibilityService.isEnabledInSettings(context)
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val screenCanWake = pm != null
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val locked = km?.isDeviceLocked == true || km?.isKeyguardLocked == true
    val batteryOk = ScheduleAlarmScheduler.isIgnoringBatteryOptimizations(context)
    val exactOk = ScheduleAlarmScheduler.canScheduleExactAlarms(context)
    val notifOk =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    return SchedulePreflightReport(
      accessibilityEnabled = accessibilityOk,
      screenCanWake = screenCanWake,
      deviceLockedWithPinOrKeyguard = locked,
      batteryOptimizationIgnored = batteryOk,
      exactAlarmsAllowed = exactOk,
      notificationsAllowed = notifOk,
    )
  }
}
