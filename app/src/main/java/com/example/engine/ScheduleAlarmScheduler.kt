package com.example.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object ScheduleAlarmScheduler {
  const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

  fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return am.canScheduleExactAlarms()
  }

  fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
      }
    }
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun openBatteryOptimizationSettings(context: Context) {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
          data = Uri.parse("package:${context.packageName}")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    }.onFailure {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
      }
    }
  }

  data class ScheduleAlarmResult(
    val triggerAtMs: Long,
    val isExact: Boolean,
  )

  fun scheduleWithExactness(
    context: Context,
    item: ScheduledRunItem,
    nowMs: Long = System.currentTimeMillis(),
  ): ScheduleAlarmResult? {
    cancel(context, item.id)
    if (!item.isEnabled) return null
    val nextMs = ScheduleCalculator.computeNextTriggerMs(item, nowMs) ?: return null
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
    val pi = buildPendingIntent(context, item.id)
    val exact = canScheduleExactAlarms(context)

    runCatching {
      if (exact) {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
      } else {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
      }
    }
    return ScheduleAlarmResult(triggerAtMs = nextMs, isExact = exact)
  }

  fun schedule(context: Context, item: ScheduledRunItem, nowMs: Long = System.currentTimeMillis()): Long? =
    scheduleWithExactness(context, item, nowMs)?.triggerAtMs

  fun cancel(context: Context, scheduleId: String) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    am.cancel(buildPendingIntent(context, scheduleId))
  }

  fun rescheduleAll(context: Context, items: List<ScheduledRunItem>, nowMs: Long = System.currentTimeMillis()) {
    items.forEach { item ->
      if (item.isEnabled) {
        schedule(context, item, nowMs)
      } else {
        cancel(context, item.id)
      }
    }
  }

  private fun buildPendingIntent(context: Context, scheduleId: String): PendingIntent {
    val intent =
      Intent(context, ScheduledRunReceiver::class.java).apply {
        putExtra(EXTRA_SCHEDULE_ID, scheduleId)
      }
    val reqCode = scheduleId.hashCode()
    return PendingIntent.getBroadcast(
      context,
      reqCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
