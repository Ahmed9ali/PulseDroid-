package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.ui.components.PulseDialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.DefaultDataProfile
import com.example.domain.model.MacroAction
import com.example.engine.ActionRecorderEngine
import com.example.engine.FieldType
import com.example.engine.PlaybackCursorState
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPhase
import com.example.engine.ReplayFailureInfo
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.PulsingRecordOrb
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class LaunchableAppInfo(
  val packageName: String,
  val label: String,
)

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalLayoutApi::class,
)
@Composable
fun ActionRecorderScreen(
  recorderPhase: RecorderPhase,
  isRecording: Boolean,
  isPaused: Boolean,
  isReplaying: Boolean,
  recordedSteps: List<RecordedStep>,
  playbackCursor: PlaybackCursorState?,
  replayFailure: ReplayFailureInfo?,
  pendingSavePrompt: Boolean,
  defaultProfiles: List<DefaultDataProfile>,
  selectedProfileId: String?,
  sandboxText: String,
  isAccessibilityConnected: Boolean,
  onStartRecording: () -> Unit,
  onStartRecordingInApp: (String) -> Unit,
  onTogglePause: () -> Unit,
  onStopRecording: () -> Unit,
  onClearRecording: () -> Unit,
  onRemoveStep: (String) -> Unit,
  onAssignFieldType: (stepId: String, fieldType: FieldType, customName: String, fixedValue: String) -> Unit,
  onUpdateStepTimeout: (stepId: String, timeoutMs: Long) -> Unit,
  onSelectProfile: (String?) -> Unit,
  onConsumePendingSavePrompt: () -> Unit,
  onClearReplayFailure: () -> Unit,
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
  onOpenStepEditor: () -> Unit = {},
  onOpenRepeatRunner: () -> Unit = onOpenStepEditor,
  onOpenSchedules: () -> Unit = {},
  returnToEditor: Boolean = false,
  onApplyToMacro: (List<MacroAction>) -> Unit = {},
  onCancelReturnToEditor: () -> Unit = {},
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val handleBack = {
    if (returnToEditor) onCancelReturnToEditor() else onBack()
  }
  BackHandler(onBack = handleBack)

  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  val displayMetrics = remember(context) { context.resources.displayMetrics }
  val screenW = displayMetrics.widthPixels.toFloat().coerceAtLeast(1080f)
  val screenH = displayMetrics.heightPixels.toFloat().coerceAtLeast(2200f)

  var showSaveDialog by remember { mutableStateOf(false) }
  var macroNameInput by remember { mutableStateOf("") }
  var showAppPicker by remember { mutableStateOf(false) }
  var didAutoOpenAppPicker by rememberSaveable { mutableStateOf(false) }
  var editingStep by remember { mutableStateOf<RecordedStep?>(null) }
  var showProfileMenu by remember { mutableStateOf(false) }

  LaunchedEffect(returnToEditor, isRecording, pendingSavePrompt) {
    if (returnToEditor && !didAutoOpenAppPicker && !isRecording && !pendingSavePrompt && recordedSteps.isEmpty()) {
      didAutoOpenAppPicker = true
      showAppPicker = true
    }
  }

  LaunchedEffect(pendingSavePrompt, returnToEditor) {
    if (pendingSavePrompt && recordedSteps.isNotEmpty()) {
      if (returnToEditor) {
        val converted = ActionRecorderEngine().toMacroActions(recordedSteps, includeInterStepDelays = false)
        onConsumePendingSavePrompt()
        onApplyToMacro(converted)
      } else {
        macroNameInput = "Recorded Flow (${recordedSteps.size} steps)"
        showSaveDialog = true
        onConsumePendingSavePrompt()
      }
    }
  }

  val activeProfile =
    defaultProfiles.firstOrNull { it.id == selectedProfileId } ?: defaultProfiles.firstOrNull()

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
              handleBack()
            },
            modifier = Modifier.testTag("recorder_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = {
              haptics.click()
              onOpenSchedules()
            },
            modifier = Modifier.testTag("recorder_schedules_button"),
          ) {
            Icon(Icons.Filled.Schedule, contentDescription = "Schedules")
          }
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
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Android 13+ Accessibility onboarding card
      if (!isAccessibilityConnected) {
        item(key = "accessibility_onboarding") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("recorder_accessibility_onboarding"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  Icons.Outlined.AccessibilityNew,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = stringResource(R.string.accessibility_restricted_settings_title),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              Text(
                text =
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    stringResource(R.string.accessibility_restricted_settings_body)
                  } else {
                    "Enable PulseDroid in Accessibility settings to record actions and show the live floating HUD over other apps."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                  onClick = {
                    haptics.click()
                    onOpenAccessibilitySettings()
                  },
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text("Open Accessibility Settings")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  TextButton(
                    onClick = {
                      runCatching {
                        context.startActivity(
                          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                          }
                        )
                      }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text("App Info")
                  }
                }
              }
            }
          }
        }
      }

      // Replay failure alert banner
      if (replayFailure != null) {
        item(key = "replay_failure_banner") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("recorder_failure_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Step ${replayFailure.stepIndex + 1} failed (${replayFailure.stepLabel})",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = replayFailure.reason,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
              TextButton(onClick = onClearReplayFailure) {
                Text("Dismiss")
              }
            }
          }
        }
      }

      // Recorder Control Card
      item(key = "recorder_controls") {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              when {
                isRecording && !isPaused -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                isReplaying -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
              },
            ),
          tonalElevation = 4.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              PulsingRecordOrb(
                isRecording = isRecording && !isPaused,
                isReplaying = isReplaying && !isPaused,
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text =
                    when {
                      recorderPhase == RecorderPhase.PAUSED -> "Recording Paused"
                      isRecording -> "● Recording Live HUD"
                      isReplaying && isPaused -> "Replay Paused"
                      isReplaying -> "Executing Recorded Flow"
                      else -> "Live Action Recorder"
                    },
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text =
                    if (isAccessibilityConnected)
                      "Pick an app to launch with the floating recording HUD"
                    else "Use Capture Pad below, or enable Accessibility for other apps",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            // DefaultDataProfile selector for replay value resolution
            Box(modifier = Modifier.fillMaxWidth()) {
              Surface(
                onClick = { if (defaultProfiles.isNotEmpty()) showProfileMenu = true },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("recorder_profile_selector"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Replay Data Profile",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text =
                        activeProfile?.let { "${it.name} (${it.fields.size} fields)" }
                          ?: "No profile yet — create one in My Data",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
              DropdownMenu(
                expanded = showProfileMenu,
                onDismissRequest = { showProfileMenu = false },
              ) {
                defaultProfiles.forEach { profile ->
                  DropdownMenuItem(
                    text = { Text("${profile.name} (${profile.fields.size} fields)") },
                    onClick = {
                      onSelectProfile(profile.id)
                      showProfileMenu = false
                    },
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = {
                  if (isRecording) {
                    haptics.toggle(false)
                    onStopRecording()
                  } else {
                    haptics.confirm()
                    showAppPicker = true
                  }
                },
                colors =
                  if (isRecording)
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.error,
                      contentColor = MaterialTheme.colorScheme.onError,
                    )
                  else ButtonDefaults.buttonColors(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("record_toggle_button"),
              ) {
                Icon(
                  imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isRecording) "Stop" else "Record", maxLines = 1)
              }

              if (isRecording || isReplaying) {
                FilledTonalButton(
                  onClick = {
                    haptics.tick()
                    onTogglePause()
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("record_pause_button"),
                ) {
                  Icon(
                    if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(if (isPaused) "Resume" else "Pause", maxLines = 1)
                }
              } else {
                FilledTonalButton(
                  onClick = {
                    haptics.confirm()
                    onReplay()
                  },
                  enabled = recordedSteps.isNotEmpty(),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("replay_recording_button"),
                ) {
                  Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Replay", maxLines = 1)
                }
              }

              if (isReplaying) {
                Button(
                  onClick = {
                    haptics.click()
                    onStopReplay()
                  },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.error,
                      contentColor = MaterialTheme.colorScheme.onError,
                    ),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  ContainedLoadingIndicator(modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Stop", maxLines = 1)
                }
              }
            }

            AnimatedVisibility(
              visible = recordedSteps.isNotEmpty() && !isRecording && !isReplaying,
              enter = expandVertically(spring()) + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilledTonalButton(
                    onClick = {
                      haptics.click()
                      onOpenStepEditor()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_step_editor_button"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Steps", maxLines = 1)
                  }
                  FilledTonalButton(
                    onClick = {
                      haptics.click()
                      onOpenRepeatRunner()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_repeat_runner_shortcut"),
                  ) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Repeat Run", maxLines = 1)
                  }
                }
                if (returnToEditor) {
                  Button(
                    onClick = {
                      haptics.confirm()
                      val converted = ActionRecorderEngine().toMacroActions(recordedSteps, includeInterStepDelays = false)
                      onApplyToMacro(converted)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apply_recorded_actions_button"),
                  ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add ${recordedSteps.size} Step(s) to Macro", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                } else {
                  OutlinedButton(
                    onClick = {
                      haptics.click()
                      macroNameInput = "Recorded Flow (${recordedSteps.size} steps)"
                      showSaveDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_recording_macro_button"),
                  ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Recorded Sequence as Macro", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
              }
            }
          }
        }
      }

      // Interactive Touch & UI Capture Sandbox
      item(key = "capture_pad") {
        InteractiveCapturePad(
          isRecording = isRecording && !isPaused,
          isReplaying = isReplaying,
          playbackCursor = playbackCursor,
          sandboxText = sandboxText,
          screenW = screenW,
          screenH = screenH,
          onSandboxTextChange = { txt ->
            onSandboxTextChange(txt)
            if (isRecording && !isPaused && txt.isNotBlank()) {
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
            if (isRecording && !isPaused) {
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
            if (isRecording && !isPaused) {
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
            if (isRecording && !isPaused) {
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
        val isFailed = replayFailure?.stepIndex == index
        val borderColor by
          animateColorAsState(
            targetValue =
              when {
                isFailed -> MaterialTheme.colorScheme.error
                isActivePlayback -> MaterialTheme.colorScheme.tertiary
                !step.verified -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
              },
            label = "step_border",
          )

        val stepIcon =
          when (step.kind) {
            RecordedStepKind.TAP, RecordedStepKind.LONG_PRESS -> Icons.Filled.TouchApp
            RecordedStepKind.SWIPE -> Icons.Filled.Gesture
            RecordedStepKind.CLICK_TEXT -> Icons.Filled.PlayArrow
            RecordedStepKind.INPUT_TEXT -> Icons.Filled.Keyboard
            RecordedStepKind.APP_SWITCH -> Icons.Filled.Apps
            RecordedStepKind.WAIT_FOR_ELEMENT -> Icons.Filled.HourglassTop
            RecordedStepKind.FIXED_DELAY -> Icons.Filled.Timer
            RecordedStepKind.PAUSE_FOR_USER -> Icons.Filled.PauseCircle
            RecordedStepKind.SYSTEM_ACTION -> Icons.Filled.SettingsApplications
            RecordedStepKind.CLEAR_APP_DATA -> Icons.Filled.CleaningServices
            RecordedStepKind.IF_EXISTS_CLICK -> Icons.Filled.AdsClick
            RecordedStepKind.AIRPLANE_MODE -> Icons.Filled.AirplanemodeActive
            RecordedStepKind.WAIT_FOR_NETWORK -> Icons.Filled.Wifi
            RecordedStepKind.WAIT_FOR_OTP -> Icons.Filled.Sms
          }

        val fieldType = step.resolvedFieldType
        val showTypeChip =
          step.kind == RecordedStepKind.INPUT_TEXT || fieldType != FieldType.UNKNOWN
        val chipLabel =
          when {
            fieldType == FieldType.CUSTOM && step.customFieldName.isNotBlank() ->
              step.customFieldName
            fieldType != FieldType.UNKNOWN -> fieldType.chipLabel
            else -> "Assign"
          }

        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .animateItem(placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
              .clickable { editingStep = step },
          shape = MaterialTheme.shapes.large,
          color =
            when {
              isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
              isActivePlayback -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
              else -> MaterialTheme.colorScheme.surfaceContainer
            },
          border = BorderStroke(if (isActivePlayback || isFailed) 2.dp else 1.dp, borderColor),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = stepIcon,
              contentDescription = null,
              tint =
                if (isActivePlayback) MaterialTheme.colorScheme.tertiary
                else pulseColors.actionAccent,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  "${index + 1}. ${step.displayLabel}",
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (showTypeChip) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color =
                      if (fieldType == FieldType.UNKNOWN)
                        MaterialTheme.colorScheme.secondaryContainer
                      else MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = chipLabel,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color =
                        if (fieldType == FieldType.UNKNOWN)
                          MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Text(
                text = "${step.selectorSummary} · Wait ${step.timeoutMs / 1000}s",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (step.verified) {
              Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Unique selector verified",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = "Selector unverified — tap step to inspect",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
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

      item(key = "automation_terms_notice") {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("recorder_terms_notice"),
        ) {
          Text(
            text = stringResource(R.string.automation_terms_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }
  }

  // Target App Picker dialog when pressing Record
  if (showAppPicker) {
    var searchQuery by remember { mutableStateOf("") }
    val launchableApps =
      remember(context) {
        val pm = context.packageManager
        val intent =
          Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
          }
        pm.queryIntentActivities(intent, 0)
          .mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            LaunchableAppInfo(packageName = pkg, label = label)
          }
          .distinctBy { it.packageName }
          .sortedBy { it.label.lowercase() }
      }
    val filteredApps =
      remember(launchableApps, searchQuery) {
        if (searchQuery.isBlank()) launchableApps
        else {
          launchableApps.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
              it.packageName.contains(searchQuery, ignoreCase = true)
          }
        }
      }

    PulseDialog(
      onDismissRequest = { showAppPicker = false },
      icon = Icons.Filled.TouchApp,
      title = { Text("Choose App to Record") },
      maxHeightFraction = 0.84f,
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              showAppPicker = false
              onStartRecording()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("record_in_app_pad_option"),
          ) {
            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Use In-App Capture Pad Only")
          }
          if (isAccessibilityConnected) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              label = { Text("Search apps") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            if (filteredApps.isEmpty()) {
              Text(
                text = "No matching launchable apps found",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                items(filteredApps, key = { it.packageName }) { app ->
                  Surface(
                    onClick = {
                      showAppPicker = false
                      onStartRecordingInApp(app.packageName)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(
                        Icons.Filled.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          app.label,
                          style = MaterialTheme.typography.labelLarge,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          app.packageName,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
          } else {
            Text(
              text = "Enable Accessibility Service above to launch and record external apps with the floating HUD.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showAppPicker = false }) { Text("Cancel") }
      },
    )
  }

  // Edit / Assign Field Type & Per-Step Timeout Dialog
  val activeEdit = editingStep
  if (activeEdit != null) {
    var selectedType by remember(activeEdit.id) { mutableStateOf(activeEdit.resolvedFieldType) }
    var customName by remember(activeEdit.id) { mutableStateOf(activeEdit.customFieldName) }
    var fixedValue by remember(activeEdit.id) { mutableStateOf(activeEdit.fixedValue) }
    var timeoutSecStr by
      remember(activeEdit.id) { mutableStateOf((activeEdit.timeoutMs / 1000L).toString()) }

    PulseDialog(
      onDismissRequest = { editingStep = null },
      overline = "Recorded Step",
      subtitle = "Selector: ${activeEdit.selectorSummary}",
      icon = Icons.Filled.Edit,
      title = { Text(activeEdit.displayLabel) },
      maxHeightFraction = 0.84f,
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = timeoutSecStr,
            onValueChange = { timeoutSecStr = it },
            label = { Text("Wait Timeout (seconds)") },
            placeholder = { Text("8") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (activeEdit.kind == RecordedStepKind.INPUT_TEXT || selectedType != FieldType.UNKNOWN) {
            Text(
              text = "Field Type",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FieldType.assignableTypes.forEach { ft ->
                FilterChip(
                  selected = selectedType == ft,
                  onClick = { selectedType = ft },
                  label = { Text(ft.chipLabel, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
            if (selectedType == FieldType.CUSTOM) {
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
              placeholder = { Text("Leave blank to match selected Profile") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 8L).coerceIn(1L, 60L)) * 1_000L
            onUpdateStepTimeout(activeEdit.id, timeoutMs)
            if (activeEdit.kind == RecordedStepKind.INPUT_TEXT || selectedType != FieldType.UNKNOWN) {
              onAssignFieldType(activeEdit.id, selectedType, customName, fixedValue)
            }
            editingStep = null
          }
        ) {
          Text("Apply")
        }
      },
      dismissButton = { TextButton(onClick = { editingStep = null }) { Text("Cancel") } },
    )
  }

  if (showSaveDialog) {
    PulseDialog(
      onDismissRequest = { showSaveDialog = false },
      icon = Icons.Filled.Save,
      overline = "Save Macro",
      subtitle = "Save ${recordedSteps.size} recorded step(s) to your library",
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

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = { onQuickButtonClick("Confirm") },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text("Confirm")
        }
        FilledTonalButton(
          onClick = { onQuickButtonClick("Continue") },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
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
