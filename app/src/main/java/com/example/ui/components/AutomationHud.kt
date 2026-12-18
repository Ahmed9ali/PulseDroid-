package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.FieldType
import com.example.engine.PlaybackCursorState
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPhase
import com.example.engine.ReplayFailureInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationHud(
  phase: RecorderPhase,
  isPaused: Boolean,
  steps: List<RecordedStep>,
  playbackCursor: PlaybackCursorState?,
  replayFailure: ReplayFailureInfo?,
  repickStepId: String?,
  isDockedTop: Boolean,
  isCollapsed: Boolean,
  onToggleDockPosition: () -> Unit,
  onToggleCollapse: () -> Unit,
  onCancel: () -> Unit,
  onTogglePause: () -> Unit,
  onStopAndSave: () -> Unit,
  onStopReplay: () -> Unit,
  onDeleteStep: (String) -> Unit,
  onAssignFieldType: (stepId: String, fieldType: FieldType, customName: String, fixedValue: String) -> Unit,
  onRequestRepick: (String) -> Unit,
  onCancelRepick: () -> Unit,
  onDismissFailure: () -> Unit,
  onOpenApp: () -> Unit,
  onDragDelta: (Float, Float) -> Unit,
  onModalVisibilityChange: (Boolean) -> Unit,
  rowProgressText: String? = null,
  isWaitingForUser: Boolean = false,
  userPauseMessage: String = "",
  onContinueUserPause: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var assigningStep by remember { mutableStateOf<RecordedStep?>(null) }

  LaunchedEffect(assigningStep) {
    onModalVisibilityChange(assigningStep != null)
  }

  val infiniteTransition = rememberInfiniteTransition(label = "hud_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 1f,
      targetValue = 0.35f,
      animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
      label = "pulse_alpha",
    )

  if (isCollapsed) {
    CollapsedHudBubble(
      phase = phase,
      isPaused = isPaused,
      stepCount = steps.size,
      pulseAlpha = pulseAlpha,
      onExpand = onToggleCollapse,
      onDragDelta = onDragDelta,
      modifier = modifier,
    )
    return
  }

  val titleText =
    when {
      repickStepId != null -> "◎ Tap element to re-pick"
      isWaitingForUser -> "⏸ Action Required"
      phase == RecorderPhase.RECORDING -> "● Recording"
      phase == RecorderPhase.PAUSED -> "Paused"
      phase == RecorderPhase.SAVING -> "Saving…"
      phase == RecorderPhase.REPLAYING && isPaused -> "Replay Paused"
      phase == RecorderPhase.REPLAYING -> "▶ Replaying"
      replayFailure != null -> "Replay Failed"
      else -> "Recorder Ready"
    }

  val subtitleText =
    when {
      repickStepId != null -> "Tap the target control in the app below"
      isWaitingForUser ->
        "Action required: ${userPauseMessage.ifBlank { "Complete captcha/OTP, then tap Continue" }}"
      phase == RecorderPhase.REPLAYING && playbackCursor != null -> {
        val rowPrefix = if (!rowProgressText.isNullOrBlank()) "$rowProgressText · " else ""
        "${rowPrefix}Step ${playbackCursor.stepIndex + 1} of ${playbackCursor.totalSteps} · ${playbackCursor.stepLabel}"
      }
      replayFailure != null ->
        "Step ${replayFailure.stepIndex + 1} failed: ${replayFailure.reason}"
      else -> "${steps.size} step(s) captured"
    }

  val accentColor =
    when {
      repickStepId != null -> MaterialTheme.colorScheme.tertiary
      isWaitingForUser -> MaterialTheme.colorScheme.secondary
      phase == RecorderPhase.RECORDING -> MaterialTheme.colorScheme.error
      phase == RecorderPhase.PAUSED -> MaterialTheme.colorScheme.secondary
      phase == RecorderPhase.SAVING -> MaterialTheme.colorScheme.primary
      phase == RecorderPhase.REPLAYING -> MaterialTheme.colorScheme.tertiary
      replayFailure != null -> MaterialTheme.colorScheme.error
      else -> MaterialTheme.colorScheme.primary
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
    tonalElevation = 8.dp,
    shadowElevation = 12.dp,
    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
    modifier = modifier.fillMaxWidth().widthIn(max = 420.dp).padding(horizontal = 10.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Draggable header bar
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .pointerInput(Unit) {
              detectDragGestures { change, dragAmount ->
                change.consume()
                onDragDelta(dragAmount.x, dragAmount.y)
              }
            }
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier.size(10.dp)
              .alpha(if (phase == RecorderPhase.RECORDING || phase == RecorderPhase.REPLAYING && !isPaused) pulseAlpha else 1f)
              .clip(CircleShape)
              .background(accentColor)
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = titleText,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitleText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onToggleDockPosition,
          modifier = Modifier.testTag("hud_toggle_position"),
        ) {
          Icon(
            imageVector =
              if (isDockedTop) Icons.Filled.VerticalAlignBottom
              else Icons.Filled.VerticalAlignTop,
            contentDescription = if (isDockedTop) "Move panel to bottom" else "Move panel to top",
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(
          onClick = onToggleCollapse,
          modifier = Modifier.testTag("hud_collapse_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.CloseFullscreen,
            contentDescription = "Collapse to bubble",
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (repickStepId != null) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f))
              .padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              Icons.Filled.GpsFixed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Text(
              "Re-picking selector — tap the control on screen",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          TextButton(onClick = onCancelRepick, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("Cancel")
          }
        }
      }

      // Replay failure banner
      AnimatedVisibility(visible = replayFailure != null) {
        replayFailure?.let { fail ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Filled.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Step ${fail.stepIndex + 1} (${fail.stepLabel}): ${fail.reason}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

      // Inline Assign Field Type picker when active
      val editingStep = assigningStep
      if (editingStep != null) {
        AssignFieldTypePanel(
          step = editingStep,
          onApply = { fieldType, customName, fixedVal ->
            onAssignFieldType(editingStep.id, fieldType, customName, fixedVal)
            assigningStep = null
          },
          onCancel = { assigningStep = null },
        )
      } else {
        // Step list (~3 rows visible, auto-scrolling to newest or active replay step)
        val listState = rememberLazyListState()
        LaunchedEffect(steps.size, playbackCursor?.stepIndex, phase) {
          when {
            phase == RecorderPhase.REPLAYING && playbackCursor != null && steps.isNotEmpty() -> {
              listState.animateScrollToItem(playbackCursor.stepIndex.coerceIn(0, steps.lastIndex))
            }
            steps.isNotEmpty() -> {
              listState.animateScrollToItem(steps.lastIndex)
            }
          }
        }

        if (steps.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text =
                if (phase == RecorderPhase.PAUSED) "Paused — tap Resume to capture steps"
                else "Interact with the app to record steps",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(max = 162.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            itemsIndexed(items = steps, key = { _, s -> s.id }) { idx, step ->
              val isActiveReplay =
                phase == RecorderPhase.REPLAYING && playbackCursor?.stepIndex == idx
              val isFailedStep = replayFailure?.stepIndex == idx
              HudStepRow(
                index = idx,
                step = step,
                isActiveReplay = isActiveReplay,
                isFailed = isFailedStep,
                allowEdit = phase == RecorderPhase.RECORDING || phase == RecorderPhase.PAUSED,
                onChipClick = { assigningStep = step },
                onVerifyBadgeClick = {
                  if (!step.verified) {
                    onRequestRepick(step.id)
                  }
                },
                onDelete = { onDeleteStep(step.id) },
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // Action footer buttons
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          when {
            isWaitingForUser -> {
              Button(
                onClick = onContinueUserPause,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("hud_continue_user_pause"),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Continue", maxLines = 1)
              }
              OutlinedButton(
                onClick = onStopReplay,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hud_replay_stop"),
              ) {
                Text("Stop", maxLines = 1)
              }
            }
            phase == RecorderPhase.REPLAYING -> {
              FilledTonalButton(
                onClick = onTogglePause,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hud_replay_pause"),
              ) {
                Icon(
                  if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isPaused) "Resume" else "Pause", maxLines = 1)
              }
              Button(
                onClick = onStopReplay,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                  ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hud_replay_stop"),
              ) {
                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Stop", maxLines = 1)
              }
            }
            replayFailure != null -> {
              OutlinedButton(
                onClick = onDismissFailure,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Text("Dismiss", maxLines = 1)
              }
              Button(
                onClick = {
                  onDismissFailure()
                  onOpenApp()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Text("Open PulseDroid", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
            phase == RecorderPhase.SAVING -> {
              Button(
                onClick = onOpenApp,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Finish Saving in PulseDroid")
              }
            }
            else -> {
              OutlinedButton(
                onClick = onCancel,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hud_cancel_button"),
              ) {
                Text("Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              FilledTonalButton(
                onClick = onTogglePause,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hud_pause_button"),
              ) {
                Icon(
                  if (phase == RecorderPhase.PAUSED) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  if (phase == RecorderPhase.PAUSED) "Resume" else "Pause",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Button(
                onClick = onStopAndSave,
                enabled = steps.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier =
                  Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("hud_stop_save_button"),
              ) {
                Text("Stop & Save", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CollapsedHudBubble(
  phase: RecorderPhase,
  isPaused: Boolean,
  stepCount: Int,
  pulseAlpha: Float,
  onExpand: () -> Unit,
  onDragDelta: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dotColor =
    when {
      phase == RecorderPhase.RECORDING -> MaterialTheme.colorScheme.error
      phase == RecorderPhase.PAUSED -> MaterialTheme.colorScheme.secondary
      phase == RecorderPhase.REPLAYING -> MaterialTheme.colorScheme.tertiary
      else -> MaterialTheme.colorScheme.primary
    }

  Surface(
    onClick = onExpand,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
    shadowElevation = 10.dp,
    tonalElevation = 8.dp,
    border = BorderStroke(2.dp, dotColor.copy(alpha = 0.75f)),
    modifier =
      modifier
        .size(56.dp)
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            onDragDelta(dragAmount.x, dragAmount.y)
          }
        }
        .testTag("hud_bubble"),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(10.dp)
            .alpha(
              if ((phase == RecorderPhase.RECORDING || phase == RecorderPhase.REPLAYING) && !isPaused)
                pulseAlpha
              else 1f
            )
            .clip(CircleShape)
            .background(dotColor)
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = stepCount.toString(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun HudStepRow(
  index: Int,
  step: RecordedStep,
  isActiveReplay: Boolean,
  isFailed: Boolean,
  allowEdit: Boolean,
  onChipClick: () -> Unit,
  onVerifyBadgeClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val bgColor by
    animateColorAsState(
      targetValue =
        when {
          isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
          isActiveReplay -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
          !step.verified -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
          else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
      label = "hud_row_bg",
    )
  val borderColor =
    when {
      isFailed -> MaterialTheme.colorScheme.error
      isActiveReplay -> MaterialTheme.colorScheme.tertiary
      !step.verified -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
      else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

  val fieldType = step.resolvedFieldType
  val showChip =
    step.kind == RecordedStepKind.INPUT_TEXT || fieldType != FieldType.UNKNOWN
  val chipText =
    when {
      fieldType == FieldType.CUSTOM && step.customFieldName.isNotBlank() ->
        step.customFieldName.take(12)
      fieldType != FieldType.UNKNOWN -> fieldType.chipLabel
      else -> "Assign"
    }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border = BorderStroke(if (isActiveReplay || isFailed) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Index badge
      Box(
        modifier =
          Modifier.size(22.dp)
            .clip(CircleShape)
            .background(
              if (isActiveReplay) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primaryContainer
            ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = (index + 1).toString(),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color =
            if (isActiveReplay) MaterialTheme.colorScheme.onTertiary
            else MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }

      // Label
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = step.displayLabel,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = step.selectorSummary,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Type chip or "Assign" chip
      if (showChip) {
        val isUnknown = fieldType == FieldType.UNKNOWN
        Surface(
          shape = RoundedCornerShape(8.dp),
          color =
            if (isUnknown) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.primaryContainer,
          modifier =
            Modifier.heightIn(min = 28.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(enabled = allowEdit) { onChipClick() },
        ) {
          Text(
            text = chipText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color =
              if (isUnknown) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
          )
        }
      }

      // Verification ✓ / ✗ badge (tappable on ✗ to re-pick)
      Box(
        modifier =
          Modifier.size(28.dp)
            .clip(CircleShape)
            .clickable(enabled = allowEdit && !step.verified) { onVerifyBadgeClick() },
        contentAlignment = Alignment.Center,
      ) {
        if (step.verified) {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = "Verified unique selector",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        } else {
          Icon(
            Icons.Filled.ErrorOutline,
            contentDescription = "Unverified selector — tap to re-pick",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      // Delete × button
      if (allowEdit) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            Icons.Filled.Close,
            contentDescription = "Delete step ${index + 1}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignFieldTypePanel(
  step: RecordedStep,
  onApply: (FieldType, String, String) -> Unit,
  onCancel: () -> Unit,
) {
  var selected by remember(step.id) { mutableStateOf(step.resolvedFieldType) }
  var customName by remember(step.id) { mutableStateOf(step.customFieldName) }
  var fixedValue by remember(step.id) { mutableStateOf(step.fixedValue) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(max = 310.dp)
        .verticalScroll(rememberScrollState())
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "Assign Field Type",
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FieldType.assignableTypes.forEach { ft ->
        FilterChip(
          selected = selected == ft,
          onClick = { selected = ft },
          label = { Text(ft.chipLabel, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }
    if (selected == FieldType.CUSTOM) {
      OutlinedTextField(
        value = customName,
        onValueChange = { customName = it },
        label = { Text("Custom Field Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    OutlinedTextField(
      value = fixedValue,
      onValueChange = { fixedValue = it },
      label = { Text("Fixed Value (optional)") },
      placeholder = { Text("Leave blank to use selected Profile") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(onClick = onCancel) { Text("Cancel") }
      Spacer(Modifier.width(6.dp))
      Button(
        onClick = { onApply(selected, customName, fixedValue) },
        enabled = selected != FieldType.UNKNOWN,
      ) {
        Text("Apply")
      }
    }
  }
}
