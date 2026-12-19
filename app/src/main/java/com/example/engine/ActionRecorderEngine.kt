package com.example.engine

import android.content.Context
import android.graphics.Rect
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataProfile
import com.example.domain.model.ActionType
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RecordedStepKind(val title: String) {
  TAP("Screen Tap"),
  LONG_PRESS("Long Press"),
  SWIPE("Screen Swipe"),
  CLICK_TEXT("Click UI Element"),
  INPUT_TEXT("Type Text"),
  APP_SWITCH("Open App"),
  WAIT_FOR_ELEMENT("Wait for Element"),
  FIXED_DELAY("Fixed Delay"),
  PAUSE_FOR_USER("Pause for User"),
  SYSTEM_ACTION("System Action"),
  CLEAR_APP_DATA("Clear App Data"),
  IF_EXISTS_CLICK("If Exists, Click"),
  AIRPLANE_MODE("Airplane Mode"),
  WAIT_FOR_NETWORK("Wait for Network"),
  WAIT_FOR_OTP("Wait for OTP"),
}

enum class RecorderPhase {
  IDLE,
  RECORDING,
  PAUSED,
  SAVING,
  REPLAYING,
}

data class RecordedStep(
  val id: String = UUID.randomUUID().toString(),
  val kind: RecordedStepKind,
  val label: String,
  val summary: String,
  val delayBeforeMs: Long = 0L,
  val params: Map<String, String> = emptyMap(),
  val normX: Float? = null,
  val normY: Float? = null,
  val normEndX: Float? = null,
  val normEndY: Float? = null,
  val timestamp: Long = System.currentTimeMillis(),
  val fieldType: String = FieldType.UNKNOWN.key,
  val viewId: String = "",
  val hint: String = "",
  val contentDescription: String = "",
  val className: String = "",
  val editableIndex: Int = -1,
  val boundsHint: String = "",
  val verified: Boolean = true,
  val isSecret: Boolean = false,
  val timeoutMs: Long = DEFAULT_STEP_TIMEOUT_MS,
  val customFieldName: String = "",
  val fixedValue: String = "",
  val packageName: String = "",
  // Phase 2 fields (backward-compatible defaults)
  val columnMapping: String = "",
  val onFail: String = StepOnFail.STOP.name,
  val onFailRetryCount: Int = 2,
  val onFailJumpStepIndex: Int = -1,
  val enabled: Boolean = true,
  val waitText: String = "",
  val fixedDelayMs: Long = 1_000L,
  val pauseMessage: String = "Complete captcha/OTP, then tap Continue",
  val systemActionType: String = "",
  // Phase 3 fields (backward-compatible defaults)
  val clearAppDataPackage: String = "",
  val airplaneModeEnabled: Boolean = true,
  val otpPackageFilter: String = "",
  val otpRegex: String = OtpExtractor.DEFAULT_OTP_REGEX,
  val pauseTimeoutMs: Long = 0L,
  val pauseOnTimeout: String = "STOP",
) {
  companion object {
    const val DEFAULT_STEP_TIMEOUT_MS: Long = 8_000L

    fun encodeBounds(rect: Rect?): String {
      if (rect == null || rect.isEmpty) return ""
      return "${rect.left},${rect.top},${rect.right},${rect.bottom}"
    }

    fun decodeBounds(encoded: String): Rect? {
      if (encoded.isBlank()) return null
      val parts = encoded.split(',').mapNotNull { it.trim().toIntOrNull() }
      if (parts.size != 4) return null
      val rect = Rect(parts[0], parts[1], parts[2], parts[3])
      return if (rect.isEmpty) null else rect
    }
  }

  val resolvedFieldType: FieldType
    get() = FieldType.fromKey(fieldType)

  val resolvedOnFail: StepOnFail
    get() = StepOnFail.fromName(onFail)

  val displayLabel: String
    get() =
      when {
        isSecret || resolvedFieldType.isSecret ->
          "${if (resolvedFieldType != FieldType.UNKNOWN) resolvedFieldType.label else "Secret"} field"
        else -> label
      }

  val selectorSummary: String
    get() =
      when {
        kind == RecordedStepKind.WAIT_FOR_ELEMENT ->
          when {
            viewId.isNotBlank() -> viewId.substringAfterLast('/')
            waitText.isNotBlank() -> "text: $waitText"
            hint.isNotBlank() -> "hint: $hint"
            else -> summary
          }
        kind == RecordedStepKind.FIXED_DELAY -> "${fixedDelayMs}ms pause"
        kind == RecordedStepKind.PAUSE_FOR_USER -> pauseMessage
        kind == RecordedStepKind.SYSTEM_ACTION ->
          systemActionType.ifBlank { params["systemActionType"].orEmpty() }.ifBlank { summary }
        kind == RecordedStepKind.CLEAR_APP_DATA ->
          clearAppDataPackage.ifBlank { packageName }.ifBlank { summary }
        kind == RecordedStepKind.IF_EXISTS_CLICK ->
          when {
            viewId.isNotBlank() -> viewId.substringAfterLast('/')
            waitText.isNotBlank() -> "if exists: $waitText"
            hint.isNotBlank() -> "hint: $hint"
            else -> summary
          }
        kind == RecordedStepKind.AIRPLANE_MODE ->
          if (airplaneModeEnabled) "Airplane Mode ON" else "Airplane Mode OFF"
        kind == RecordedStepKind.WAIT_FOR_NETWORK ->
          "Wait up to ${timeoutMs / 1000L}s for network"
        kind == RecordedStepKind.WAIT_FOR_OTP ->
          "OTP${if (otpPackageFilter.isNotBlank()) " from ${otpPackageFilter.substringAfterLast('.')}" else " from any notification"}"
        viewId.isNotBlank() -> viewId.substringAfterLast('/')
        hint.isNotBlank() -> "hint: $hint"
        contentDescription.isNotBlank() -> "desc: $contentDescription"
        className.isNotBlank() && editableIndex >= 0 ->
          "${className.substringAfterLast('.')} #$editableIndex"
        else -> summary
      }
}

data class PlaybackCursorState(
  val stepIndex: Int,
  val totalSteps: Int,
  val stepLabel: String,
  val normX: Float?,
  val normY: Float?,
  val isSwipe: Boolean = false,
  val normEndX: Float? = null,
  val normEndY: Float? = null,
)

data class ReplayFailureInfo(
  val stepIndex: Int,
  val stepLabel: String,
  val reason: String,
)

data class StepReplayResult(
  val succeeded: Boolean,
  val usedFallbackCoords: Boolean = false,
  val message: String,
)

class ActionRecorderEngine {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var playbackJob: Job? = null
  private var lastEventTimeMs: Long = 0L

  private val _phase = MutableStateFlow(RecorderPhase.IDLE)
  val phase: StateFlow<RecorderPhase> = _phase.asStateFlow()

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _isPaused = MutableStateFlow(false)
  val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

  private val _recordedSteps = MutableStateFlow<List<RecordedStep>>(emptyList())
  val recordedSteps: StateFlow<List<RecordedStep>> = _recordedSteps.asStateFlow()

  private val _isReplaying = MutableStateFlow(false)
  val isReplaying: StateFlow<Boolean> = _isReplaying.asStateFlow()

  private val _playbackCursor = MutableStateFlow<PlaybackCursorState?>(null)
  val playbackCursor: StateFlow<PlaybackCursorState?> = _playbackCursor.asStateFlow()

  private val _replayFailure = MutableStateFlow<ReplayFailureInfo?>(null)
  val replayFailure: StateFlow<ReplayFailureInfo?> = _replayFailure.asStateFlow()

  private val _targetPackage = MutableStateFlow<String?>(null)
  val targetPackage: StateFlow<String?> = _targetPackage.asStateFlow()

  private val _selectedProfileId = MutableStateFlow<String?>(null)
  val selectedProfileId: StateFlow<String?> = _selectedProfileId.asStateFlow()

  private val _repickStepId = MutableStateFlow<String?>(null)
  val repickStepId: StateFlow<String?> = _repickStepId.asStateFlow()

  private val _hudVisible = MutableStateFlow(false)
  val hudVisible: StateFlow<Boolean> = _hudVisible.asStateFlow()

  private val _pendingSavePrompt = MutableStateFlow(false)
  val pendingSavePrompt: StateFlow<Boolean> = _pendingSavePrompt.asStateFlow()

  private val _rowProgressText = MutableStateFlow<String?>(null)
  val rowProgressText: StateFlow<String?> = _rowProgressText.asStateFlow()

  private val _rowResults = MutableStateFlow<List<RowRunResult>>(emptyList())
  val rowResults: StateFlow<List<RowRunResult>> = _rowResults.asStateFlow()

  private val _lastRepeatConfig = MutableStateFlow<RepeatRunConfig?>(null)
  val lastRepeatConfig: StateFlow<RepeatRunConfig?> = _lastRepeatConfig.asStateFlow()

  private val _isWaitingForUser = MutableStateFlow(false)
  val isWaitingForUser: StateFlow<Boolean> = _isWaitingForUser.asStateFlow()

  private val _userPauseMessage = MutableStateFlow("")
  val userPauseMessage: StateFlow<String> = _userPauseMessage.asStateFlow()

