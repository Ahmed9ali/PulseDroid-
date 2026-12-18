package com.example.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.PulseApplication
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ScheduledRunReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val scheduleId = intent.getStringExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID) ?: return
    val app = context.applicationContext as? PulseApplication ?: return
    val pendingResult = goAsync()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        executeScheduledItem(app, scheduleId)
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    suspend fun executeScheduledItem(app: PulseApplication, scheduleId: String) {
      val state = app.workspaceToolsRepository.stateFlow.first()
      val item = state.schedules.firstOrNull { it.id == scheduleId } ?: return
      val nowMs = System.currentTimeMillis()

      // Reschedule recurring alarms immediately (disable ONE_TIME)
      val nextTrigger =
        if (item.frequency == ScheduleFrequency.ONCE) {
          ScheduleAlarmScheduler.cancel(app, item.id)
          null
        } else {
          ScheduleAlarmScheduler.schedule(app, item, nowMs + 1_000L)
        }
      val enabledAfter = if (item.frequency == ScheduleFrequency.ONCE) false else item.isEnabled

      // Pre-flight readiness checks
      val preflight = SchedulePreflightChecker.evaluate(app)
      if (!preflight.canRunUnattended) {
        val reason = preflight.criticalFailures.joinToString("; ")
        app.workspaceToolsRepository.updateScheduleOutcome(
          scheduleId = item.id,
          isEnabled = enabledAfter,
          nextTriggerAtMs = nextTrigger,
          lastRunAtMs = nowMs,
          lastResult = "Skipped: $reason",
        )
        GlobalRunLock.postAlertNotification(
          context = app,
          notificationId = GlobalRunLock.SCHEDULE_ALERT_NOTIFICATION_ID,
          title = "Schedule skipped: ${item.name}",
          body = "Could not start: $reason",
        )
        app.macroRepository.logExecution(
          ExecutionLog(
            macroId = null,
            macroName = "Schedule: ${item.name}",
            triggerSummary = "Pre-flight failed",
            status = ExecutionStatus.FAILED,
            durationMs = 0L,
            details = reason,
          )
        )
        return
      }

      if (preflight.deviceLockedWithPinOrKeyguard) {
        GlobalRunLock.postAlertNotification(
          context = app,
          notificationId = GlobalRunLock.SCHEDULE_ALERT_NOTIFICATION_ID,
          title = "Schedule warning: ${item.name}",
          body = "Device is locked with a PIN/keyguard — unlock screen so UI steps can succeed.",
        )
      }

      // Check global run lock (prevent overlapping runs)
      if (GlobalRunLock.isLocked.value) {
        val busyReason = "Skipped: another run is active (${GlobalRunLock.currentLabel() ?: "running"})"
        app.workspaceToolsRepository.updateScheduleOutcome(
          scheduleId = item.id,
          isEnabled = enabledAfter,
          nextTriggerAtMs = nextTrigger,
          lastRunAtMs = nowMs,
          lastResult = busyReason,
        )
        GlobalRunLock.postAlertNotification(
          context = app,
          notificationId = GlobalRunLock.SCHEDULE_ALERT_NOTIFICATION_ID,
          title = "Schedule skipped: ${item.name}",
          body = busyReason,
        )
        app.macroRepository.logExecution(
          ExecutionLog(
            macroId = null,
            macroName = "Schedule: ${item.name}",
            triggerSummary = "Run Lock Busy",
            status = ExecutionStatus.PARTIAL,
            durationMs = 0L,
            details = busyReason,
          )
        )
        return
      }

      // Parse saved PulseScript steps
      val parsed = RecorderPulseScriptCodec.parseFromPulseScript(item.scriptPulseText)
      val steps =
        when (parsed) {
          is PulseScriptParseResult.Success -> parsed.steps
          is PulseScriptParseResult.Failure -> emptyList()
        }
      if (steps.isEmpty()) {
        val msg = "Skipped: schedule has no valid steps"
        app.workspaceToolsRepository.updateScheduleOutcome(
          scheduleId = item.id,
          isEnabled = enabledAfter,
          nextTriggerAtMs = nextTrigger,
          lastRunAtMs = nowMs,
          lastResult = msg,
        )
        app.macroRepository.logExecution(
          ExecutionLog(
            macroId = null,
            macroName = "Schedule: ${item.name}",
            triggerSummary = "Empty Script",
            status = ExecutionStatus.FAILED,
            durationMs = 0L,
            details = msg,
          )
        )
        return
      }

      // Ensure foreground service is running
      runCatching { PulseAutomationService.start(app) }

      val table = state.dataTables.firstOrNull { it.id == item.tableId }
      val profile =
        state.defaultDataProfiles.firstOrNull { it.id == item.profileId }
          ?: state.defaultDataProfiles.firstOrNull()
      val mode =
        RepeatRunMode.entries.firstOrNull { it.name.equals(item.runMode, ignoreCase = true) }
          ?: if (table != null) RepeatRunMode.TABLE_ROWS else RepeatRunMode.ONCE_PROFILE
      val failPolicy =
        RepeatFailPolicy.entries.firstOrNull {
          it.name.equals(item.failPolicy, ignoreCase = true)
        } ?: RepeatFailPolicy.SKIP
      val cfg =
        RepeatRunConfig(
          mode = mode,
          profileId = profile?.id,
          tableId = table?.id,
          startRow = if (item.useAllRows) 1 else item.startRow.coerceAtLeast(1),
          endRow = if (item.useAllRows) Int.MAX_VALUE else item.endRow.coerceAtLeast(1),
          generatedCount = item.generatedCount.coerceIn(1, 200),
          untilText = item.untilText,
          failPolicy = failPolicy,
          retryCount = item.retryCount.coerceIn(1, 5),
          clearAppDataBeforeRow = item.clearAppDataBeforeRow,
          clearAppDataPackage = item.clearAppDataPackage,
        )

      val service = PulseAccessibilityService.instance
      val targetPkg =
        item.targetPackage.ifBlank {
          steps.firstOrNull { it.packageName.isNotBlank() }?.packageName.orEmpty()
        }
      if (targetPkg.isNotBlank() && !cfg.clearAppDataBeforeRow) {
        app.packageManager.getLaunchIntentForPackage(targetPkg)?.let { launch ->
          launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          runCatching { app.startActivity(launch) }
        }
      }
      service?.showRecordingHud()

      app.actionRecorder.replaceAllSteps(steps)
      app.actionRecorder.runRepeatSession(
        config = cfg,
        executor = app.actionExecutor,
        context = app,
        profile = profile,
        table = table,
        generatedProfileFactory = { idx -> app.workspaceToolsRepository.buildGeneratedProfile("Generated #$idx") },
        screenContainsTextCheck = { needle -> service?.screenContainsText(needle) == true },
        onLogResult = { log -> app.macroRepository.logExecution(log) },
        onComplete = { summary ->
          CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            app.workspaceToolsRepository.updateScheduleOutcome(
              scheduleId = item.id,
              isEnabled = enabledAfter,
              nextTriggerAtMs = nextTrigger,
              lastRunAtMs = System.currentTimeMillis(),
              lastResult = summary,
            )
          }
        },
        nodeReplayExecutor =
          if (service != null) {
            { step, resolvedText, onHighlightBounds, isPausedCheck ->
              service.replayStepWithWait(step, resolvedText, onHighlightBounds, isPausedCheck)
            }
          } else null,
        onHighlightBounds = { rect -> service?.highlightTargetBounds(rect) },
        runLabelPrefix = "Schedule: ${item.name}",
      )
    }
  }
}

class StopRunReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == GlobalRunLock.ACTION_STOP_ACTIVE_RUN) {
      GlobalRunLock.requestStopActiveRun()
      GlobalRunLock.cancelActiveRunNotification(context)
    }
  }
}
