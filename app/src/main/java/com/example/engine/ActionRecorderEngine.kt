package com.example.engine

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
}

data class RecordedStep(
  val id: String = UUID.randomUUID().toString(),
  val kind: RecordedStepKind,
  val label: String,
  val summary: String,
  val delayBeforeMs: Long,
  val params: Map<String, String> = emptyMap(),
  val normX: Float? = null,
  val normY: Float? = null,
  val normEndX: Float? = null,
  val normEndY: Float? = null,
  val timestamp: Long = System.currentTimeMillis(),
)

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

class ActionRecorderEngine {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var playbackJob: Job? = null
  private var lastEventTimeMs: Long = 0L

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _recordedSteps = MutableStateFlow<List<RecordedStep>>(emptyList())
  val recordedSteps: StateFlow<List<RecordedStep>> = _recordedSteps.asStateFlow()

  private val _isReplaying = MutableStateFlow(false)
  val isReplaying: StateFlow<Boolean> = _isReplaying.asStateFlow()

  private val _playbackCursor = MutableStateFlow<PlaybackCursorState?>(null)
  val playbackCursor: StateFlow<PlaybackCursorState?> = _playbackCursor.asStateFlow()

  fun startRecording(clearPrevious: Boolean = false) {
    if (clearPrevious) {
      _recordedSteps.value = emptyList()
    }
    lastEventTimeMs = System.currentTimeMillis()
    _isRecording.value = true
  }

  fun stopRecording() {
    _isRecording.value = false
  }

  fun clearSteps() {
    _recordedSteps.value = emptyList()
    lastEventTimeMs = 0L
  }

  fun removeStep(id: String) {
    _recordedSteps.value = _recordedSteps.value.filterNot { it.id == id }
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
  ) {
    if (!_isRecording.value) return
    val now = System.currentTimeMillis()
    val elapsed =
      if (_recordedSteps.value.isEmpty() || lastEventTimeMs == 0L) 0L
      else (now - lastEventTimeMs).coerceIn(100L, 6000L)
    lastEventTimeMs = now

    val current = _recordedSteps.value
    // Coalesce consecutive typing into the same field into a single step
    if (kind == RecordedStepKind.INPUT_TEXT && current.lastOrNull()?.kind == RecordedStepKind.INPUT_TEXT) {
      val updated =
        current.dropLast(1) +
          current.last().copy(
            label = label,
            summary = summary,
            params = params,
            timestamp = now,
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
          params = params,
          normX = normX,
          normY = normY,
          normEndX = normEndX,
          normEndY = normEndY,
          timestamp = now,
        )
  }

  fun toMacroActions(steps: List<RecordedStep> = _recordedSteps.value): List<MacroAction> {
    val result = mutableListOf<MacroAction>()
    steps.forEachIndexed { idx, step ->
      if (idx > 0 && step.delayBeforeMs >= 150L) {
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
        }
      result +=
        MacroAction(
          id = UUID.randomUUID().toString(),
          type = actionType,
          label = step.label,
          summary = step.summary,
          params = step.params,
        )
    }
    return result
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

  fun replaySteps(
    executor: SystemActionExecutor,
    onLogResult: suspend (ExecutionLog) -> Unit,
    onInteractiveTextEcho: (String) -> Unit = {},
    onComplete: (String) -> Unit = {},
  ) {
    val steps = _recordedSteps.value
    if (steps.isEmpty() || _isReplaying.value) return
    _isRecording.value = false
    playbackJob?.cancel()
    playbackJob =
      scope.launch {
        val started = System.currentTimeMillis()
        _isReplaying.value = true
        val traces = mutableListOf<String>()
        var anyWarning = false
        try {
          steps.forEachIndexed { idx, step ->
            if (idx > 0 && step.delayBeforeMs >= 120L) {
              delay(step.delayBeforeMs.coerceAtMost(2500L))
            }
            _playbackCursor.value =
              PlaybackCursorState(
                stepIndex = idx,
                totalSteps = steps.size,
                stepLabel = step.label,
                normX = step.normX,
                normY = step.normY,
                isSwipe = step.kind == RecordedStepKind.SWIPE,
                normEndX = step.normEndX,
                normEndY = step.normEndY,
              )

            val action =
              when (step.kind) {
                RecordedStepKind.TAP ->
                  MacroAction(step.id, ActionType.SCREEN_TAP, step.label, step.summary, step.params)
                RecordedStepKind.LONG_PRESS ->
                  MacroAction(step.id, ActionType.LONG_PRESS, step.label, step.summary, step.params)
                RecordedStepKind.SWIPE ->
                  MacroAction(step.id, ActionType.SCREEN_SWIPE, step.label, step.summary, step.params)
                RecordedStepKind.CLICK_TEXT ->
                  MacroAction(
                    step.id,
                    ActionType.CLICK_NODE_BY_TEXT,
                    step.label,
                    step.summary,
                    step.params,
                  )
                RecordedStepKind.INPUT_TEXT -> {
                  onInteractiveTextEcho(step.params["text"].orEmpty())
                  MacroAction(step.id, ActionType.INPUT_TEXT, step.label, step.summary, step.params)
                }
                RecordedStepKind.APP_SWITCH ->
                  MacroAction(step.id, ActionType.LAUNCH_APP, step.label, step.summary, step.params)
              }

            val outcome = executor.executeAction(action) { ScriptExecutionResult(true, emptyList(), 0L) }
            traces += outcome.message
            if (outcome.partialWarning) anyWarning = true
            delay(280L)
          }
          val duration = (System.currentTimeMillis() - started).coerceAtLeast(1L)
          onLogResult(
            ExecutionLog(
              macroId = null,
              macroName = "Recorded Replay (${steps.size} steps)",
              triggerSummary = "Action Recorder Playback",
              status = if (anyWarning) ExecutionStatus.PARTIAL else ExecutionStatus.SUCCESS,
              durationMs = duration,
              details = traces.joinToString(" • "),
            )
          )
          onComplete("Replayed ${steps.size} recorded step(s) in ${duration}ms")
        } finally {
          _playbackCursor.value = null
          _isReplaying.value = false
        }
      }
  }

  fun stopReplay() {
    playbackJob?.cancel()
    _playbackCursor.value = null
    _isReplaying.value = false
  }
}