  @Volatile private var userContinueFlag = false

  fun continueFromUserPause() {
    userContinueFlag = true
    _isWaitingForUser.value = false
  }

  fun clearRowResults() {
    _rowResults.value = emptyList()
  }

  fun setSelectedProfileId(profileId: String?) {
    _selectedProfileId.value = profileId
  }

  fun startRecording(clearPrevious: Boolean = false, targetPackage: String? = null) {
    if (clearPrevious) {
      _recordedSteps.value = emptyList()
    }
    _replayFailure.value = null
    _repickStepId.value = null
    _pendingSavePrompt.value = false
    _targetPackage.value = targetPackage
    lastEventTimeMs = System.currentTimeMillis()
    _isPaused.value = false
    _isRecording.value = true
    _phase.value = RecorderPhase.RECORDING
    _hudVisible.value = true
  }

  fun pause() {
    when (_phase.value) {
      RecorderPhase.RECORDING -> {
        _isPaused.value = true
        _phase.value = RecorderPhase.PAUSED
      }
      RecorderPhase.REPLAYING -> {
        _isPaused.value = true
      }
      else -> Unit
    }
  }

  fun resume() {
    when (_phase.value) {
      RecorderPhase.PAUSED -> {
        _isPaused.value = false
        lastEventTimeMs = System.currentTimeMillis()
        _phase.value = RecorderPhase.RECORDING
      }
      RecorderPhase.REPLAYING -> {
        _isPaused.value = false
      }
      else -> Unit
    }
  }

  fun togglePause() {
    if (_isPaused.value) resume() else pause()
  }

  fun stopRecording() {
    _isRecording.value = false
    _isPaused.value = false
    _repickStepId.value = null
    _phase.value = RecorderPhase.IDLE
    _hudVisible.value = false
  }

  fun beginSaving() {
    if (_recordedSteps.value.isEmpty()) return
    _isRecording.value = false
    _isPaused.value = false
    _repickStepId.value = null
    _phase.value = RecorderPhase.SAVING
    _pendingSavePrompt.value = true
  }

  fun finishSaving() {
    _pendingSavePrompt.value = false
    _phase.value = RecorderPhase.IDLE
    _hudVisible.value = false
  }

  fun cancelRecording() {
    _isRecording.value = false
    _isPaused.value = false
    _repickStepId.value = null
    _pendingSavePrompt.value = false
    _replayFailure.value = null
    _phase.value = RecorderPhase.IDLE
    _hudVisible.value = false
  }

  fun setHudVisible(visible: Boolean) {
    _hudVisible.value = visible
  }

  fun consumePendingSavePrompt() {
    _pendingSavePrompt.value = false
  }

  fun clearSteps() {
    _recordedSteps.value = emptyList()
    _replayFailure.value = null
    lastEventTimeMs = 0L
  }

  fun removeStep(id: String) {
    _recordedSteps.value = _recordedSteps.value.filterNot { it.id == id }
    if (_repickStepId.value == id) {
      _repickStepId.value = null
    }
  }

  fun updateStep(id: String, transform: (RecordedStep) -> RecordedStep) {
    _recordedSteps.value =
      _recordedSteps.value.map { step -> if (step.id == id) transform(step) else step }
  }

  fun assignFieldType(
    stepId: String,
    fieldType: FieldType,
    customFieldName: String = "",
    fixedValue: String = "",
  ) {
    updateStep(stepId) { step ->
      val isSecret = fieldType.isSecret || step.isSecret
      val cleanLabel =
        when {
          fieldType == FieldType.CUSTOM && customFieldName.isNotBlank() ->
            "Type ${customFieldName.trim()}"
          fieldType != FieldType.UNKNOWN -> "Type ${fieldType.label}"
          else -> step.label
        }
      val sanitizedParams = step.params.toMutableMap()
      sanitizedParams["fieldType"] = fieldType.key
      if (isSecret) {
        sanitizedParams.remove("text")
        sanitizedParams["isSecret"] = "true"
      }
      if (customFieldName.isNotBlank()) {
        sanitizedParams["customFieldName"] = customFieldName.trim()
      } else {
        sanitizedParams.remove("customFieldName")
      }
      if (fixedValue.isNotBlank()) {
        sanitizedParams["fixedValue"] = fixedValue
      } else {
        sanitizedParams.remove("fixedValue")
      }
      step.copy(
        label = cleanLabel,
        fieldType = fieldType.key,
        isSecret = isSecret,
        customFieldName = customFieldName.trim(),
        fixedValue = fixedValue,
        params = sanitizedParams,
      )
    }
  }

  fun updateStepTimeout(stepId: String, timeoutMs: Long) {
    val safe = timeoutMs.coerceIn(1_000L, 60_000L)
    updateStep(stepId) { step ->
      step.copy(
        timeoutMs = safe,
        params = step.params + ("timeoutMs" to safe.toString()),
      )
    }
  }

  fun beginRepickStep(stepId: String) {
    _repickStepId.value = stepId
  }

  fun cancelRepickStep() {
    _repickStepId.value = null
  }

  fun completeRepickStep(
    stepId: String,
    viewId: String,
    hint: String,
    contentDescription: String,
    className: String,
    editableIndex: Int,
    boundsHint: String,
    packageName: String,
    verified: Boolean,
    x: Int?,
    y: Int?,
    targetText: String = "",
  ) {
    updateStep(stepId) { step ->
      val updatedParams = step.params.toMutableMap()
      if (viewId.isNotBlank()) updatedParams["viewId"] = viewId else updatedParams.remove("viewId")
      if (hint.isNotBlank()) updatedParams["hint"] = hint else updatedParams.remove("hint")
      if (contentDescription.isNotBlank()) updatedParams["contentDescription"] = contentDescription
      if (className.isNotBlank()) updatedParams["className"] = className
      if (editableIndex >= 0) updatedParams["editableIndex"] = editableIndex.toString()
      if (targetText.isNotBlank()) updatedParams["targetText"] = targetText
      if (x != null && y != null) {
        updatedParams["x"] = x.toString()
        updatedParams["y"] = y.toString()
      }
      step.copy(
        viewId = viewId,
        hint = hint,
        contentDescription = contentDescription,
        className = className,
        editableIndex = editableIndex,
        boundsHint = boundsHint,
        packageName = packageName.ifBlank { step.packageName },
        verified = verified,
        params = updatedParams,
      )
    }
    _repickStepId.value = null
  }

  fun clearReplayFailure() {
    _replayFailure.value = null
  }

  fun replaceAllSteps(newSteps: List<RecordedStep>) {
    _recordedSteps.value = newSteps
    _replayFailure.value = null
  }

  fun reorderStep(fromIndex: Int, toIndex: Int) {
    val list = _recordedSteps.value.toMutableList()
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
    val moved = list.removeAt(fromIndex)
    list.add(toIndex, moved)
    _recordedSteps.value = list
  }

  fun duplicateStep(stepId: String) {
    val list = _recordedSteps.value.toMutableList()
    val idx = list.indexOfFirst { it.id == stepId }
    if (idx < 0) return
    val original = list[idx]
    val copy = original.copy(id = UUID.randomUUID().toString(), timestamp = System.currentTimeMillis())
    list.add(idx + 1, copy)
    _recordedSteps.value = list
  }

  fun insertStepAt(index: Int, step: RecordedStep) {
    val list = _recordedSteps.value.toMutableList()
    val safeIndex = index.coerceIn(0, list.size)
    list.add(safeIndex, step)
    _recordedSteps.value = list
  }

  fun toggleStepEnabled(stepId: String) {
    updateStep(stepId) { it.copy(enabled = !it.enabled) }
  }

