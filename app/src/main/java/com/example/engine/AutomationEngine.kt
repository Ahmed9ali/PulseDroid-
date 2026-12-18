package com.example.engine

import com.example.data.repository.MacroRepository
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RunningMacroBanner(
  val macroId: Long,
  val macroName: String,
  val currentStep: Int,
  val totalSteps: Int,
  val stepLabel: String,
)

class AutomationEngine(
  private val repository: MacroRepository,
  val executor: SystemActionExecutor,
) {
  val scriptInterpreter = PulseScriptInterpreter(executor)
  private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val runMutex = Mutex()
  private val lastTriggerTimestamps = mutableMapOf<Long, Long>()

  private val _runningMacro = MutableStateFlow<RunningMacroBanner?>(null)
  val runningMacro: StateFlow<RunningMacroBanner?> = _runningMacro.asStateFlow()

  private val _lastRunOutcome = MutableStateFlow<ExecutionLog?>(null)
  val lastRunOutcome: StateFlow<ExecutionLog?> = _lastRunOutcome.asStateFlow()

  fun dispatchTrigger(
    type: TriggerType,
    payload: Map<String, String> = emptyMap(),
    summary: String = type.title,
  ) {
    engineScope.launch {
      val enabled = repository.getEnabledMacros()
      val matching = enabled.filter { macro -> macro.triggers.any { matchesTrigger(it, type, payload) } }
      for (macro in matching) {
        val now = System.currentTimeMillis()
        val last = lastTriggerTimestamps[macro.id] ?: 0L
        if (now - last < 1500L) continue // debounce burst system broadcasts
        lastTriggerTimestamps[macro.id] = now
        executeMacro(macro, triggerSummary = summary)
      }
    }
  }

  fun runMacroById(macroId: Long, triggerSummary: String = "Manual / Quick Run") {
    engineScope.launch {
      val macro = repository.getMacroById(macroId) ?: return@launch
      executeMacro(macro, triggerSummary = triggerSummary)
    }
  }

  suspend fun executeMacro(macro: Macro, triggerSummary: String): ExecutionLog =
    runMutex.withLock {
      val startedAt = System.currentTimeMillis()
      val (constraintsPass, skipReason) =
        executor.checkConstraints(macro.constraints.filter { it.isEnabled })
      if (!constraintsPass) {
        val skippedLog =
          ExecutionLog(
            macroId = macro.id,
            macroName = macro.name,
            triggerSummary = triggerSummary,
            status = ExecutionStatus.SKIPPED_CONSTRAINT,
            durationMs = System.currentTimeMillis() - startedAt,
            details = skipReason ?: "Constraint condition not met",
          )
        repository.logExecution(skippedLog)
        _lastRunOutcome.value = skippedLog
        return skippedLog
      }

      val activeActions = macro.actions.filter { it.isEnabled }
      if (activeActions.isEmpty()) {
        val emptyLog =
          ExecutionLog(
            macroId = macro.id,
            macroName = macro.name,
            triggerSummary = triggerSummary,
            status = ExecutionStatus.PARTIAL,
            durationMs = System.currentTimeMillis() - startedAt,
            details =
              if (macro.actions.isEmpty()) "Macro has no actions configured"
              else "All macro actions are disabled",
          )
        repository.logExecution(emptyLog)
        _lastRunOutcome.value = emptyLog
        return emptyLog
      }

      val traces = mutableListOf<String>()
      var anyWarning = false
      var anyFailure = false

      try {
        activeActions.forEachIndexed { index, action ->
          _runningMacro.value =
            RunningMacroBanner(
              macroId = macro.id,
              macroName = macro.name,
              currentStep = index + 1,
              totalSteps = activeActions.size,
              stepLabel = action.label,
            )
          val outcome =
            executor.executeAction(action) { scriptCode -> scriptInterpreter.execute(scriptCode) }
          traces += outcome.message
          if (outcome.partialWarning) anyWarning = true
          if (!outcome.executed && !outcome.partialWarning) anyFailure = true
        }
      } finally {
        _runningMacro.value = null
      }

      val status =
        when {
          anyFailure -> ExecutionStatus.FAILED
          anyWarning -> ExecutionStatus.PARTIAL
          else -> ExecutionStatus.SUCCESS
        }

      if (macro.id > 0L) {
        repository.recordMacroRun(macro.id)
      }

      val finalLog =
        ExecutionLog(
          macroId = macro.id,
          macroName = macro.name,
          triggerSummary = triggerSummary,
          status = status,
          durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
          details = traces.joinToString(" • "),
        )
      repository.logExecution(finalLog)
      _lastRunOutcome.value = finalLog
      finalLog
    }

  private fun matchesTrigger(
    trigger: MacroTrigger,
    eventType: TriggerType,
    payload: Map<String, String>,
  ): Boolean {
    if (!trigger.isEnabled || trigger.type != eventType) return false
    return when (eventType) {
      TriggerType.BATTERY_LEVEL -> {
        val level = payload["level"]?.toIntOrNull() ?: return false
        val threshold = trigger.params["threshold"]?.toIntOrNull() ?: 20
        val mode = trigger.params["mode"] ?: "BELOW"
        if (mode == "ABOVE") level >= threshold else level <= threshold
      }
      TriggerType.CHARGING_STATE -> {
        val expected = trigger.params["charging"]?.toBooleanStrictOrNull() ?: true
        val actual = payload["charging"]?.toBooleanStrictOrNull() ?: return false
        expected == actual
      }
      TriggerType.WIFI_STATE -> {
        val expected = trigger.params["connected"]?.toBooleanStrictOrNull() ?: true
        val actual = payload["connected"]?.toBooleanStrictOrNull() ?: return false
        expected == actual
      }
      TriggerType.SCREEN_STATE -> {
        val expected = trigger.params["state"] ?: "ON"
        val actual = payload["state"] ?: return false
        expected.equals(actual, ignoreCase = true)
      }
      TriggerType.APP_LAUNCHED -> {
        val targetPkg = trigger.params["packageName"].orEmpty()
        val actualPkg = payload["packageName"].orEmpty()
        targetPkg.isBlank() || actualPkg.contains(targetPkg, ignoreCase = true)
      }
      TriggerType.NOTIFICATION_RECEIVED -> {
        val filter = trigger.params["contains"].orEmpty()
        val text = payload["text"].orEmpty()
        filter.isBlank() || text.contains(filter, ignoreCase = true)
      }
      TriggerType.HEADSET_PLUG -> {
        val expected = trigger.params["plugged"]?.toBooleanStrictOrNull() ?: true
        val actual = payload["plugged"]?.toBooleanStrictOrNull() ?: return false
        expected == actual
      }
      TriggerType.TIME_INTERVAL -> {
        val targetHour = trigger.params["hour"]?.toIntOrNull()
        val targetMinute = trigger.params["minute"]?.toIntOrNull()
        val targetSecond = trigger.params["second"]?.toIntOrNull() ?: 0
        val isClockSchedule =
          trigger.params["scheduleMode"] == "CLOCK" || (targetHour != null && targetMinute != null)
        if (isClockSchedule) {
          if (payload["scheduleMode"] != "CLOCK") return false
          val nowHour = payload["hour"]?.toIntOrNull() ?: return false
          val nowMinute = payload["minute"]?.toIntOrNull() ?: return false
          val nowSecond = payload["second"]?.toIntOrNull() ?: 0
          nowHour == (targetHour ?: 0) &&
            nowMinute == (targetMinute ?: 0) &&
            nowSecond == targetSecond
        } else {
          if (payload["scheduleMode"] == "CLOCK") return false
          val elapsedMinutes = payload["elapsedMinutes"]?.toIntOrNull() ?: return true
          val target =
            (trigger.params["intervalMinutes"]?.toIntOrNull()
                ?: trigger.params["minutes"]?.toIntOrNull()
                ?: 60)
              .coerceAtLeast(1)
          elapsedMinutes % target == 0
        }
      }
      TriggerType.SHAKE_DEVICE, TriggerType.MANUAL_QUICK -> true
    }
  }
}
