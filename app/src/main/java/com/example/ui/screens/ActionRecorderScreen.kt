package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.engine.PlaybackCursorState
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.PulsingRecordOrb
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionRecorderScreen(
  isRecording: Boolean,
  isReplaying: Boolean,
  recordedSteps: List<RecordedStep>,
  playbackCursor: PlaybackCursorState?,
  sandboxText: String,
  isAccessibilityConnected: Boolean,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onClearRecording: () -> Unit,
  onRemoveStep: (String) -> Unit,
  onReplay: () -> Unit,
  onStopReplay: () -> Unit,
  onSaveAsMacro: (String) -> Unit,
  onSandboxTextChange: (String) -> Unit,
  onRecordInAppStep: (
    kind: RecordedStepKind,
    label: String,
    summary: String,
    params: Map<String, String>,
    normX: Float?,
    normY: Float?,
    normEndX: Float?,
    normEndY: Float?,
  ) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  val displayMetrics = remember(context) { context.resources.displayMetrics }
  val screenW = displayMetrics.widthPixels.toFloat().coerceAtLeast(1080f)
  val screenH = displayMetrics.heightPixels.toFloat().coerceAtLeast(2200f)

  var showSaveDialog by remember { mutableStateOf(false) }
  var macroNameInput by remember { mutableStateOf("") }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Action Recorder",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("recorder_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (recordedSteps.isNotEmpty() && !isRecording && !isReplaying) {
            IconButton(
              onClick = {
                haptics.reject()
                onClearRecording()
              },
              modifier = Modifier.testTag("clear_recording_button"),
            ) {
              Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear recording")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // Recorder Control Card
      item(key = "recorder_controls") {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (isRecording) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
              else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
          tonalElevation = 4.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              PulsingRecordOrb(isRecording = isRecording, isReplaying = isReplaying)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text =
                    when {
                      isRecording -> "Recording User Actions"
                      isReplaying -> "Executing Recorded Flow"
                      else -> "Behavior Recorder Ready"
                    },
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text =
                    if (isAccessibilityConnected)
                      "Captures both in-app pad & external app events"
                    else "Use Capture Pad below, or enable Accessibility for other apps",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (!isAccessibilityConnected) {
              AssistChip(
                onClick = {
                  haptics.click()
                  onOpenAccessibilitySettings()
                },
                label = { Text("Enable Accessibility for cross-app capture & replay") },
                leadingIcon = {
                  Icon(
                    Icons.Outlined.AccessibilityNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                colors =
                  AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                  ),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  if (isRecording) {
                    haptics.toggle(false)
                    onStopRecording()
                  } else {
                    haptics.confirm()
                    onStartRecording()
                  }
                },
                colors =
                  if (isRecording)
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.error,
                      contentColor = MaterialTheme.colorScheme.onError,
                    )
                  else ButtonDefaults.buttonColors(),
                modifier = Modifier.weight(1f).testTag("record_toggle_button"),
              ) {
                Icon(
                  imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isRecording) "Stop" else "Record")
              }

              FilledTonalButton(
                onClick = {
                  if (isReplaying) {
                    haptics.click()
                    onStopReplay()
                  } else {
                    haptics.confirm()
                    onReplay()
                  }
                },
                enabled = recordedSteps.isNotEmpty() && !isRecording,
                modifier = Modifier.weight(1f).testTag("replay_recording_button"),
              ) {
                if (isReplaying) {
                  ContainedLoadingIndicator(modifier = Modifier.size(18.dp))
                } else {
                  Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (isReplaying) "Stop" else "Execute")
              }
            }

            AnimatedVisibility(
              visible = recordedSteps.isNotEmpty() && !isRecording && !isReplaying,
              enter = expandVertically(spring()) + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              OutlinedButton(
                onClick = {
                  haptics.click()
                  macroNameInput = "Recorded Flow (${recordedSteps.size} steps)"
                  showSaveDialog = true
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth().testTag("save_recording_macro_button"),
              ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Recorded Sequence as Macro", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      // Interactive Touch & UI Capture Sandbox
      item(key = "capture_pad") {
        InteractiveCapturePad(
          isRecording = isRecording,
          isReplaying = isReplaying,
          playbackCursor = playbackCursor,
          sandboxText = sandboxText,
          screenW = screenW,
          screenH = screenH,
          onSandboxTextChange = { txt ->
            onSandboxTextChange(txt)
            if (isRecording && txt.isNotBlank()) {
              onRecordInAppStep(
                RecordedStepKind.INPUT_TEXT,
                "Type '${txt.take(20)}'",
                "Sandbox text entry",
                mapOf("text" to txt),
                null,
                null,
                null,
                null,
              )
            }
          },
          onPadTap = { normX, normY, isLong ->
            val px = (normX * screenW).roundToInt()
            val py = (normY * screenH).roundToInt()
            if (isRecording) {
              haptics.confirm()
              onRecordInAppStep(
                if (isLong) RecordedStepKind.LONG_PRESS else RecordedStepKind.TAP,
                if (isLong) "Long Press ($px, $py)" else "Tap ($px, $py)",
                "Touch pad coordinates",
                mapOf(
                  "x" to px.toString(),
                  "y" to py.toString(),
                  "durationMs" to if (isLong) "750" else "60",
                ),
                normX,
                normY,
                null,
                null,
              )
            } else {
              haptics.tick()
            }
          },
          onPadSwipe = { sx, sy, ex, ey ->
            val px1 = (sx * screenW).roundToInt()
            val py1 = (sy * screenH).roundToInt()
            val px2 = (ex * screenW).roundToInt()
            val py2 = (ey * screenH).roundToInt()
            if (isRecording) {
              haptics.confirm()
              onRecordInAppStep(
                RecordedStepKind.SWIPE,
                "Swipe ($px1,$py1) → ($px2,$py2)",
                "Duration: 320ms",
                mapOf(
                  "startX" to px1.toString(),
                  "startY" to py1.toString(),
                  "endX" to px2.toString(),
                  "endY" to py2.toString(),
                  "durationMs" to "320",
                ),
                sx,
                sy,
                ex,
                ey,
              )
            }
          },
          onQuickButtonClick = { label ->
            if (isRecording) {
              haptics.confirm()
              onRecordInAppStep(
                RecordedStepKind.CLICK_TEXT,
                "Click '$label'",
                "UI button interaction",
                mapOf("targetText" to label),
                null,
                null,
                null,
                null,
              )
            } else {
              haptics.click()
            }
          },
        )
      }

      if (recordedSteps.isNotEmpty()) {
        item(key = "timeline_header") {
          Text(
            text = "Recorded Timeline (${recordedSteps.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      itemsIndexed(items = recordedSteps, key = { _, step -> step.id }) { index, step ->
        val isActivePlayback = playbackCursor?.stepIndex == index
        val borderColor by
          animateColorAsState(
            targetValue =
              if (isActivePlayback) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            label = "step_border",
          )

        val stepIcon =
          when (step.kind) {
            RecordedStepKind.TAP, RecordedStepKind.LONG_PRESS -> Icons.Filled.TouchApp
            RecordedStepKind.SWIPE -> Icons.Filled.Gesture
            RecordedStepKind.CLICK_TEXT -> Icons.Filled.PlayArrow
            RecordedStepKind.INPUT_TEXT -> Icons.Filled.Keyboard
            RecordedStepKind.APP_SWITCH -> Icons.Filled.Apps
          }

        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .animateItem(placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
          shape = MaterialTheme.shapes.large,
          color =
            if (isActivePlayback) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(if (isActivePlayback) 2.dp else 1.dp, borderColor),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = stepIcon,
              contentDescription = null,
              tint =
                if (isActivePlayback) MaterialTheme.colorScheme.tertiary
                else pulseColors.actionAccent,
              modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  "${index + 1}. ${step.label}",
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (index > 0 && step.delayBeforeMs > 0L) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  ) {
                    Text(
                      text = "+${step.delayBeforeMs}ms",
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Text(
                text = step.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = {
                haptics.reject()
                onRemoveStep(step.id)
              }
            ) {
              Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "Remove recorded step",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      title = { Text("Save Recorded Macro") },
      text = {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
          OutlinedTextField(
            value = macroNameInput,
            onValueChange = { macroNameInput = it },
            label = { Text("Macro Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            onSaveAsMacro(macroNameInput.trim())
            showSaveDialog = false
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun InteractiveCapturePad(
  isRecording: Boolean,
  isReplaying: Boolean,
  playbackCursor: PlaybackCursorState?,
  sandboxText: String,
  screenW: Float,
  screenH: Float,
  onSandboxTextChange: (String) -> Unit,
  onPadTap: (Float, Float, Boolean) -> Unit,
  onPadSwipe: (Float, Float, Float, Float) -> Unit,
  onQuickButtonClick: (String) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  var padSize by remember { mutableStateOf(IntSize(1, 1)) }
  var lastDot by remember { mutableStateOf<Offset?>(null) }
  var dragStart by remember { mutableStateOf<Offset?>(null) }
  var dragEnd by remember { mutableStateOf<Offset?>(null) }

  val targetCursor =
    when {
      isReplaying && playbackCursor?.normX != null && playbackCursor.normY != null ->
        Offset(playbackCursor.normX * padSize.width, playbackCursor.normY * padSize.height)
      lastDot != null -> lastDot!!
      else -> Offset(padSize.width * 0.5f, padSize.height * 0.5f)
    }

  val animatedCursor by
    animateOffsetAsState(
      targetValue = targetCursor,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "playback_cursor",
    )

  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border =
      BorderStroke(
        1.dp,
        if (isRecording) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "Live Action Capture Pad",
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = if (isRecording) "REC • Touch or type" else "Press Record above",
          style = MaterialTheme.typography.labelSmall,
          color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Touch & Swipe surface
      val primaryColor = MaterialTheme.colorScheme.primary
      val secondaryColor = MaterialTheme.colorScheme.secondary
      val tertiaryColor = MaterialTheme.colorScheme.tertiary
      val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

      Surface(
        modifier = Modifier.fillMaxWidth().height(190.dp).testTag("recorder_capture_pad"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .onSizeChanged { padSize = it }
              .pointerInput(isRecording) {
                detectTapGestures(
                  onTap = { pos ->
                    lastDot = pos
                    dragStart = null
                    dragEnd = null
                    val nx = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val ny = (pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onPadTap(nx, ny, false)
                  },
                  onLongPress = { pos ->
                    lastDot = pos
                    dragStart = null
                    dragEnd = null
                    val nx = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val ny = (pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onPadTap(nx, ny, true)
                  },
                )
              }
              .pointerInput(isRecording) {
                detectDragGestures(
                  onDragStart = { start ->
                    dragStart = start
                    dragEnd = start
                    lastDot = start
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    dragEnd = change.position
                    lastDot = change.position
                    if (isRecording) haptics.gestureStep()
                  },
                  onDragEnd = {
                    val s = dragStart
                    val e = dragEnd
                    if (s != null && e != null && hypot(e.x - s.x, e.y - s.y) > 24f) {
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      onPadSwipe(
                        (s.x / w).coerceIn(0f, 1f),
                        (s.y / h).coerceIn(0f, 1f),
                        (e.x / w).coerceIn(0f, 1f),
                        (e.y / h).coerceIn(0f, 1f),
                      )
                    }
                  },
                )
              }
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = size.width / 4f
            val stepY = size.height / 4f
            for (i in 1..3) {
              drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), 1.dp.toPx())
              drawLine(gridColor, Offset(0f, stepY * i), Offset(size.width, stepY * i), 1.dp.toPx())
            }

            val s = dragStart
            val e = dragEnd
            if (s != null && e != null) {
              drawLine(secondaryColor, s, e, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            }

            if (isReplaying && playbackCursor?.isSwipe == true &&
                playbackCursor.normX != null && playbackCursor.normY != null &&
                playbackCursor.normEndX != null && playbackCursor.normEndY != null
            ) {
              drawLine(
                color = tertiaryColor,
                start = Offset(playbackCursor.normX * size.width, playbackCursor.normY * size.height),
                end = Offset(playbackCursor.normEndX * size.width, playbackCursor.normEndY * size.height),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
              )
            }

            if (lastDot != null || (isReplaying && playbackCursor?.normX != null)) {
              val dotColor = if (isReplaying) tertiaryColor else primaryColor
              drawCircle(dotColor, radius = 12.dp.toPx(), center = animatedCursor)
              drawCircle(
                dotColor.copy(alpha = 0.3f),
                radius = 24.dp.toPx(),
                center = animatedCursor,
                style = Stroke(2.dp.toPx()),
              )
            }
          }

          Text(
            text =
              if (lastDot != null) {
                val px = ((lastDot!!.x / padSize.width.coerceAtLeast(1)) * screenW).roundToInt()
                val py = ((lastDot!!.y / padSize.height.coerceAtLeast(1)) * screenH).roundToInt()
                "Tap / Drag Swipe • ($px, $py)"
              } else {
                "Tap, Long Press, or Drag Swipe here"
              },
            style = CodeTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
          )
        }
      }

      // Interactive UI action buttons & input test bed
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = { onQuickButtonClick("Confirm") },
          modifier = Modifier.weight(1f),
        ) {
          Text("Confirm")
        }
        FilledTonalButton(
          onClick = { onQuickButtonClick("Continue") },
          modifier = Modifier.weight(1f),
        ) {
          Text("Continue")
        }
      }

      OutlinedTextField(
        value = sandboxText,
        onValueChange = onSandboxTextChange,
        label = { Text("Sample Text Input (Captured while recording)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
      )
    }
  }
}