  fun updateStepConfig(
    stepId: String,
    label: String? = null,
    fieldType: FieldType? = null,
    customFieldName: String? = null,
    fixedValue: String? = null,
    columnMapping: String? = null,
    viewId: String? = null,
    hint: String? = null,
    waitText: String? = null,
    fixedDelayMs: Long? = null,
    pauseMessage: String? = null,
    systemActionType: String? = null,
    timeoutMs: Long? = null,
    onFail: StepOnFail? = null,
    onFailRetryCount: Int? = null,
    onFailJumpStepIndex: Int? = null,
    enabled: Boolean? = null,
    clearAppDataPackage: String? = null,
    airplaneModeEnabled: Boolean? = null,
    otpPackageFilter: String? = null,
    otpRegex: String? = null,
    pauseTimeoutMs: Long? = null,
    pauseOnTimeout: String? = null,
  ) {
    updateStep(stepId) { step ->
      val nextFt = fieldType ?: step.resolvedFieldType
      val isSecret = nextFt.isSecret || step.isSecret
      val nextViewId = viewId ?: step.viewId
      val nextHint = hint ?: step.hint
      val nextCustom = customFieldName?.trim() ?: step.customFieldName
      val nextFixed = fixedValue ?: step.fixedValue
      val nextCol = columnMapping?.trim() ?: step.columnMapping
      val nextTimeout = timeoutMs?.coerceIn(500L, 120_000L) ?: step.timeoutMs
      val nextOnFail = onFail?.name ?: step.onFail
      val nextRetry = onFailRetryCount?.coerceIn(1, 10) ?: step.onFailRetryCount
      val nextJump = onFailJumpStepIndex ?: step.onFailJumpStepIndex
      val nextEnabled = enabled ?: step.enabled
      val nextWaitText = waitText ?: step.waitText
      val nextFixedDelay = fixedDelayMs?.coerceIn(50L, 120_000L) ?: step.fixedDelayMs
      val nextPauseMsg = pauseMessage ?: step.pauseMessage
      val nextSysType = systemActionType ?: step.systemActionType
      val nextClearPkg = clearAppDataPackage?.trim() ?: step.clearAppDataPackage
      val nextAirplane = airplaneModeEnabled ?: step.airplaneModeEnabled
      val nextOtpPkg = otpPackageFilter?.trim() ?: step.otpPackageFilter
      val nextOtpRegex = otpRegex?.takeIf { it.isNotBlank() } ?: step.otpRegex
      val nextPauseTimeout = pauseTimeoutMs?.coerceIn(0L, 600_000L) ?: step.pauseTimeoutMs
      val nextPauseOnTimeout =
        pauseOnTimeout?.uppercase()?.takeIf { it == "STOP" || it == "SKIP" } ?: step.pauseOnTimeout

      val updatedParams = step.params.toMutableMap()
      updatedParams["fieldType"] = nextFt.key
      updatedParams["timeoutMs"] = nextTimeout.toString()
      if (nextViewId.isNotBlank()) updatedParams["viewId"] = nextViewId else updatedParams.remove("viewId")
      if (nextHint.isNotBlank()) updatedParams["hint"] = nextHint else updatedParams.remove("hint")
      if (nextCustom.isNotBlank()) updatedParams["customFieldName"] = nextCustom else updatedParams.remove("customFieldName")
      if (nextFixed.isNotBlank() && !isSecret) updatedParams["fixedValue"] = nextFixed
      else if (nextFixed.isBlank()) updatedParams.remove("fixedValue")
      if (nextCol.isNotBlank()) updatedParams["columnMapping"] = nextCol else updatedParams.remove("columnMapping")
      if (nextWaitText.isNotBlank()) updatedParams["targetText"] = nextWaitText
      if (nextSysType.isNotBlank()) updatedParams["systemActionType"] = nextSysType
      if (nextClearPkg.isNotBlank()) updatedParams["packageName"] = nextClearPkg
      if (step.kind == RecordedStepKind.AIRPLANE_MODE) {
        updatedParams["airplaneModeEnabled"] = nextAirplane.toString()
      }
      if (step.kind == RecordedStepKind.WAIT_FOR_OTP) {
        updatedParams["otpPackageFilter"] = nextOtpPkg
        updatedParams["otpRegex"] = nextOtpRegex
        updatedParams["isSecret"] = "true"
        updatedParams.remove("text")
        updatedParams.remove("fixedValue")
      }
      if (step.kind == RecordedStepKind.PAUSE_FOR_USER) {
        updatedParams["pauseTimeoutMs"] = nextPauseTimeout.toString()
        updatedParams["pauseOnTimeout"] = nextPauseOnTimeout
      }
      if (isSecret) {
        updatedParams.remove("text")
        updatedParams["isSecret"] = "true"
      }

      val nextLabel =
        label?.trim()?.takeIf { it.isNotBlank() }
          ?: when {
            step.kind == RecordedStepKind.INPUT_TEXT && nextFt == FieldType.CUSTOM && nextCustom.isNotBlank() ->
              "Type $nextCustom"
            step.kind == RecordedStepKind.INPUT_TEXT && nextFt != FieldType.UNKNOWN ->
              "Type ${nextFt.label}"
            step.kind == RecordedStepKind.CLEAR_APP_DATA && nextClearPkg.isNotBlank() ->
              "Clear ${nextClearPkg.substringAfterLast('.')}"
            step.kind == RecordedStepKind.AIRPLANE_MODE ->
              "Airplane Mode ${if (nextAirplane) "ON" else "OFF"}"
            step.kind == RecordedStepKind.WAIT_FOR_NETWORK ->
              "Wait for Network (${nextTimeout / 1000L}s)"
            step.kind == RecordedStepKind.IF_EXISTS_CLICK && nextWaitText.isNotBlank() ->
              "If exists: '${nextWaitText.take(20)}'"
            else -> step.label
          }

      step.copy(
        label = nextLabel,
        fieldType = nextFt.key,
        isSecret = isSecret || step.kind == RecordedStepKind.WAIT_FOR_OTP,
        customFieldName = nextCustom,
        fixedValue = if (step.kind == RecordedStepKind.WAIT_FOR_OTP) "" else nextFixed,
        columnMapping = nextCol,
        viewId = nextViewId,
        hint = nextHint,
        waitText = nextWaitText,
        fixedDelayMs = nextFixedDelay,
        pauseMessage = nextPauseMsg,
        systemActionType = nextSysType,
        clearAppDataPackage = nextClearPkg,
        airplaneModeEnabled = nextAirplane,
        otpPackageFilter = nextOtpPkg,
        otpRegex = nextOtpRegex,
        pauseTimeoutMs = nextPauseTimeout,
        pauseOnTimeout = nextPauseOnTimeout,
        timeoutMs = nextTimeout,
        onFail = nextOnFail,
        onFailRetryCount = nextRetry,
        onFailJumpStepIndex = nextJump,
        enabled = nextEnabled,
        params = updatedParams,
      )
    }
  }

  fun recordStep(
    kind: RecordedStepKind,
    label: String,
    summary: String,
    params: Map<String, String> = emptyMap(),
    normX: Float? = null,
    normY: Float? = null,
    normEndX: Float? = null,
    normEndY: Float? = null,
    fieldType: String = FieldType.UNKNOWN.key,
    viewId: String = "",
    hint: String = "",
    contentDescription: String = "",
    className: String = "",
    editableIndex: Int = -1,
    boundsHint: String = "",
    verified: Boolean = true,
    isSecret: Boolean = false,
    timeoutMs: Long = RecordedStep.DEFAULT_STEP_TIMEOUT_MS,
    customFieldName: String = "",
    fixedValue: String = "",
    packageName: String = "",
  ) {
    if (!_isRecording.value || _isPaused.value || _phase.value != RecorderPhase.RECORDING) return
    val now = System.currentTimeMillis()
    val elapsed =
      if (_recordedSteps.value.isEmpty() || lastEventTimeMs == 0L) 0L
      else (now - lastEventTimeMs).coerceIn(100L, 6000L)
    lastEventTimeMs = now

    // Ensure secret text is never retained in params
    val safeParams =
      if (isSecret) {
        params.toMutableMap().apply {
          remove("text")
          put("isSecret", "true")
        }
      } else {
        params
      }

    val current = _recordedSteps.value
    val last = current.lastOrNull()
    // Coalesce consecutive typing into the same field into a single step
    val isSameInputTarget =
      kind == RecordedStepKind.INPUT_TEXT &&
        last?.kind == RecordedStepKind.INPUT_TEXT &&
        ((viewId.isNotBlank() && last.viewId == viewId) ||
          (viewId.isBlank() &&
            last.viewId.isBlank() &&
            last.hint == hint &&
            last.editableIndex == editableIndex &&
            last.packageName == packageName))

    if (isSameInputTarget && last != null) {
      val updated =
        current.dropLast(1) +
          last.copy(
            label = label,
            summary = summary,
            params = safeParams,
            timestamp = now,
            fieldType = if (fieldType != FieldType.UNKNOWN.key) fieldType else last.fieldType,
            hint = hint.ifBlank { last.hint },
            contentDescription = contentDescription.ifBlank { last.contentDescription },
            className = className.ifBlank { last.className },
            boundsHint = boundsHint.ifBlank { last.boundsHint },
            verified = verified,
            isSecret = isSecret || last.isSecret,
          )
      _recordedSteps.value = updated
      return
    }

    _recordedSteps.value =
      current +
        RecordedStep(
          kind = kind,
          label = label,
          summary = summary,
          delayBeforeMs = elapsed,
          params = safeParams,
          normX = normX,
          normY = normY,
          normEndX = normEndX,
          normEndY = normEndY,
          timestamp = now,
          fieldType = fieldType,
          viewId = viewId,
          hint = hint,
          contentDescription = contentDescription,
          className = className,
          editableIndex = editableIndex,
          boundsHint = boundsHint,
          verified = verified,
          isSecret = isSecret,
          timeoutMs = timeoutMs,
          customFieldName = customFieldName,
          fixedValue = fixedValue,
          packageName = packageName,
        )
  }

