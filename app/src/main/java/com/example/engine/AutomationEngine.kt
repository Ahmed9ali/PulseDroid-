package com.example.engine

import com.example.data.preferences.WorkspaceToolsRepository
import com.example.data.repository.MacroRepository
import com.example.domain.model.ActionType
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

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
  private val workspaceToolsRepository: WorkspaceToolsRepository? = null,
  private val accountAccessCheck: suspend () -> Boolean = { true },
) {
  val scriptInterpreter = PulseScriptInterpreter(executor)
  private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val runMutex = Mutex()
  private val lastTriggerTimestamps = mutableMapOf<Long, Long>()
  @Volatile private var stopRequested = false

  fun requestStopActiveRun() {
    stopRequested = true
  }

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
      if (!accountAccessCheck()) return@launch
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
      val ctx = executor.appContext
      if (!accountAccessCheck()) {
        val blockedLog =
          ExecutionLog(
            macroId = macro.id,
            macroName = macro.name,
            triggerSummary = triggerSummary,
            status = ExecutionStatus.SKIPPED_CONSTRAINT,
            durationMs = 0L,
            details = "Blocked: 2-day free trial ended — PulseDroid Pro required",
          )
        repository.logExecution(blockedLog)
        _lastRunOutcome.value = blockedLog
        return blockedLog
      }
      if (!GlobalRunLock.tryAcquire("macro_engine", macro.name) { requestStopActiveRun() }) {
        val busyLabel = GlobalRunLock.currentLabel() ?: "another run"
        val busyLog =
          ExecutionLog(
            macroId = macro.id,
            macroName = macro.name,
            triggerSummary = triggerSummary,
            status = ExecutionStatus.PARTIAL,
            durationMs = 0L,
            details = "Skipped: another run is active ($busyLabel)",
          )
        repository.logExecution(busyLog)
        _lastRunOutcome.value = busyLog
        return busyLog
      }
      stopRequested = false
      GlobalRunLock.showActiveRunNotification(ctx, macro.name, "Starting macro…")

      val (constraintsPass, skipReason) =
        executor.checkConstraints(macro.constraints.filter { it.isEnabled })
      if (!constraintsPass) {
        GlobalRunLock.cancelActiveRunNotification(ctx)
        GlobalRunLock.release("macro_engine")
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

      val toolsState = workspaceToolsRepository?.stateFlow?.firstOrNull()
      val runtimeVars = mutableMapOf<String, String>()
      toolsState?.globalVariables?.forEach { runtimeVars[it.name] = it.value }
      macro.localVariables.forEach { runtimeVars[it.name] = it.value }

      val traces = mutableListOf<String>()
      val flags = MacroRunFlags()
      val tablesToAdvance = mutableMapOf<String, Int>()

      try {
        executeMacroInternal(
          macro = macro,
          toolsState = toolsState,
          runtimeVars = runtimeVars,
          traces = traces,
          flags = flags,
          tablesToAdvance = tablesToAdvance,
          depth = 0,
        )
        if (tablesToAdvance.isNotEmpty() && workspaceToolsRepository != null) {
          tablesToAdvance.forEach { (tableId, nextCursor) ->
            workspaceToolsRepository.setTableRowCursor(tableId, nextCursor)
          }
        }
      } finally {
        _runningMacro.value = null
        stopRequested = false
        GlobalRunLock.cancelActiveRunNotification(ctx)
        GlobalRunLock.release("macro_engine")
      }

      if (traces.isEmpty()) {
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

      val status =
        when {
          flags.anyFailure -> ExecutionStatus.FAILED
          flags.anyWarning -> ExecutionStatus.PARTIAL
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

  private data class MacroRunFlags(
    var anyWarning: Boolean = false,
    var anyFailure: Boolean = false,
  )

  private suspend fun executeMacroInternal(
    macro: Macro,
    toolsState: com.example.data.preferences.WorkspaceToolsState?,
    runtimeVars: MutableMap<String, String>,
    traces: MutableList<String>,
    flags: MacroRunFlags,
    tablesToAdvance: MutableMap<String, Int>,
    depth: Int,
  ) {
    if (depth > 5) {
      flags.anyFailure = true
      traces += "Stopped: Run Macro recursion limit (5) reached"
      return
    }
    val activeActions = macro.actions.filter { it.isEnabled }
    if (activeActions.isEmpty()) return

    val boundProfile =
      when (macro.dataSourceType) {
        "PROFILE" -> toolsState?.defaultDataProfiles?.firstOrNull { it.id == macro.dataSourceId }
        else -> null
      }
    val boundTable =
      when (macro.dataSourceType) {
        "TABLE" -> toolsState?.dataTables?.firstOrNull { it.id == macro.dataSourceId }
        else -> null
      }
    val tableRow = boundTable?.rows?.firstOrNull()
    val tableColumns = boundTable?.columns.orEmpty()
    val stepCodec = ActionRecorderEngine()
    val loopCounters = mutableMapOf<Int, Int>()

    var ip = 0
    while (ip in activeActions.indices) {
      if (stopRequested) {
        flags.anyWarning = true
        traces += "Stopped by user"
        return
      }
      val action = activeActions[ip]
      _runningMacro.value =
        RunningMacroBanner(
          macroId = macro.id,
          macroName = macro.name,
          currentStep = ip + 1,
          totalSteps = activeActions.size,
          stepLabel = action.label,
        )
      GlobalRunLock.showActiveRunNotification(
        executor.appContext,
        macro.name,
        "Step ${ip + 1}/${activeActions.size}: ${action.label}",
      )

      when (action.type) {
        ActionType.IF_CONDITION -> {
          val condType = action.params["conditionType"].orEmpty()
          val opA = action.params["operandA"].orEmpty()
          val opB = action.params["operandB"].orEmpty()
          val skipCount = (action.params["skipCount"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
          val passed =
            ExtendedActionHelpers.evaluateCondition(condType, opA, opB, runtimeVars, executor)
          traces += "If $condType -> ${if (passed) "TRUE" else "FALSE (skip $skipCount)"}"
          ip += if (passed) 1 else (1 + skipCount)
          continue
        }
        ActionType.LOOP_REPEAT -> {
          val repeatCount = (action.params["repeatCount"]?.toIntOrNull() ?: 3).coerceIn(1, 50)
          val backSteps = (action.params["backSteps"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
          val untilText =
            ExtendedActionHelpers.interpolateVariables(
              action.params["untilText"].orEmpty(),
              runtimeVars,
            )
          val doneSoFar = loopCounters.getOrDefault(ip, 0) + 1
          val stopForText =
            untilText.isNotBlank() && PulseAccessibilityService.instance?.isTextVisible(untilText) == true
          if (stopForText) {
            loopCounters.remove(ip)
            traces += "Loop stopped: found '$untilText'"
            ip += 1
          } else if (doneSoFar < repeatCount) {
            loopCounters[ip] = doneSoFar
            traces += "Loop ${doneSoFar}/$repeatCount"
            ip = (ip - backSteps).coerceAtLeast(0)
          } else {
            loopCounters.remove(ip)
            traces += "Loop completed ($repeatCount/$repeatCount)"
            ip += 1
          }
          continue
        }
        ActionType.STOP_MACRO -> {
          val msg =
            ExtendedActionHelpers.interpolateVariables(
              action.params["stopMessage"].orEmpty().ifBlank { "Stopped by action" },
              runtimeVars,
            )
          val failStatus = action.params["stopAsFailure"]?.toBooleanStrictOrNull() ?: false
          if (failStatus) flags.anyFailure = true
          traces += "Stop: $msg"
          return
        }
        ActionType.RUN_MACRO -> {
          val targetId = action.params["targetMacroId"]?.toLongOrNull() ?: -1L
          val subMacro = if (targetId > 0L) repository.getMacroById(targetId) else null
          if (subMacro == null) {
            flags.anyWarning = true
            traces += "Run Macro skipped: target not found"
          } else {
            traces += "→ Sub-macro: ${subMacro.name}"
            executeMacroInternal(subMacro, toolsState, runtimeVars, traces, flags, tablesToAdvance, depth + 1)
          }
          ip += 1
          continue
        }
        ActionType.READ_AND_FILL_MY_DATA -> {
          val srcType = action.params["sourceType"].orEmpty().ifBlank { macro.dataSourceType.ifBlank { "TABLE" } }
          val srcId = action.params["sourceId"].orEmpty().ifBlank { macro.dataSourceId }
          val targetMode = action.params["targetMode"].orEmpty().ifBlank { "PLACEHOLDER" }
          val rowMode = action.params["rowMode"].orEmpty().ifBlank { "FIRST" }
          val rowIndex = (action.params["rowIndex"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
          val fallbackToClipboard = action.params["fallbackToClipboard"]?.toBooleanStrictOrNull() ?: false
          val fieldName =
            ExtendedActionHelpers.interpolateVariables(action.params["fieldName"].orEmpty(), runtimeVars)
          val placeholder =
            ExtendedActionHelpers.interpolateVariables(action.params["placeholder"].orEmpty(), runtimeVars)
          val saveVar = action.params["saveToVar"].orEmpty().trim()
          val persistGlobal = action.params["persistGlobal"]?.toBooleanStrictOrNull() ?: false

          val service = PulseAccessibilityService.instance
          if (service == null) {
            flags.anyWarning = true
            traces += "Fill from My Data / Clipboard skipped: Accessibility Service disabled"
          } else if (srcType.equals("CLIPBOARD", ignoreCase = true)) {
            val clip = executor.readClipboardText()
            if (clip.isBlank()) {
              flags.anyWarning = true
              traces += "Fill from Clipboard skipped: clipboard is empty"
            } else {
              val isSecret = SecretVault.isSecretLabel(placeholder)
              val filled =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) {
                  service.inputTextIntoFocusedNode(clip)
                } else {
                  service.inputTextByPlaceholder(placeholder, clip)
                }
              val masked = FieldTypeMapper.maskValue(clip, isSecret)
              if (saveVar.isNotEmpty()) {
                runtimeVars[saveVar] = clip
                if (persistGlobal && !isSecret && workspaceToolsRepository != null) {
                  workspaceToolsRepository.upsertVariable(
                    saveVar,
                    com.example.data.preferences.GlobalVarType.STRING,
                    clip,
                  )
                }
              }
              val targetDesc =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) "focused field"
                else "'$placeholder'"
              if (filled) {
                traces += "Filled $targetDesc from Clipboard ($masked)"
              } else {
                flags.anyWarning = true
                traces += "Input $targetDesc not found on screen"
              }
            }
          } else if (targetMode.equals("AUTO_MATCH", ignoreCase = true)) {
            val fillData = MyDataFillHelper.buildFillMap(toolsState, srcType, srcId, rowMode, rowIndex)
            if (fillData == null) {
              flags.anyFailure = true
              traces += "Fill from My Data failed: source not found or empty"
            } else {
              val (srcName, rowNum, pairs) = fillData
              if (rowMode.equals("NEXT_ROW", ignoreCase = true) && rowNum != null && toolsState != null) {
                toolsState.dataTables.firstOrNull { it.id == srcId || it.name.equals(srcId, ignoreCase = true) }?.let { tbl ->
                  tablesToAdvance.putIfAbsent(tbl.id, MyDataFillHelper.nextCursorAfter(tbl, rowNum))
                }
              }
              val (count, labels) = service.fillAllFieldsFromMyData(pairs)
              val rowTag = if (rowNum != null) " (row $rowNum)" else ""
              if (count == 0) {
                flags.anyWarning = true
                traces += "No matching inputs on screen for $srcName$rowTag"
              } else {
                traces += "Filled $count input(s) from $srcName$rowTag: ${labels.joinToString(", ")}"
              }
            }
          } else {
            val entry =
              MyDataFillHelper.resolveSingleEntry(
                toolsState = toolsState,
                sourceType = srcType,
                sourceId = srcId,
                fieldName = fieldName.ifBlank { placeholder },
                rowMode = rowMode,
                rowIndexOneBased = rowIndex,
              )
            val fallbackClip =
              if (fallbackToClipboard && (entry == null || entry.rawValue.isBlank())) {
                executor.readClipboardText()
              } else ""

            if ((entry == null || entry.rawValue.isBlank()) && fallbackClip.isNotBlank()) {
              val targetLabel = placeholder.ifBlank { fieldName }
              val isSecret = entry?.isSecret == true || SecretVault.isSecretLabel(targetLabel)
              val filled =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) {
                  service.inputTextIntoFocusedNode(fallbackClip)
                } else {
                  service.inputTextByPlaceholder(targetLabel, fallbackClip)
                }
              val masked = FieldTypeMapper.maskValue(fallbackClip, isSecret)
              if (saveVar.isNotEmpty()) {
                runtimeVars[saveVar] = fallbackClip
                if (persistGlobal && !isSecret && workspaceToolsRepository != null) {
                  workspaceToolsRepository.upsertVariable(
                    saveVar,
                    com.example.data.preferences.GlobalVarType.STRING,
                    fallbackClip,
                  )
                }
              }
              val targetDesc =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) "focused field"
                else "'$targetLabel'"
              if (filled) {
                traces += "Filled $targetDesc from Clipboard fallback ($masked)"
              } else {
                flags.anyWarning = true
                traces += "Input $targetDesc not found on screen"
              }
            } else if (entry == null) {
              flags.anyFailure = true
              traces += "My Data field '${fieldName.ifBlank { placeholder }}' not found"
            } else if (entry.rawValue.isBlank()) {
              flags.anyWarning = true
              traces += "My Data field '${entry.fieldLabel}' is empty"
            } else {
              val plain = SecretVault.decryptIfEncrypted(entry.rawValue)
              val filled =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) {
                  service.inputTextIntoFocusedNode(plain)
                } else {
                  service.inputTextByPlaceholder(placeholder.ifBlank { entry.fieldLabel }, plain)
                }
              val masked = FieldTypeMapper.maskValue(plain, entry.isSecret)
              if (saveVar.isNotEmpty()) {
                runtimeVars[saveVar] = plain
                if (persistGlobal && !entry.isSecret && workspaceToolsRepository != null) {
                  workspaceToolsRepository.upsertVariable(
                    saveVar,
                    com.example.data.preferences.GlobalVarType.STRING,
                    plain,
                  )
                }
              }
              val targetDesc =
                if (targetMode.equals("FOCUSED", ignoreCase = true)) "focused field"
                else "'${placeholder.ifBlank { entry.fieldLabel }}'"
              if (rowMode.equals("NEXT_ROW", ignoreCase = true) && entry.rowNumberOneBased != null && toolsState != null) {
                toolsState.dataTables.firstOrNull { it.id == srcId || it.name.equals(srcId, ignoreCase = true) }?.let { tbl ->
                  tablesToAdvance.putIfAbsent(tbl.id, MyDataFillHelper.nextCursorAfter(tbl, entry.rowNumberOneBased))
                }
              }
              if (filled) {
                traces += "Filled $targetDesc from ${entry.sourceName}.${entry.fieldLabel} ($masked)"
              } else {
                flags.anyWarning = true
                traces += "Input $targetDesc not found on screen"
              }
            }
          }
          ip += 1
          continue
        }
        else -> Unit
      }

      // Resolve {{var}} placeholders and current variable value for SET_VARIABLE.
      val interpolatedParams =
        action.params.mapValues { (k, v) ->
          if (action.type == ActionType.SET_VARIABLE && k == "varName") v
          else ExtendedActionHelpers.interpolateVariables(v, runtimeVars)
        }.toMutableMap()
      if (action.type == ActionType.SET_VARIABLE) {
        val vName = action.params["varName"].orEmpty().trim()
        interpolatedParams["currentValue"] = runtimeVars[vName].orEmpty()
      }
      var actionToRun = action.copy(params = interpolatedParams)

      if (action.type == ActionType.INPUT_TEXT && (boundProfile != null || boundTable != null)) {
        val step = stepCodec.fromMacroActions(listOf(actionToRun)).firstOrNull()
        val resolvedRaw =
          if (step != null) {
            FieldTypeMapper.resolveValueFromRow(step, tableRow, tableColumns, boundProfile)
          } else null
        if (!resolvedRaw.isNullOrEmpty()) {
          val matchedCol =
            if (step != null && tableColumns.isNotEmpty()) {
              FieldTypeMapper.findMatchingColumn(step, tableColumns)
            } else null
          val secret =
            (step?.isSecret == true) ||
              (step?.resolvedFieldType?.isSecret == true) ||
              SecretVault.isEncrypted(resolvedRaw) ||
              (matchedCol != null && boundTable != null && SecretVault.isSecretColumn(boundTable, matchedCol)) ||
              (step != null && step.customFieldName.isNotBlank() && SecretVault.isSecretLabel(step.customFieldName))
          val plainForTyping = SecretVault.decryptIfEncrypted(resolvedRaw)
          val nextParams = actionToRun.params.toMutableMap()
          nextParams["text"] = plainForTyping
          if (secret) nextParams["isSecret"] = "true"
          actionToRun = actionToRun.copy(params = nextParams)
        }
      }

      val onFailPolicy = action.params["onFail"].orEmpty().ifBlank { "SKIP" }.uppercase()
      val maxRetries = (action.params["onFailRetryCount"]?.toIntOrNull() ?: 2).coerceIn(1, 5)
      val jumpTargetOneBased = action.params["onFailJumpStep"]?.toIntOrNull() ?: -1
      val stepTimeoutMs = action.params["stepTimeoutMs"]?.toLongOrNull()?.takeIf { it > 0L }?.coerceIn(500L, 180_000L)
      val maxAttempts = if (onFailPolicy == "RETRY") 1 + maxRetries else 1

      var outcome: ActionOutcome? = null
      var attempt = 0
      while (attempt < maxAttempts) {
        if (stopRequested) {
          flags.anyWarning = true
          traces += "Stopped by user"
          return
        }
        attempt += 1
        outcome =
          if (stepTimeoutMs != null) {
            withTimeoutOrNull(stepTimeoutMs) {
              executor.executeAction(actionToRun) { scriptCode -> scriptInterpreter.execute(scriptCode) }
            } ?: ActionOutcome(
              executed = false,
              partialWarning = false,
              message = "${action.label} timed out after ${stepTimeoutMs / 1000}s",
            )
          } else {
            executor.executeAction(actionToRun) { scriptCode -> scriptInterpreter.execute(scriptCode) }
          }
        if (outcome.executed || attempt >= maxAttempts) break
        traces += "Retry $attempt/$maxRetries for ${action.label}"
        delay(350L)
      }
      val finalOutcome = outcome ?: ActionOutcome(executed = false, message = "${action.label} did not run")
      if (finalOutcome.varUpdates.isNotEmpty()) {
        runtimeVars.putAll(finalOutcome.varUpdates)
        if (action.params["persistGlobal"]?.toBooleanStrictOrNull() == true && workspaceToolsRepository != null) {
          finalOutcome.varUpdates.forEach { (k, v) ->
            workspaceToolsRepository.upsertVariable(
              k,
              com.example.data.preferences.GlobalVarType.STRING,
              v,
            )
          }
        }
      }
      traces += finalOutcome.message
      if (finalOutcome.executed) {
        ip += 1
      } else {
        when (onFailPolicy) {
          "STOP" -> {
            flags.anyFailure = true
            traces += "Stopped on failure at step ${ip + 1}"
            return
          }
          "JUMP" -> {
            flags.anyWarning = true
            val targetIdx = jumpTargetOneBased - 1
            if (targetIdx in activeActions.indices) {
              traces += "Jump on fail → step $jumpTargetOneBased"
              ip = targetIdx
            } else {
              ip += 1
            }
          }
          else -> {
            if (finalOutcome.partialWarning) flags.anyWarning = true else flags.anyFailure = true
            ip += 1
          }
        }
      }
    }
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