  fun toMacroActions(
    steps: List<RecordedStep> = _recordedSteps.value,
    includeInterStepDelays: Boolean = true,
  ): List<MacroAction> {
    val result = mutableListOf<MacroAction>()
    steps.filter { it.enabled }.forEachIndexed { idx, step ->
      if (
        includeInterStepDelays &&
          idx > 0 &&
          step.delayBeforeMs >= 150L &&
          step.kind != RecordedStepKind.FIXED_DELAY
      ) {
        result +=
          MacroAction(
            id = UUID.randomUUID().toString(),
            type = ActionType.WAIT_DELAY,
            label = "Wait ${step.delayBeforeMs}ms",
            summary = "Recorded pause",
            params = mapOf("delayMs" to step.delayBeforeMs.toString()),
          )
      }
      val actionType =
        when (step.kind) {
          RecordedStepKind.TAP -> ActionType.SCREEN_TAP
          RecordedStepKind.LONG_PRESS -> ActionType.LONG_PRESS
          RecordedStepKind.SWIPE -> ActionType.SCREEN_SWIPE
          RecordedStepKind.CLICK_TEXT -> ActionType.CLICK_NODE_BY_TEXT
          RecordedStepKind.INPUT_TEXT -> ActionType.INPUT_TEXT
          RecordedStepKind.APP_SWITCH -> ActionType.LAUNCH_APP
          RecordedStepKind.WAIT_FOR_ELEMENT -> ActionType.WAIT_FOR_ELEMENT
          RecordedStepKind.FIXED_DELAY -> ActionType.WAIT_DELAY
          RecordedStepKind.PAUSE_FOR_USER -> ActionType.PAUSE_FOR_USER
          RecordedStepKind.SYSTEM_ACTION ->
            ActionType.entries.firstOrNull {
              it.name.equals(step.systemActionType, ignoreCase = true)
            } ?: ActionType.HAPTIC_VIBRATE
          RecordedStepKind.CLEAR_APP_DATA -> ActionType.CLEAR_APP_DATA
          RecordedStepKind.IF_EXISTS_CLICK -> ActionType.IF_EXISTS_CLICK
          RecordedStepKind.AIRPLANE_MODE -> ActionType.AIRPLANE_MODE
          RecordedStepKind.WAIT_FOR_NETWORK -> ActionType.WAIT_FOR_NETWORK
          RecordedStepKind.WAIT_FOR_OTP -> ActionType.WAIT_FOR_OTP
        }
      val enrichedParams = step.params.toMutableMap()
      enrichedParams["recordedStepKind"] = step.kind.name
      if (step.delayBeforeMs > 0L) enrichedParams["delayBeforeMs"] = step.delayBeforeMs.toString()
      step.normX?.let { enrichedParams["normX"] = it.toString() }
      step.normY?.let { enrichedParams["normY"] = it.toString() }
      step.normEndX?.let { enrichedParams["normEndX"] = it.toString() }
      step.normEndY?.let { enrichedParams["normEndY"] = it.toString() }
      when (step.kind) {
        RecordedStepKind.FIXED_DELAY -> {
          enrichedParams["delayMs"] = step.fixedDelayMs.toString()
          enrichedParams["fixedDelayMs"] = step.fixedDelayMs.toString()
        }
        RecordedStepKind.WAIT_FOR_ELEMENT, RecordedStepKind.IF_EXISTS_CLICK -> {
          enrichedParams["delayMs"] = step.timeoutMs.coerceAtMost(5_000L).toString()
          if (step.waitText.isNotBlank()) {
            enrichedParams["targetText"] = step.waitText
            enrichedParams["waitText"] = step.waitText
          }
        }
        RecordedStepKind.PAUSE_FOR_USER -> {
          enrichedParams["title"] = "Action Paused"
          enrichedParams["message"] = step.pauseMessage
          enrichedParams["pauseMessage"] = step.pauseMessage
          enrichedParams["pauseTimeoutMs"] = step.pauseTimeoutMs.toString()
          enrichedParams["pauseOnTimeout"] = step.pauseOnTimeout
        }
        RecordedStepKind.SYSTEM_ACTION -> {
          if (step.systemActionType.isNotBlank()) {
            enrichedParams["systemActionType"] = step.systemActionType
          }
        }
        RecordedStepKind.CLEAR_APP_DATA -> {
          enrichedParams["title"] = "Clear App Data"
          val pkg = step.clearAppDataPackage.ifBlank { step.packageName }
          enrichedParams["message"] = pkg
          enrichedParams["clearAppDataPackage"] = pkg
        }
        RecordedStepKind.AIRPLANE_MODE -> {
          enrichedParams["airplaneModeEnabled"] = step.airplaneModeEnabled.toString()
        }
        RecordedStepKind.WAIT_FOR_NETWORK -> {
          enrichedParams["delayMs"] = step.timeoutMs.coerceAtMost(30_000L).toString()
        }
        RecordedStepKind.WAIT_FOR_OTP -> {
          enrichedParams["otpPackageFilter"] = step.otpPackageFilter
          enrichedParams["otpRegex"] = step.otpRegex
          enrichedParams["isSecret"] = "true"
          enrichedParams.remove("text")
          enrichedParams.remove("fixedValue")
        }
        else -> Unit
      }
      if (step.fieldType != FieldType.UNKNOWN.key) enrichedParams["fieldType"] = step.fieldType
      if (step.viewId.isNotBlank()) enrichedParams["viewId"] = step.viewId
      if (step.hint.isNotBlank()) enrichedParams["hint"] = step.hint
      if (step.contentDescription.isNotBlank()) {
        enrichedParams["contentDescription"] = step.contentDescription
      }
      if (step.className.isNotBlank()) enrichedParams["className"] = step.className
      if (step.editableIndex >= 0) enrichedParams["editableIndex"] = step.editableIndex.toString()
      if (step.boundsHint.isNotBlank()) enrichedParams["boundsHint"] = step.boundsHint
      if (step.customFieldName.isNotBlank()) enrichedParams["customFieldName"] = step.customFieldName
      if (step.columnMapping.isNotBlank()) enrichedParams["columnMapping"] = step.columnMapping
      if (step.fixedValue.isNotBlank() && !(step.isSecret || step.resolvedFieldType.isSecret || step.kind == RecordedStepKind.WAIT_FOR_OTP)) {
        enrichedParams["fixedValue"] = step.fixedValue
      }
      if (step.packageName.isNotBlank()) enrichedParams["packageName"] = step.packageName
      enrichedParams["timeoutMs"] = step.timeoutMs.toString()
      enrichedParams["onFail"] = step.onFail
      enrichedParams["onFailRetryCount"] = step.onFailRetryCount.toString()
      enrichedParams["onFailJumpStepIndex"] = step.onFailJumpStepIndex.toString()
      enrichedParams["verified"] = step.verified.toString()
      if (step.isSecret || step.resolvedFieldType.isSecret || step.kind == RecordedStepKind.WAIT_FOR_OTP) {
        enrichedParams.remove("text")
        enrichedParams.remove("fixedValue")
        enrichedParams["isSecret"] = "true"
      }

      result +=
        MacroAction(
          id = UUID.randomUUID().toString(),
          type = actionType,
          label = step.displayLabel,
          summary = step.selectorSummary,
          params = enrichedParams,
        )
    }
    return result
  }

  fun fromMacroActions(actions: List<MacroAction>): List<RecordedStep> =
    actions.map { action ->
      val p = action.params
      val kind =
        p["recordedStepKind"]?.let { raw ->
          runCatching { RecordedStepKind.valueOf(raw) }.getOrNull()
        }
          ?: when (action.type) {
            ActionType.SCREEN_TAP -> RecordedStepKind.TAP
            ActionType.LONG_PRESS -> RecordedStepKind.LONG_PRESS
            ActionType.SCREEN_SWIPE -> RecordedStepKind.SWIPE
            ActionType.CLICK_NODE_BY_TEXT -> RecordedStepKind.CLICK_TEXT
            ActionType.IF_EXISTS_CLICK -> RecordedStepKind.IF_EXISTS_CLICK
            ActionType.INPUT_TEXT -> RecordedStepKind.INPUT_TEXT
            ActionType.LAUNCH_APP -> RecordedStepKind.APP_SWITCH
            ActionType.CLEAR_APP_DATA -> RecordedStepKind.CLEAR_APP_DATA
            ActionType.AIRPLANE_MODE -> RecordedStepKind.AIRPLANE_MODE
            ActionType.WAIT_DELAY -> RecordedStepKind.FIXED_DELAY
            ActionType.WAIT_FOR_ELEMENT -> RecordedStepKind.WAIT_FOR_ELEMENT
            ActionType.PAUSE_FOR_USER -> RecordedStepKind.PAUSE_FOR_USER
            ActionType.WAIT_FOR_NETWORK -> RecordedStepKind.WAIT_FOR_NETWORK
            ActionType.WAIT_FOR_OTP -> RecordedStepKind.WAIT_FOR_OTP
            else -> RecordedStepKind.SYSTEM_ACTION
          }
      val fieldTypeKey = p["fieldType"] ?: FieldType.UNKNOWN.key
      val isSecret =
        (p["isSecret"]?.toBooleanStrictOrNull() == true) ||
          FieldType.fromKey(fieldTypeKey).isSecret ||
          kind == RecordedStepKind.WAIT_FOR_OTP
      RecordedStep(
        id = action.id.ifBlank { UUID.randomUUID().toString() },
        kind = kind,
        label = action.label,
        summary = action.summary,
        delayBeforeMs = p["delayBeforeMs"]?.toLongOrNull() ?: 0L,
        normX = p["normX"]?.toFloatOrNull(),
        normY = p["normY"]?.toFloatOrNull(),
        normEndX = p["normEndX"]?.toFloatOrNull(),
        normEndY = p["normEndY"]?.toFloatOrNull(),
        params = if (isSecret) p - "text" - "fixedValue" else p,
        fieldType = fieldTypeKey,
        viewId = p["viewId"].orEmpty(),
        hint = p["hint"].orEmpty(),
        contentDescription = p["contentDescription"].orEmpty(),
        className = p["className"].orEmpty(),
        editableIndex = p["editableIndex"]?.toIntOrNull() ?: -1,
        boundsHint = p["boundsHint"].orEmpty(),
        packageName = p["packageName"].orEmpty(),
        verified = p["verified"]?.toBooleanStrictOrNull() ?: true,
        isSecret = isSecret,
        customFieldName = p["customFieldName"].orEmpty(),
        fixedValue = if (isSecret) "" else p["fixedValue"].orEmpty(),
        columnMapping = p["columnMapping"].orEmpty(),
        timeoutMs = p["timeoutMs"]?.toLongOrNull() ?: RecordedStep.DEFAULT_STEP_TIMEOUT_MS,
        onFail = p["onFail"] ?: StepOnFail.STOP.name,
        onFailRetryCount = p["onFailRetryCount"]?.toIntOrNull() ?: 2,
        onFailJumpStepIndex = p["onFailJumpStepIndex"]?.toIntOrNull() ?: -1,
        enabled = action.isEnabled,
        waitText = p["waitText"] ?: p["targetText"].orEmpty(),
        fixedDelayMs = p["fixedDelayMs"]?.toLongOrNull() ?: p["delayMs"]?.toLongOrNull() ?: 1_000L,
        pauseMessage = p["pauseMessage"] ?: p["message"] ?: "Complete captcha/OTP, then tap Continue",
        pauseTimeoutMs = p["pauseTimeoutMs"]?.toLongOrNull() ?: 0L,
        pauseOnTimeout = p["pauseOnTimeout"] ?: "STOP",
        systemActionType = p["systemActionType"] ?: if (kind == RecordedStepKind.SYSTEM_ACTION) action.type.name else "",
        clearAppDataPackage = p["clearAppDataPackage"] ?: p["packageName"].orEmpty(),
        airplaneModeEnabled = p["airplaneModeEnabled"]?.toBooleanStrictOrNull() ?: true,
        otpPackageFilter = p["otpPackageFilter"].orEmpty(),
        otpRegex = p["otpRegex"] ?: OtpExtractor.DEFAULT_OTP_REGEX,
      )
    }

  fun buildMacroFromRecording(name: String): Macro {
    val steps = _recordedSteps.value
    return Macro(
      name = name.ifBlank { "Recorded Sequence (${steps.size} steps)" },
      description = "Captured ${steps.size} user interactions via Action Recorder",
      category = MacroCategory.UI_GESTURE,
      isEnabled = true,
      triggers =
        listOf(
          MacroTrigger(
            id = UUID.randomUUID().toString(),
            type = TriggerType.MANUAL_QUICK,
            label = "Manual / Quick Run",
            summary = "Recorded playback",
          )
        ),
      actions = toMacroActions(steps),
    )
  }

  fun runSingleStep(
    stepIndex: Int,
    executor: SystemActionExecutor,
    profile: DefaultDataProfile? = null,
    table: DataTableItem? = null,
    rowIndex: Int = 0,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit = {},
    onComplete: (String) -> Unit = {},
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )? = null,
    onHighlightBounds: (Rect?) -> Unit = {},
    context: Context? = null,
  ) {
    val allSteps = _recordedSteps.value
    if (stepIndex !in allSteps.indices || _isReplaying.value) return
    val row = table?.rows?.getOrNull(rowIndex)
    runStepsRange(
      steps = allSteps,
      startIndex = stepIndex,
      endIndexInclusive = stepIndex,
      runLabel = "Step ${stepIndex + 1}",
      executor = executor,
      profile = profile,
      row = row,
      columns = table?.columns.orEmpty(),
      onLogResult = onLogResult,
      onInteractiveTextEcho = onInteractiveTextEcho,
      onComplete = onComplete,
      nodeReplayExecutor = nodeReplayExecutor,
      onHighlightBounds = onHighlightBounds,
      context = context,
    )
  }

  fun runFromStep(
    startIndex: Int,
    executor: SystemActionExecutor,
    profile: DefaultDataProfile? = null,
    table: DataTableItem? = null,
    rowIndex: Int = 0,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit = {},
    onComplete: (String) -> Unit = {},
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )? = null,
    onHighlightBounds: (Rect?) -> Unit = {},
    context: Context? = null,
  ) {
    val allSteps = _recordedSteps.value
    if (startIndex !in allSteps.indices || _isReplaying.value) return
    val row = table?.rows?.getOrNull(rowIndex)
    runStepsRange(
      steps = allSteps,
      startIndex = startIndex,
      endIndexInclusive = allSteps.lastIndex,
      runLabel = "From Step ${startIndex + 1}",
      executor = executor,
      profile = profile,
      row = row,
      columns = table?.columns.orEmpty(),
      onLogResult = onLogResult,
      onInteractiveTextEcho = onInteractiveTextEcho,
      onComplete = onComplete,
      nodeReplayExecutor = nodeReplayExecutor,
      onHighlightBounds = onHighlightBounds,
      context = context,
    )
  }

  private fun runStepsRange(
    steps: List<RecordedStep>,
    startIndex: Int,
    endIndexInclusive: Int,
    runLabel: String,
    executor: SystemActionExecutor,
    profile: DefaultDataProfile?,
    row: DataTableRow?,
    columns: List<String>,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit,
    onComplete: (String) -> Unit,
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )?,
    onHighlightBounds: (Rect?) -> Unit,
    context: Context? = null,
  ) {
    if (!GlobalRunLock.tryAcquire("recorder", runLabel) { stopReplay() }) {
      val busyLabel = GlobalRunLock.activeLabel.value?.ifBlank { null } ?: "another run"
      scope.launch {
        onLogResult(
          ExecutionLog(
            macroId = null,
            macroName = "Skipped ($runLabel)",
            triggerSummary = "Run lock active: $busyLabel",
            status = ExecutionStatus.SKIPPED_CONSTRAINT,
            durationMs = 0L,
            details = "Skipped because $busyLabel is currently running",
          )
        )
        onComplete("Skipped: $busyLabel is already running")
      }
      return
    }
    _isRecording.value = false
    _isPaused.value = false
    _replayFailure.value = null
    _rowProgressText.value = runLabel
    _phase.value = RecorderPhase.REPLAYING
    _hudVisible.value = nodeReplayExecutor != null
    context?.let { GlobalRunLock.showActiveRunNotification(it, runLabel, "Preparing steps…") }
    playbackJob?.cancel()
    playbackJob =
      scope.launch {
        val started = System.currentTimeMillis()
        _isReplaying.value = true
        try {
          val (succeeded, failedInfo, traces, anyWarning) =
            executeStepSequence(
              steps = steps,
              startIndex = startIndex,
              endIndexInclusive = endIndexInclusive,
              executor = executor,
              profile = profile,
              row = row,
              columns = columns,
              onInteractiveTextEcho = onInteractiveTextEcho,
              nodeReplayExecutor = nodeReplayExecutor,
              onHighlightBounds = onHighlightBounds,
              context = context,
            )
          val duration = (System.currentTimeMillis() - started).coerceAtLeast(1L)
          val status =
            when {
              !succeeded -> ExecutionStatus.FAILED
              anyWarning -> ExecutionStatus.PARTIAL
              else -> ExecutionStatus.SUCCESS
            }
          onLogResult(
            ExecutionLog(
              macroId = null,
              macroName = "Recorded Run ($runLabel)",
              triggerSummary =
                when {
                  row != null -> "Table Row"
                  profile != null -> "Profile: ${profile.name}"
                  else -> "Step Editor"
                },
              status = status,
              durationMs = duration,
              details = traces.joinToString(" • "),
            )
          )
          if (failedInfo != null) {
            _replayFailure.value = failedInfo
            onComplete("Step ${failedInfo.stepIndex + 1} failed: ${failedInfo.reason}")
          } else {
            onComplete("$runLabel completed in ${duration}ms")
          }
        } finally {
          onHighlightBounds(null)
          _playbackCursor.value = null
          _isReplaying.value = false
          _isPaused.value = false
          _isWaitingForUser.value = false
          _userPauseMessage.value = ""
          _rowProgressText.value = null
          if (_replayFailure.value == null) {
            _phase.value = RecorderPhase.IDLE
            _hudVisible.value = false
          } else {
            _phase.value = RecorderPhase.IDLE
          }
          context?.let { GlobalRunLock.cancelActiveRunNotification(it) }
          GlobalRunLock.release("recorder")
        }
      }
  }

  /**
   * Executes a Phase 2 Repeat Runner session across all 4 modes:
   * - [RepeatRunMode.ONCE_PROFILE]
   * - [RepeatRunMode.TABLE_ROWS] (all rows, a 1-based range, or explicit [RepeatRunConfig.specificRowIndices])
   * - [RepeatRunMode.GENERATED_COUNT] (N times with freshly generated profiles)
   * - [RepeatRunMode.UNTIL_TEXT] (repeats until [RepeatRunConfig.untilText] appears or max iterations hit)
   */
  fun runRepeatSession(
    config: RepeatRunConfig,
    executor: SystemActionExecutor,
    profile: DefaultDataProfile? = null,
    table: DataTableItem? = null,
    generatedProfileFactory: (Int) -> DefaultDataProfile = { DefaultDataProfile(name = "Gen $it") },
    screenContainsTextCheck: ((String) -> Boolean)? = null,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit = {},
    onComplete: (String) -> Unit = {},
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )? = null,
    onHighlightBounds: (Rect?) -> Unit = {},
    context: Context? = null,
    runLabelPrefix: String = "Repeat Runner",
  ) {
    val steps = _recordedSteps.value
    if (steps.isEmpty() || _isReplaying.value) return
    val lockLabel = "$runLabelPrefix (${config.mode.label})"
    if (!GlobalRunLock.tryAcquire("recorder", lockLabel) { stopReplay() }) {
      val busyLabel = GlobalRunLock.activeLabel.value?.ifBlank { null } ?: "another run"
      scope.launch {
        onLogResult(
          ExecutionLog(
            macroId = null,
            macroName = "Skipped ($lockLabel)",
            triggerSummary = "Run lock active: $busyLabel",
            status = ExecutionStatus.SKIPPED_CONSTRAINT,
            durationMs = 0L,
            details = "Skipped because $busyLabel is currently running",
          )
        )
        onComplete("Skipped: $busyLabel is already running")
      }
      return
    }
    _lastRepeatConfig.value = config
    _rowResults.value = emptyList()
    _isRecording.value = false
    _isPaused.value = false
    _replayFailure.value = null
    _phase.value = RecorderPhase.REPLAYING
    _hudVisible.value = nodeReplayExecutor != null
    context?.let { GlobalRunLock.showActiveRunNotification(it, lockLabel, "Starting…") }
    playbackJob?.cancel()
    playbackJob =
      scope.launch {
        val started = System.currentTimeMillis()
        _isReplaying.value = true
        val results = mutableListOf<RowRunResult>()
        val summaryTraces = mutableListOf<String>()
        var stoppedEarly = false

        try {
          when (config.mode) {
            RepeatRunMode.ONCE_PROFILE -> {
              _rowProgressText.value = "Single Run"
              val (ok, fail, traces, _) =
                executeStepSequence(
                  steps = steps,
                  startIndex = 0,
                  endIndexInclusive = steps.lastIndex,
                  executor = executor,
                  profile = profile,
                  row = null,
                  columns = emptyList(),
                  onInteractiveTextEcho = onInteractiveTextEcho,
                  nodeReplayExecutor = nodeReplayExecutor,
                  onHighlightBounds = onHighlightBounds,
                )
              results +=
                RowRunResult(
                  rowIndex = 0,
                  rowLabel = profile?.name ?: "Run 1",
                  succeeded = ok,
                  failedStepNumber = fail?.let { it.stepIndex + 1 },
                  reason = fail?.reason.orEmpty(),
                )
              summaryTraces += traces
              if (!ok && fail != null) _replayFailure.value = fail
            }

            RepeatRunMode.TABLE_ROWS -> {
              val targetTable = table ?: return@launch
              val indices = RepeatRunnerValidator.selectedRowIndices(targetTable, config)
              for ((pos, rowIdx) in indices.withIndex()) {
                val row = targetTable.rows.getOrNull(rowIdx) ?: continue
                val rowLabel = "Row ${rowIdx + 1}"
                val progress = "Row ${pos + 1} of ${indices.size}"
                _rowProgressText.value = progress
                context?.let { GlobalRunLock.showActiveRunNotification(it, lockLabel, "$progress · $rowLabel") }

                val maxAttempts =
                  if (config.failPolicy == RepeatFailPolicy.RETRY) config.retryCount.coerceIn(1, 5) + 1
                  else 1
                var rowOk = false
                var lastFail: ReplayFailureInfo? = null
                var attemptTraces = emptyList<String>()

                for (attempt in 1..maxAttempts) {
                  if (attempt > 1) {
                    _rowProgressText.value = "$progress (retry ${attempt - 1})"
                    delay(350L)
                  }
                  if (config.clearAppDataBeforeRow && config.clearAppDataPackage.isNotBlank()) {
                    val clearOutcome = executor.clearAppDataWithFallback(config.clearAppDataPackage)
                    if (!clearOutcome.executed) {
                      lastFail = ReplayFailureInfo(0, "Clear App Data", clearOutcome.message)
                      attemptTraces = listOf(clearOutcome.message)
                      continue
                    }
                    delay(400L)
                    executor.launchApp(config.clearAppDataPackage)
                    delay(700L)
                  }
                  val (ok, fail, traces, _) =
                    executeStepSequence(
                      steps = steps,
                      startIndex = 0,
                      endIndexInclusive = steps.lastIndex,
                      executor = executor,
                      profile = profile,
                      row = row,
                      columns = targetTable.columns,
                      onInteractiveTextEcho = onInteractiveTextEcho,
                      nodeReplayExecutor = nodeReplayExecutor,
                      onHighlightBounds = onHighlightBounds,
                      context = context,
                    )
                  attemptTraces = traces
                  if (ok) {
                    rowOk = true
                    lastFail = null
                    break
                  } else {
                    lastFail = fail
                  }
                }

                val rowResult =
                  RowRunResult(
                    rowIndex = rowIdx,
                    rowLabel = rowLabel,
                    succeeded = rowOk,
                    failedStepNumber = lastFail?.let { it.stepIndex + 1 },
                    reason = lastFail?.reason.orEmpty(),
                  )
                results += rowResult
                _rowResults.value = results.toList()
                val logLine =
                  if (rowOk) "$rowLabel: OK"
                  else "$rowLabel: Failed at step ${lastFail?.stepIndex?.plus(1) ?: "?"} — ${lastFail?.reason.orEmpty()}"
                summaryTraces += logLine
                onLogResult(
                  ExecutionLog(
                    macroId = null,
                    macroName = "Table Run · $rowLabel",
                    triggerSummary = "${targetTable.name} ($progress)",
                    status = if (rowOk) ExecutionStatus.SUCCESS else ExecutionStatus.FAILED,
                    durationMs = 1L,
                    details = (listOf(logLine) + attemptTraces).joinToString(" • "),
                  )
                )

                if (!rowOk && config.failPolicy == RepeatFailPolicy.STOP) {
                  _replayFailure.value = lastFail
                  stoppedEarly = true
                  break
                }
                delay(200L)
              }
            }

            RepeatRunMode.GENERATED_COUNT -> {
              val total = config.generatedCount.coerceIn(1, 200)
              for (i in 1..total) {
                val genProfile = generatedProfileFactory(i)
                val progress = "Row $i of $total"
                _rowProgressText.value = progress
                context?.let { GlobalRunLock.showActiveRunNotification(it, lockLabel, progress) }
                val maxAttempts =
                  if (config.failPolicy == RepeatFailPolicy.RETRY) config.retryCount.coerceIn(1, 5) + 1
                  else 1
                var okFinal = false
                var lastFail: ReplayFailureInfo? = null
                var attemptTraces = emptyList<String>()

                for (attempt in 1..maxAttempts) {
                  if (attempt > 1) {
                    _rowProgressText.value = "$progress (retry ${attempt - 1})"
                    delay(350L)
                  }
                  if (config.clearAppDataBeforeRow && config.clearAppDataPackage.isNotBlank()) {
                    val clearOutcome = executor.clearAppDataWithFallback(config.clearAppDataPackage)
                    if (!clearOutcome.executed) {
                      lastFail = ReplayFailureInfo(0, "Clear App Data", clearOutcome.message)
                      attemptTraces = listOf(clearOutcome.message)
                      continue
                    }
                    delay(400L)
                    executor.launchApp(config.clearAppDataPackage)
                    delay(700L)
                  }
                  val (ok, fail, traces, _) =
                    executeStepSequence(
                      steps = steps,
                      startIndex = 0,
                      endIndexInclusive = steps.lastIndex,
                      executor = executor,
                      profile = genProfile,
                      row = null,
                      columns = emptyList(),
                      onInteractiveTextEcho = onInteractiveTextEcho,
                      nodeReplayExecutor = nodeReplayExecutor,
                      onHighlightBounds = onHighlightBounds,
                      context = context,
                    )
                  attemptTraces = traces
                  if (ok) {
                    okFinal = true
                    lastFail = null
                    break
                  } else {
                    lastFail = fail
                  }
                }

                results +=
                  RowRunResult(
                    rowIndex = i - 1,
                    rowLabel = "Run $i (Generated)",
                    succeeded = okFinal,
                    failedStepNumber = lastFail?.let { it.stepIndex + 1 },
                    reason = lastFail?.reason.orEmpty(),
                  )
                _rowResults.value = results.toList()
                val logLine =
                  if (okFinal) "Run $i: OK"
                  else "Run $i: Failed at step ${lastFail?.stepIndex?.plus(1) ?: "?"} — ${lastFail?.reason.orEmpty()}"
                summaryTraces += logLine
                onLogResult(
                  ExecutionLog(
                    macroId = null,
                    macroName = "Generated Run #$i",
                    triggerSummary = progress,
                    status = if (okFinal) ExecutionStatus.SUCCESS else ExecutionStatus.FAILED,
                    durationMs = 1L,
                    details = (listOf(logLine) + attemptTraces).joinToString(" • "),
                  )
                )
                if (!okFinal && config.failPolicy == RepeatFailPolicy.STOP) {
                  _replayFailure.value = lastFail
                  stoppedEarly = true
                  break
                }
                delay(200L)
              }
            }

            RepeatRunMode.UNTIL_TEXT -> {
              val needle = config.untilText.trim()
              val maxIters = config.maxUntilIterations.coerceIn(1, 100)
              var foundText = false
              for (i in 1..maxIters) {
                _rowProgressText.value = "Try $i of $maxIters"
                if (needle.isNotBlank() && screenContainsTextCheck?.invoke(needle) == true) {
                  foundText = true
                  results +=
                    RowRunResult(
                      rowIndex = i - 1,
                      rowLabel = "Try $i",
                      succeeded = true,
                      reason = "Matched '$needle'",
                    )
                  break
                }
                val (ok, fail, traces, _) =
                  executeStepSequence(
                    steps = steps,
                    startIndex = 0,
                    endIndexInclusive = steps.lastIndex,
                    executor = executor,
                    profile = profile,
                    row = null,
                    columns = emptyList(),
                    onInteractiveTextEcho = onInteractiveTextEcho,
                    nodeReplayExecutor = nodeReplayExecutor,
                    onHighlightBounds = onHighlightBounds,
                  )
                if (needle.isNotBlank() && screenContainsTextCheck?.invoke(needle) == true) {
                  foundText = true
                  results +=
                    RowRunResult(
                      rowIndex = i - 1,
                      rowLabel = "Try $i",
                      succeeded = true,
                      reason = "Appeared: '$needle'",
                    )
                  summaryTraces += "Try $i: Found '$needle'"
                  _rowResults.value = results.toList()
                  break
                }
                results +=
                  RowRunResult(
                    rowIndex = i - 1,
                    rowLabel = "Try $i",
                    succeeded = ok,
                    failedStepNumber = fail?.let { it.stepIndex + 1 },
                    reason = fail?.reason ?: if (foundText) "Found '$needle'" else "Text not seen yet",
                  )
                _rowResults.value = results.toList()
                summaryTraces += traces
                if (!ok && config.failPolicy == RepeatFailPolicy.STOP) {
                  _replayFailure.value = fail
                  stoppedEarly = true
                  break
                }
                delay(250L)
              }
              if (!foundText && needle.isNotBlank()) {
                summaryTraces += "Stopped after $maxIters tries ('$needle' not found)"
              }
            }
          }

          val duration = (System.currentTimeMillis() - started).coerceAtLeast(1L)
          val okCount = results.count { it.succeeded }
          val failCount = results.count { !it.succeeded }
          val status =
            when {
              failCount == 0 && results.isNotEmpty() -> ExecutionStatus.SUCCESS
              okCount > 0 && failCount > 0 -> ExecutionStatus.PARTIAL
              else -> ExecutionStatus.FAILED
            }
          onLogResult(
            ExecutionLog(
              macroId = null,
              macroName = "Repeat Runner (${config.mode.label})",
              triggerSummary = "$okCount succeeded • $failCount failed${if (stoppedEarly) " (stopped)" else ""}",
              status = status,
              durationMs = duration,
              details = summaryTraces.take(20).joinToString(" • "),
            )
          )
          onComplete("Completed: $okCount passed, $failCount failed (${duration}ms)")
        } finally {
          onHighlightBounds(null)
          _playbackCursor.value = null
          _isReplaying.value = false
          _isPaused.value = false
          _isWaitingForUser.value = false
          _userPauseMessage.value = ""
          _rowProgressText.value = null
          if (_replayFailure.value == null) {
            _phase.value = RecorderPhase.IDLE
            _hudVisible.value = false
          } else {
            _phase.value = RecorderPhase.IDLE
          }
          context?.let { GlobalRunLock.cancelActiveRunNotification(it) }
          GlobalRunLock.release("recorder")
        }
      }
  }

  private data class SequenceOutcome(
    val succeeded: Boolean,
    val failedInfo: ReplayFailureInfo?,
    val traces: List<String>,
    val anyWarning: Boolean,
  )

  private suspend fun executeStepSequence(
    steps: List<RecordedStep>,
    startIndex: Int,
    endIndexInclusive: Int,
    executor: SystemActionExecutor,
    profile: DefaultDataProfile?,
    row: DataTableRow?,
    columns: List<String>,
    onInteractiveTextEcho: (String) -> Unit,
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )?,
    onHighlightBounds: (Rect?) -> Unit,
    context: Context? = null,
  ): SequenceOutcome {
    val traces = mutableListOf<String>()
    var anyWarning = false
    var failedInfo: ReplayFailureInfo? = null
    var idx = startIndex
    var guardIterations = 0
    val maxGuard = (steps.size * 6).coerceAtLeast(30)

    while (idx <= endIndexInclusive && idx in steps.indices && guardIterations < maxGuard) {
      guardIterations++
      val step = steps[idx]
      if (!step.enabled) {
        traces += "Step ${idx + 1}: skipped (disabled)"
        idx++
        continue
      }

      while (_isPaused.value) {
        delay(150L)
      }

      _playbackCursor.value =
        PlaybackCursorState(
          stepIndex = idx,
          totalSteps = steps.size,
          stepLabel = step.displayLabel,
          normX = step.normX,
          normY = step.normY,
          isSwipe = step.kind == RecordedStepKind.SWIPE,
          normEndX = step.normEndX,
          normEndY = step.normEndY,
        )

      val resolvedText =
        if (step.kind == RecordedStepKind.INPUT_TEXT) {
          FieldTypeMapper.resolveValueFromRow(step, row, columns, profile)
        } else {
          null
        }
      val matchedCol =
        if (step.kind == RecordedStepKind.INPUT_TEXT && columns.isNotEmpty()) {
          FieldTypeMapper.findMatchingColumn(step, columns)
        } else {
          null
        }
      val isSecret =
        step.isSecret ||
          step.resolvedFieldType.isSecret ||
          SecretVault.isEncrypted(resolvedText) ||
          (matchedCol != null && SecretVault.isSecretLabel(matchedCol)) ||
          (step.customFieldName.isNotBlank() && SecretVault.isSecretLabel(step.customFieldName)) ||
          (profile != null &&
            step.kind == RecordedStepKind.INPUT_TEXT &&
            profile.fields.any { f ->
              SecretVault.isSecretField(f) &&
                (f.label.equals(step.customFieldName.trim(), ignoreCase = true) ||
                  step.resolvedFieldType.profileLabels.any { it.equals(f.label, ignoreCase = true) })
            })
      val stepForExec = if (isSecret && !step.isSecret) step.copy(isSecret = true) else step
      val maskedText =
        if (resolvedText != null) FieldTypeMapper.maskValue(resolvedText, isSecret) else null

      if (step.kind == RecordedStepKind.INPUT_TEXT && resolvedText != null) {
        onInteractiveTextEcho(if (isSecret) maskedText.orEmpty() else resolvedText)
      }

      val maxStepAttempts =
        if (step.resolvedOnFail == StepOnFail.RETRY) step.onFailRetryCount.coerceIn(1, 5) + 1
        else 1

      var outcome = StepReplayResult(succeeded = false, message = "Not run")
      for (attempt in 1..maxStepAttempts) {
        outcome =
          executeSingleStep(
            step = stepForExec,
            resolvedText = resolvedText,
            maskedText = maskedText,
            isSecret = isSecret,
            executor = executor,
            nodeReplayExecutor = nodeReplayExecutor,
            onHighlightBounds = onHighlightBounds,
            context = context,
          )
        if (outcome.succeeded) break
        if (attempt < maxStepAttempts) delay(300L)
      }

      traces += "Step ${idx + 1}: ${outcome.message}"
      if (outcome.usedFallbackCoords) anyWarning = true

      if (!outcome.succeeded) {
        anyWarning = true
        when (step.resolvedOnFail) {
          StepOnFail.SKIP -> {
            traces += "Step ${idx + 1}: skipped on failure"
            idx++
            continue
          }
          StepOnFail.JUMP -> {
            val jumpTarget = step.onFailJumpStepIndex
            if (jumpTarget in steps.indices && jumpTarget != idx) {
              traces += "Step ${idx + 1}: jumped to step ${jumpTarget + 1}"
              idx = jumpTarget
              continue
            } else {
              failedInfo = ReplayFailureInfo(idx, step.displayLabel, outcome.message)
              break
            }
          }
          StepOnFail.STOP, StepOnFail.RETRY -> {
            failedInfo = ReplayFailureInfo(idx, step.displayLabel, outcome.message)
            break
          }
        }
      }
      idx++
      delay(200L)
    }

    onHighlightBounds(null)
    return SequenceOutcome(
      succeeded = failedInfo == null,
      failedInfo = failedInfo,
      traces = traces,
      anyWarning = anyWarning,
    )
  }

  private suspend fun executeSingleStep(
    step: RecordedStep,
    resolvedText: String?,
    maskedText: String?,
    isSecret: Boolean,
    executor: SystemActionExecutor,
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )?,
    onHighlightBounds: (Rect?) -> Unit,
    context: Context? = null,
  ): StepReplayResult {
    return when (step.kind) {
      RecordedStepKind.FIXED_DELAY -> {
        val ms = step.fixedDelayMs.coerceIn(50L, 120_000L)
        delay(ms)
        StepReplayResult(succeeded = true, message = "Waited ${ms}ms")
      }
      RecordedStepKind.CLEAR_APP_DATA -> {
        val pkg = step.clearAppDataPackage.ifBlank { step.packageName }.ifBlank { step.params["packageName"].orEmpty() }
        val outcome = executor.clearAppDataWithFallback(pkg)
        StepReplayResult(succeeded = outcome.executed, message = outcome.message)
      }
      RecordedStepKind.AIRPLANE_MODE -> {
        val outcome = executor.setAirplaneModeWithFallback(step.airplaneModeEnabled)
        StepReplayResult(succeeded = outcome.executed, message = outcome.message)
      }
      RecordedStepKind.WAIT_FOR_NETWORK -> {
        val outcome = executor.waitForNetwork(step.timeoutMs)
        StepReplayResult(succeeded = outcome.executed, message = outcome.message)
      }
      RecordedStepKind.PAUSE_FOR_USER -> {
        waitForUserResume(step, context)
      }
      RecordedStepKind.WAIT_FOR_OTP -> {
        val otp =
          PulseOtpNotificationListenerService.awaitOtp(
            packageOrPattern = step.otpPackageFilter,
            regexPattern = step.otpRegex,
            timeoutMs = step.timeoutMs.coerceIn(5_000L, 300_000L),
          )
        if (otp != null) {
          val masked = FieldTypeMapper.maskValue(otp, isSecret = true)
          val typed =
            if (nodeReplayExecutor != null) {
              nodeReplayExecutor(
                step.copy(kind = RecordedStepKind.INPUT_TEXT, isSecret = true),
                otp,
                onHighlightBounds,
              ) { _isPaused.value }
            } else {
              val action =
                MacroAction(
                  step.id,
                  ActionType.INPUT_TEXT,
                  step.displayLabel,
                  "OTP field",
                  step.params + mapOf("text" to otp, "isSecret" to "true"),
                )
              val out = executor.executeAction(action) { ScriptExecutionResult(true, emptyList(), 0L) }
              StepReplayResult(out.executed, message = if (out.executed) "Entered OTP $masked" else out.message)
            }
          StepReplayResult(
            succeeded = typed.succeeded,
            usedFallbackCoords = typed.usedFallbackCoords,
            message = if (typed.succeeded) "OTP received & entered ($masked)" else "OTP received ($masked) but typing failed",
          )
        } else {
          // Fall back to Pause for User when OTP doesn't arrive in time
          val fallbackStep =
            step.copy(
              pauseMessage = "OTP not received in time — enter code manually, then tap Continue",
              pauseTimeoutMs = step.pauseTimeoutMs,
              pauseOnTimeout = step.pauseOnTimeout,
            )
          waitForUserResume(fallbackStep, context, prefix = "OTP timeout — ")
        }
      }
      RecordedStepKind.SYSTEM_ACTION -> {
        val type =
          ActionType.entries.firstOrNull {
            it.name.equals(step.systemActionType, ignoreCase = true)
          } ?: ActionType.HAPTIC_VIBRATE
        val action = MacroAction(step.id, type, step.displayLabel, step.selectorSummary, step.params)
        val outcome = executor.executeAction(action) { ScriptExecutionResult(true, emptyList(), 0L) }
        StepReplayResult(succeeded = outcome.executed, message = outcome.message)
      }
      else -> {
        if (nodeReplayExecutor != null && step.kind != RecordedStepKind.APP_SWITCH) {
          nodeReplayExecutor(step, resolvedText, onHighlightBounds) { _isPaused.value }
        } else {
          val plainForTyping =
            if (step.kind == RecordedStepKind.INPUT_TEXT && resolvedText != null) {
              SecretVault.decryptIfEncrypted(resolvedText)
            } else {
              null
            }
          val safeParams =
            if (step.kind == RecordedStepKind.INPUT_TEXT && plainForTyping != null) {
              step.params + ("text" to plainForTyping)
            } else {
              step.params
            }
          val actionType =
            when (step.kind) {
              RecordedStepKind.TAP -> ActionType.SCREEN_TAP
              RecordedStepKind.LONG_PRESS -> ActionType.LONG_PRESS
              RecordedStepKind.SWIPE -> ActionType.SCREEN_SWIPE
              RecordedStepKind.CLICK_TEXT, RecordedStepKind.IF_EXISTS_CLICK -> ActionType.CLICK_NODE_BY_TEXT
              RecordedStepKind.INPUT_TEXT -> ActionType.INPUT_TEXT
              RecordedStepKind.APP_SWITCH -> ActionType.LAUNCH_APP
              RecordedStepKind.WAIT_FOR_ELEMENT -> ActionType.WAIT_DELAY
              else -> ActionType.WAIT_DELAY
            }
          val action = MacroAction(step.id, actionType, step.displayLabel, step.summary, safeParams)
          val outcome = executor.executeAction(action) { ScriptExecutionResult(true, emptyList(), 0L) }
          val loggedMessage =
            if (step.kind == RecordedStepKind.INPUT_TEXT && isSecret) {
              if (outcome.executed) "Typed ${maskedText ?: "••••••••"}" else outcome.message
            } else {
              outcome.message
            }
          StepReplayResult(
            succeeded = if (step.kind == RecordedStepKind.IF_EXISTS_CLICK) true else outcome.executed,
            message = if (step.kind == RecordedStepKind.IF_EXISTS_CLICK && !outcome.executed) "Optional element absent — skipped" else loggedMessage,
          )
        }
      }
    }
  }

  suspend fun awaitUserResumeExternal(step: RecordedStep, context: Context?): StepReplayResult =
    waitForUserResume(step, context)

  private suspend fun waitForUserResume(
    step: RecordedStep,
    context: Context?,
    prefix: String = "",
  ): StepReplayResult {
    userContinueFlag = false
    val msg = step.pauseMessage.ifBlank { "Complete captcha/OTP, then tap Continue" }
    _userPauseMessage.value = msg
    _isWaitingForUser.value = true
    context?.let {
      GlobalRunLock.postAlertNotification(
        it,
        notificationId = 4092,
        title = "Action required",
        body = msg,
      )
    }
    val deadline =
      if (step.pauseTimeoutMs > 0L) System.currentTimeMillis() + step.pauseTimeoutMs else Long.MAX_VALUE
    var timedOut = false
    while (!userContinueFlag) {
      if (System.currentTimeMillis() >= deadline) {
        timedOut = true
        break
      }
      delay(150L)
    }
    _isWaitingForUser.value = false
    _userPauseMessage.value = ""
    context?.let { GlobalRunLock.cancelNotification(it, 4092) }
    return if (timedOut) {
      if (step.pauseOnTimeout.equals("SKIP", ignoreCase = true)) {
        StepReplayResult(succeeded = true, usedFallbackCoords = true, message = "${prefix}Pause timed out — skipped")
      } else {
        StepReplayResult(succeeded = false, message = "${prefix}Pause timed out (user did not continue)")
      }
    } else {
      StepReplayResult(succeeded = true, message = "${prefix}Resumed after user pause")
    }
  }

  fun replaySteps(
    executor: SystemActionExecutor,
    profile: DefaultDataProfile? = null,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit = {},
    onComplete: (String) -> Unit = {},
    nodeReplayExecutor: (
      suspend (
        step: RecordedStep,
        resolvedText: String?,
        onHighlightBounds: (Rect?) -> Unit,
        isPausedCheck: () -> Boolean,
      ) -> StepReplayResult
    )? = null,
    onHighlightBounds: (Rect?) -> Unit = {},
    context: Context? = null,
  ) {
    runRepeatSession(
      config = RepeatRunConfig(mode = RepeatRunMode.ONCE_PROFILE, profileId = profile?.id),
      executor = executor,
      profile = profile,
      onLogResult = onLogResult,
      onInteractiveTextEcho = onInteractiveTextEcho,
      onComplete = onComplete,
      nodeReplayExecutor = nodeReplayExecutor,
      onHighlightBounds = onHighlightBounds,
      context = context,
      runLabelPrefix = "Replay",
    )
  }

  fun stopReplay() {
    userContinueFlag = true
    playbackJob?.cancel()
    _playbackCursor.value = null
    _isReplaying.value = false
    _isPaused.value = false
    _isWaitingForUser.value = false
    _userPauseMessage.value = ""
    _rowProgressText.value = null
    _phase.value = RecorderPhase.IDLE
    _hudVisible.value = false
  }
}
