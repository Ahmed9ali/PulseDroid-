package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.engine.FieldType
import com.example.engine.FieldTypeMapper
import com.example.engine.PulseScriptError
import com.example.engine.PulseScriptParseResult
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.RepeatRunConfig
import com.example.engine.RowRunResult
import com.example.engine.StepOnFail
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.RepeatRunnerDialog
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import java.util.UUID

private val INSERTABLE_SYSTEM_ACTIONS =
  listOf(
    "PRESS_ENTER" to "Press Enter / Go",
    "PASTE_TEXT" to "Paste Clipboard",
    "COPY_TEXT" to "Copy Focused Text",
    "CLEAR_SELECTION" to "Clear Selection",
    "HAPTIC_VIBRATE" to "Haptic Pulse",
    "SHOW_NOTIFICATION" to "Show Notification",
    "CLEAR_APP_DATA" to "Clear App Data",
    "AIRPLANE_MODE" to "Airplane Mode",
    "WAIT_FOR_NETWORK" to "Wait for Network",
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StepEditorScreen(
  steps: List<RecordedStep>,
  profiles: List<DefaultDataProfile>,
  tables: List<DataTableItem>,
  selectedProfileId: String?,
  lastResults: List<RowRunResult>,
  lastRepeatConfig: RepeatRunConfig?,
  isAccessibilityConnected: Boolean,
  onReorderStep: (fromIndex: Int, toIndex: Int) -> Unit,
  onDuplicateStep: (stepId: String) -> Unit,
  onDeleteStep: (stepId: String) -> Unit,
  onInsertStepAt: (index: Int, step: RecordedStep) -> Unit,
  onToggleStepEnabled: (stepId: String) -> Unit,
  onUpdateStep: (
    stepId: String,
    fieldType: FieldType,
    customFieldName: String,
    fixedValue: String,
    columnMapping: String,
    viewId: String,
    hint: String,
    waitText: String,
    fixedDelayMs: Long,
    pauseMessage: String,
    systemActionType: String,
    timeoutMs: Long,
    onFail: StepOnFail,
    onFailRetryCount: Int,
    onFailJumpStepIndex: Int,
    enabled: Boolean,
    clearAppDataPackage: String,
    airplaneModeEnabled: Boolean,
    otpPackageFilter: String,
    otpRegex: String,
    pauseTimeoutMs: Long,
    pauseOnTimeout: String,
  ) -> Unit,
  onReplaceAllSteps: (List<RecordedStep>) -> Unit,
  onRequestRepickLive: (stepId: String) -> Unit,
  onRunSingleStep: (stepIndex: Int) -> Unit,
  onRunFromStep: (stepIndex: Int) -> Unit,
  onStartRepeatRun: (RepeatRunConfig) -> Unit,
  onRerunFailedRows: () -> Unit,
  onOpenTableToFix: (tableId: String) -> Unit,
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
  initialOpenRepeat: Boolean = false,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var isCodeView by remember { mutableStateOf(false) }
  var codeDraft by remember { mutableStateOf(RecorderPulseScriptCodec.serializeToPulseScript(steps)) }
  var parseErrors by remember { mutableStateOf<List<PulseScriptError>>(emptyList()) }

  var editingStepIndex by remember { mutableStateOf<Int?>(null) }
  var insertAtIndex by remember { mutableStateOf<Int?>(null) }
  var showRepeatDialog by remember { mutableStateOf(initialOpenRepeat) }

  // Keep code view synced when switching from Steps -> Code
  LaunchedEffect(isCodeView) {
    if (isCodeView) {
      codeDraft = RecorderPulseScriptCodec.serializeToPulseScript(steps)
      parseErrors = emptyList()
    }
  }

  val activeTableForHints =
    tables.firstOrNull { it.id == lastRepeatConfig?.tableId } ?: tables.firstOrNull()

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Step Editor",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("step_editor_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = {
              haptics.confirm()
              showRepeatDialog = true
            },
            enabled = steps.isNotEmpty(),
            modifier = Modifier.testTag("step_editor_repeat_run_button"),
          ) {
            Icon(
              Icons.Filled.Repeat,
              contentDescription = "Repeat Runner",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Steps vs Code View switcher
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
          SegmentedButton(
            selected = !isCodeView,
            onClick = {
              if (isCodeView && parseErrors.isEmpty()) {
                val res = RecorderPulseScriptCodec.parseFromPulseScript(codeDraft, steps)
                if (res is PulseScriptParseResult.Success) {
                  onReplaceAllSteps(res.steps)
                  isCodeView = false
                } else if (res is PulseScriptParseResult.Failure) {
                  parseErrors = res.errors
                }
              } else {
                isCodeView = false
              }
            },
            shape = SegmentedButtonDefaults.itemShape(0, 2),
            icon = { Icon(Icons.Filled.List, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("step_editor_mode_list"),
          ) {
            Text("Steps (${steps.size})")
          }
          SegmentedButton(
            selected = isCodeView,
            onClick = { isCodeView = true },
            shape = SegmentedButtonDefaults.itemShape(1, 2),
            icon = { Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("step_editor_mode_code"),
          ) {
            Text("Code View")
          }
        }
      }

      if (isCodeView) {
        // PulseScript Code View
        Column(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = 16.dp, vertical = 8.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Edit PulseScript commands directly. Secret field values are never shown here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = codeDraft,
            onValueChange = {
              codeDraft = it
              // Live parse validation
              val result = RecorderPulseScriptCodec.parseFromPulseScript(it, steps)
              parseErrors = if (result is PulseScriptParseResult.Failure) result.errors else emptyList()
            },
            textStyle = CodeTextStyle,
            label = { Text("PulseScript") },
            minLines = 14,
            maxLines = 28,
            isError = parseErrors.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().testTag("pulsescript_code_input"),
          )

          if (parseErrors.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().testTag("pulsescript_parse_errors"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${parseErrors.size} parse error(s):",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                parseErrors.forEach { err ->
                  Text(
                    text = "Line ${err.lineNumber}: ${err.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                codeDraft = RecorderPulseScriptCodec.serializeToPulseScript(steps)
                parseErrors = emptyList()
              },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Text("Revert")
            }
            Button(
              onClick = {
                when (val res = RecorderPulseScriptCodec.parseFromPulseScript(codeDraft, steps)) {
                  is PulseScriptParseResult.Success -> {
                    haptics.confirm()
                    onReplaceAllSteps(res.steps)
                    parseErrors = emptyList()
                    onNotifyMessage("Synced ${res.steps.size} step(s) from PulseScript")
                  }
                  is PulseScriptParseResult.Failure -> {
                    haptics.reject()
                    parseErrors = res.errors
                  }
                }
              },
              enabled = parseErrors.isEmpty(),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apply_pulsescript_button"),
            ) {
              Text("Apply to Steps")
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                "Commands",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text =
                  "open \"pkg\" | click \"Text\" | click id=... | ifexistsclick \"Allow\"\n" +
                    "input type=email col=email secret | waitforotp pkg=com.msgs id=...\n" +
                    "clearappdata \"pkg\" | airplanemode on|off | waitfornetwork 30s\n" +
                    "wait \"Text\" timeout=8s | delay 1500ms | pause \"OTP\" timeout=30s ontimeout=skip\n" +
                    "system PRESS_ENTER | Flags: onfail=stop|skip|retry(2)|jump(3) | disabled",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(Modifier.height(24.dp))
        }
      } else {
        // Visual Step List View
        val dragStepPx = with(LocalDensity.current) { 104.dp.toPx() }
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          item(key = "insert_top") {
            InsertBetweenDivider(
              label = if (steps.isEmpty()) "Add First Step" else "Insert at Top",
              onClick = { insertAtIndex = 0 },
              testTag = "insert_step_0",
            )
          }

          itemsIndexed(items = steps, key = { _, step -> step.id }) { idx, step ->
            var dragAccum by remember(step.id) { mutableFloatStateOf(0f) }

            StepEditorCard(
              index = idx,
              totalCount = steps.size,
              step = step,
              matchedColumn =
                activeTableForHints?.let { FieldTypeMapper.findMatchingColumn(step, it.columns) },
              onTapEdit = { editingStepIndex = idx },
              onToggleEnabled = { onToggleStepEnabled(step.id) },
              onMoveUp = { onReorderStep(idx, idx - 1) },
              onMoveDown = { onReorderStep(idx, idx + 1) },
              onDuplicate = { onDuplicateStep(step.id) },
              onDelete = { onDeleteStep(step.id) },
              onRunSingle = { onRunSingleStep(idx) },
              onRunFromHere = { onRunFromStep(idx) },
              dragModifier =
                Modifier.pointerInput(step.id, idx, steps.size) {
                  detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = { dragAccum = 0f },
                    onDragCancel = { dragAccum = 0f },
                    onVerticalDrag = { change, dragAmount ->
                      change.consume()
                      dragAccum += dragAmount
                      if (dragAccum > dragStepPx && idx < steps.lastIndex) {
                        onReorderStep(idx, idx + 1)
                        dragAccum = 0f
                      } else if (dragAccum < -dragStepPx && idx > 0) {
                        onReorderStep(idx, idx - 1)
                        dragAccum = 0f
                      }
                    },
                  )
                },
            )

            InsertBetweenDivider(
              label = "Insert Step",
              onClick = { insertAtIndex = idx + 1 },
              testTag = "insert_step_${idx + 1}",
            )
          }
        }
      }
    }
  }

  // Insert-between-steps dialog
  val targetInsertIdx = insertAtIndex
  if (targetInsertIdx != null) {
    InsertStepDialog(
      onInsert = { newStep ->
        onInsertStepAt(targetInsertIdx, newStep)
        insertAtIndex = null
      },
      onDismiss = { insertAtIndex = null },
    )
  }

  // Tap-to-edit step detail dialog
  val editIdx = editingStepIndex
  val editStep = editIdx?.let { steps.getOrNull(it) }
  if (editIdx != null && editStep != null) {
    StepConfigDialog(
      stepIndex = editIdx,
      totalSteps = steps.size,
      step = editStep,
      availableColumns = activeTableForHints?.columns.orEmpty(),
      isAccessibilityConnected = isAccessibilityConnected,
      onApply = { ft, customName, fixedVal, colMap, viewId, hint, waitText, delayMs, pauseMsg, sysType, timeoutMs, onFail, retryCnt, jumpIdx, enabled, clearPkg, airplaneOn, otpPkg, otpRegex, pauseTimeoutMs, pauseOnTimeout ->
        onUpdateStep(
          editStep.id,
          ft,
          customName,
          fixedVal,
          colMap,
          viewId,
          hint,
          waitText,
          delayMs,
          pauseMsg,
          sysType,
          timeoutMs,
          onFail,
          retryCnt,
          jumpIdx,
          enabled,
          clearPkg,
          airplaneOn,
          otpPkg,
          otpRegex,
          pauseTimeoutMs,
          pauseOnTimeout,
        )
        editingStepIndex = null
      },
      onRepickLive = {
        editingStepIndex = null
        onRequestRepickLive(editStep.id)
      },
      onRunSingle = {
        editingStepIndex = null
        onRunSingleStep(editIdx)
      },
      onRunFromHere = {
        editingStepIndex = null
        onRunFromStep(editIdx)
      },
      onDismiss = { editingStepIndex = null },
    )
  }

  if (showRepeatDialog) {
    RepeatRunnerDialog(
      steps = steps,
      profiles = profiles,
      tables = tables,
      initialProfileId = selectedProfileId,
      initialTableId = activeTableForHints?.id,
      lastResults = lastResults,
      lastConfig = lastRepeatConfig,
      onStartRun = onStartRepeatRun,
      onRerunFailed = onRerunFailedRows,
      onFixTableRow = onOpenTableToFix,
      onDismiss = { showRepeatDialog = false },
    )
  }
}

@Composable
private fun InsertBetweenDivider(
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    TextButton(
      onClick = onClick,
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
      modifier = Modifier.heightIn(min = 48.dp).testTag(testTag),
    ) {
      Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text(label, style = MaterialTheme.typography.labelSmall)
    }
    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
  }
}

@Composable
private fun StepEditorCard(
  index: Int,
  totalCount: Int,
  step: RecordedStep,
  matchedColumn: String?,
  onTapEdit: () -> Unit,
  onToggleEnabled: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onRunSingle: () -> Unit,
  onRunFromHere: () -> Unit,
  dragModifier: Modifier,
) {
  val icon =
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

  val onFailBadge =
    when (step.resolvedOnFail) {
      StepOnFail.STOP -> null
      StepOnFail.SKIP -> "On fail: Skip"
      StepOnFail.RETRY -> "On fail: Retry ×${step.onFailRetryCount}"
      StepOnFail.JUMP -> "On fail: Jump → #${(step.onFailJumpStepIndex + 1).coerceAtLeast(1)}"
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color =
      if (step.enabled) MaterialTheme.colorScheme.surfaceContainer
      else MaterialTheme.colorScheme.surfaceContainerLow,
    border =
      BorderStroke(
        1.dp,
        when {
          !step.enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
          !step.verified -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
          else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
      ),
    modifier =
      Modifier.fillMaxWidth()
        .alpha(if (step.enabled) 1f else 0.62f)
        .clickable { onTapEdit() }
        .testTag("step_editor_card_$index"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Drag handle
        Box(
          modifier = dragModifier.size(48.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Filled.DragIndicator,
            contentDescription = "Drag to reorder step ${index + 1}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "${index + 1}. ${step.displayLabel}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              buildString {
                append(step.selectorSummary)
                if (matchedColumn != null) append(" · col: $matchedColumn")
                else if (step.columnMapping.isNotBlank()) append(" · col: ${step.columnMapping}")
                if (step.kind != RecordedStepKind.FIXED_DELAY && step.kind != RecordedStepKind.PAUSE_FOR_USER) {
                  append(" · ${step.timeoutMs / 1000}s")
                }
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (onFailBadge != null) {
            Text(
              text = onFailBadge,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
        Icon(
          imageVector = if (step.verified) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
          contentDescription = if (step.verified) "Verified selector" else "Unverified selector",
          tint = if (step.verified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
          modifier = Modifier.size(16.dp),
        )
        Switch(
          checked = step.enabled,
          onCheckedChange = { onToggleEnabled() },
          modifier = Modifier.testTag("step_enabled_switch_$index"),
        )
      }

      // Action bar per step: reorder arrows, run single, run from here, duplicate, delete
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onMoveUp, enabled = index > 0) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = onDuplicate) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate step", modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = "Delete step",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = onRunSingle,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Run Step", style = MaterialTheme.typography.labelSmall)
          }
          TextButton(
            onClick = onRunFromHere,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("From Here", style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsertStepDialog(
  onInsert: (RecordedStep) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedKind by remember { mutableStateOf(RecordedStepKind.WAIT_FOR_ELEMENT) }
  var textDraft by remember { mutableStateOf("") }
  var viewIdDraft by remember { mutableStateOf("") }
  var delayMsDraft by remember { mutableStateOf("1000") }
  var pauseMsgDraft by remember { mutableStateOf("Complete captcha/OTP, then tap Continue") }
  var selectedSysAction by remember { mutableStateOf(INSERTABLE_SYSTEM_ACTIONS.first().first) }
  var clearPkgDraft by remember { mutableStateOf("") }
  var airplaneOnDraft by remember { mutableStateOf(true) }
  var waitNetSecDraft by remember { mutableStateOf("30") }
  var otpPkgDraft by remember { mutableStateOf("") }
  var otpRegexDraft by remember { mutableStateOf(com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX) }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Recorded Step",
    icon = Icons.Filled.Add,
    title = { Text("Insert Step") },
    maxHeightFraction = 0.85f,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val kinds =
          listOf(
            RecordedStepKind.WAIT_FOR_ELEMENT to "Wait for Element",
            RecordedStepKind.IF_EXISTS_CLICK to "If Exists, Click",
            RecordedStepKind.FIXED_DELAY to "Fixed Delay",
            RecordedStepKind.CLICK_TEXT to "Click Element",
            RecordedStepKind.PAUSE_FOR_USER to "Pause (Captcha/OTP)",
            RecordedStepKind.WAIT_FOR_OTP to "Wait for OTP",
            RecordedStepKind.SYSTEM_ACTION to "System Action",
          )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          kinds.forEach { (k, label) ->
            FilterChip(
              selected = selectedKind == k,
              onClick = { selectedKind = k },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        when (selectedKind) {
          RecordedStepKind.WAIT_FOR_ELEMENT, RecordedStepKind.IF_EXISTS_CLICK -> {
            OutlinedTextField(
              value = textDraft,
              onValueChange = { textDraft = it },
              label = {
                Text(
                  if (selectedKind == RecordedStepKind.IF_EXISTS_CLICK)
                    "Optional Button Text (e.g. Allow)"
                  else "Text to Wait For"
                )
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = viewIdDraft,
              onValueChange = { viewIdDraft = it },
              label = { Text("Or View ID (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.FIXED_DELAY -> {
            OutlinedTextField(
              value = delayMsDraft,
              onValueChange = { delayMsDraft = it.filter(Char::isDigit) },
              label = { Text("Delay Duration (ms)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.CLICK_TEXT -> {
            OutlinedTextField(
              value = textDraft,
              onValueChange = { textDraft = it },
              label = { Text("Button / Element Text") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = viewIdDraft,
              onValueChange = { viewIdDraft = it },
              label = { Text("Or View ID (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.PAUSE_FOR_USER -> {
            OutlinedTextField(
              value = pauseMsgDraft,
              onValueChange = { pauseMsgDraft = it },
              label = { Text("Prompt Shown on Floating HUD") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.WAIT_FOR_OTP -> {
            OutlinedTextField(
              value = otpPkgDraft,
              onValueChange = { otpPkgDraft = it },
              label = { Text("Notification App / Text Filter (optional)") },
              placeholder = { Text("e.g. com.google.android.apps.messaging") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = otpRegexDraft,
              onValueChange = { otpRegexDraft = it },
              label = { Text("OTP Regex (default 4–8 digits)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = viewIdDraft,
              onValueChange = { viewIdDraft = it },
              label = { Text("Target OTP Field View ID (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.SYSTEM_ACTION -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              INSERTABLE_SYSTEM_ACTIONS.forEach { (key, label) ->
                FilterChip(
                  selected = selectedSysAction == key,
                  onClick = { selectedSysAction = key },
                  label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
            when (selectedSysAction) {
              "CLEAR_APP_DATA" -> {
                OutlinedTextField(
                  value = clearPkgDraft,
                  onValueChange = { clearPkgDraft = it },
                  label = { Text("Target Package Name") },
                  placeholder = { Text("e.g. com.example.target") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
              "AIRPLANE_MODE" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(
                    selected = airplaneOnDraft,
                    onClick = { airplaneOnDraft = true },
                    label = { Text("Turn ON") },
                  )
                  FilterChip(
                    selected = !airplaneOnDraft,
                    onClick = { airplaneOnDraft = false },
                    label = { Text("Turn OFF") },
                  )
                }
              }
              "WAIT_FOR_NETWORK" -> {
                OutlinedTextField(
                  value = waitNetSecDraft,
                  onValueChange = { waitNetSecDraft = it.filter(Char::isDigit) },
                  label = { Text("Timeout (seconds)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
          else -> Unit
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val step =
            when (selectedKind) {
              RecordedStepKind.WAIT_FOR_ELEMENT ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.WAIT_FOR_ELEMENT,
                  label = "Wait for '${textDraft.ifBlank { viewIdDraft.substringAfterLast('/').ifBlank { "Element" } }}'",
                  summary = "Wait up to 8s",
                  waitText = textDraft.trim(),
                  viewId = viewIdDraft.trim(),
                  params =
                    buildMap {
                      if (textDraft.isNotBlank()) put("targetText", textDraft.trim())
                      if (viewIdDraft.isNotBlank()) put("viewId", viewIdDraft.trim())
                    },
                )
              RecordedStepKind.IF_EXISTS_CLICK ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.IF_EXISTS_CLICK,
                  label = "If Exists Click '${textDraft.ifBlank { viewIdDraft.substringAfterLast('/').ifBlank { "Dialog" } }}'",
                  summary = textDraft.ifBlank { viewIdDraft }.ifBlank { "Optional click" },
                  waitText = textDraft.trim(),
                  viewId = viewIdDraft.trim(),
                  timeoutMs = 3_000L,
                  params =
                    buildMap {
                      if (textDraft.isNotBlank()) put("targetText", textDraft.trim())
                      if (viewIdDraft.isNotBlank()) put("viewId", viewIdDraft.trim())
                    },
                )
              RecordedStepKind.FIXED_DELAY -> {
                val ms = (delayMsDraft.toLongOrNull() ?: 1_000L).coerceIn(50L, 120_000L)
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.FIXED_DELAY,
                  label = "Delay ${ms}ms",
                  summary = "Fixed pause",
                  fixedDelayMs = ms,
                  params = mapOf("delayMs" to ms.toString()),
                )
              }
              RecordedStepKind.CLICK_TEXT ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.CLICK_TEXT,
                  label = "Click '${textDraft.ifBlank { viewIdDraft.substringAfterLast('/').ifBlank { "Element" } }}'",
                  summary = textDraft.ifBlank { viewIdDraft },
                  viewId = viewIdDraft.trim(),
                  params =
                    buildMap {
                      if (textDraft.isNotBlank()) put("targetText", textDraft.trim())
                      if (viewIdDraft.isNotBlank()) put("viewId", viewIdDraft.trim())
                    },
                )
              RecordedStepKind.PAUSE_FOR_USER ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.PAUSE_FOR_USER,
                  label = "Pause for User",
                  summary = pauseMsgDraft.trim().ifBlank { "Complete captcha/OTP, then tap Continue" },
                  pauseMessage = pauseMsgDraft.trim().ifBlank { "Complete captcha/OTP, then tap Continue" },
                )
              RecordedStepKind.WAIT_FOR_OTP ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.WAIT_FOR_OTP,
                  label = "Wait for OTP",
                  summary = otpPkgDraft.trim().ifBlank { "Any notification" },
                  fieldType = FieldType.OTP.key,
                  isSecret = true,
                  otpPackageFilter = otpPkgDraft.trim(),
                  otpRegex = otpRegexDraft.trim().ifBlank { com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX },
                  viewId = viewIdDraft.trim(),
                  timeoutMs = 60_000L,
                )
              RecordedStepKind.SYSTEM_ACTION -> {
                when (selectedSysAction) {
                  "CLEAR_APP_DATA" -> {
                    val pkg = clearPkgDraft.trim()
                    RecordedStep(
                      id = UUID.randomUUID().toString(),
                      kind = RecordedStepKind.CLEAR_APP_DATA,
                      label = "Clear App Data",
                      summary = pkg.ifBlank { "Set package name" },
                      packageName = pkg,
                      clearAppDataPackage = pkg,
                      params = if (pkg.isNotBlank()) mapOf("packageName" to pkg) else emptyMap(),
                    )
                  }
                  "AIRPLANE_MODE" ->
                    RecordedStep(
                      id = UUID.randomUUID().toString(),
                      kind = RecordedStepKind.AIRPLANE_MODE,
                      label = if (airplaneOnDraft) "Airplane Mode ON" else "Airplane Mode OFF",
                      summary = if (airplaneOnDraft) "Enable airplane mode" else "Disable airplane mode",
                      airplaneModeEnabled = airplaneOnDraft,
                    )
                  "WAIT_FOR_NETWORK" -> {
                    val sec = (waitNetSecDraft.toLongOrNull() ?: 30L).coerceIn(1L, 300L)
                    RecordedStep(
                      id = UUID.randomUUID().toString(),
                      kind = RecordedStepKind.WAIT_FOR_NETWORK,
                      label = "Wait for Network (${sec}s)",
                      summary = "Wait until connected",
                      timeoutMs = sec * 1_000L,
                    )
                  }
                  else -> {
                    val label =
                      INSERTABLE_SYSTEM_ACTIONS.firstOrNull { it.first == selectedSysAction }?.second
                        ?: selectedSysAction
                    RecordedStep(
                      id = UUID.randomUUID().toString(),
                      kind = RecordedStepKind.SYSTEM_ACTION,
                      label = label,
                      summary = selectedSysAction,
                      systemActionType = selectedSysAction,
                      params = mapOf("systemActionType" to selectedSysAction),
                    )
                  }
                }
              }
              else ->
                RecordedStep(
                  id = UUID.randomUUID().toString(),
                  kind = RecordedStepKind.FIXED_DELAY,
                  label = "Delay 1000ms",
                  summary = "Fixed pause",
                )
            }
          onInsert(step)
        }
      ) {
        Text("Insert")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepConfigDialog(
  stepIndex: Int,
  totalSteps: Int,
  step: RecordedStep,
  availableColumns: List<String>,
  isAccessibilityConnected: Boolean,
  onApply: (
    fieldType: FieldType,
    customFieldName: String,
    fixedValue: String,
    columnMapping: String,
    viewId: String,
    hint: String,
    waitText: String,
    fixedDelayMs: Long,
    pauseMessage: String,
    systemActionType: String,
    timeoutMs: Long,
    onFail: StepOnFail,
    onFailRetryCount: Int,
    onFailJumpStepIndex: Int,
    enabled: Boolean,
    clearAppDataPackage: String,
    airplaneModeEnabled: Boolean,
    otpPackageFilter: String,
    otpRegex: String,
    pauseTimeoutMs: Long,
    pauseOnTimeout: String,
  ) -> Unit,
  onRepickLive: () -> Unit,
  onRunSingle: () -> Unit,
  onRunFromHere: () -> Unit,
  onDismiss: () -> Unit,
) {
  var fieldType by remember(step.id) { mutableStateOf(step.resolvedFieldType) }
  var customName by remember(step.id) { mutableStateOf(step.customFieldName) }
  var fixedValue by remember(step.id) { mutableStateOf(step.fixedValue) }
  var columnMapping by remember(step.id) { mutableStateOf(step.columnMapping) }
  var viewId by remember(step.id) { mutableStateOf(step.viewId) }
  var hint by remember(step.id) { mutableStateOf(step.hint) }
  var waitText by remember(step.id) { mutableStateOf(step.waitText) }
  var fixedDelayText by remember(step.id) { mutableStateOf(step.fixedDelayMs.toString()) }
  var pauseMessage by remember(step.id) { mutableStateOf(step.pauseMessage) }
  var pauseTimeoutSecText by remember(step.id) {
    mutableStateOf(if (step.pauseTimeoutMs > 0L) (step.pauseTimeoutMs / 1000L).toString() else "0")
  }
  var pauseOnTimeout by remember(step.id) { mutableStateOf(step.pauseOnTimeout.ifBlank { "STOP" }) }
  var clearAppDataPkg by remember(step.id) { mutableStateOf(step.clearAppDataPackage.ifBlank { step.packageName }) }
  var airplaneModeOn by remember(step.id) { mutableStateOf(step.airplaneModeEnabled) }
  var otpPackageFilter by remember(step.id) { mutableStateOf(step.otpPackageFilter) }
  var otpRegex by remember(step.id) { mutableStateOf(step.otpRegex.ifBlank { com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX }) }
  var sysActionType by remember(step.id) { mutableStateOf(step.systemActionType) }
  var timeoutSecText by remember(step.id) { mutableStateOf((step.timeoutMs / 1000L).coerceAtLeast(1L).toString()) }
  var onFail by remember(step.id) { mutableStateOf(step.resolvedOnFail) }
  var retryCountText by remember(step.id) { mutableStateOf(step.onFailRetryCount.toString()) }
  var jumpStepText by remember(step.id) {
    mutableStateOf(if (step.onFailJumpStepIndex >= 0) (step.onFailJumpStepIndex + 1).toString() else "1")
  }
  var enabled by remember(step.id) { mutableStateOf(step.enabled) }
  var showColumnMenu by remember { mutableStateOf(false) }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Step ${stepIndex + 1}",
    icon = Icons.Filled.Edit,
    title = { Text(step.kind.title) },
    maxHeightFraction = 0.85f,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Enabled", style = MaterialTheme.typography.labelLarge)
          Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        val needsNodeSelector =
          step.kind != RecordedStepKind.FIXED_DELAY &&
            step.kind != RecordedStepKind.PAUSE_FOR_USER &&
            step.kind != RecordedStepKind.SYSTEM_ACTION &&
            step.kind != RecordedStepKind.CLEAR_APP_DATA &&
            step.kind != RecordedStepKind.AIRPLANE_MODE &&
            step.kind != RecordedStepKind.WAIT_FOR_NETWORK

        if (needsNodeSelector) {
          OutlinedTextField(
            value = viewId,
            onValueChange = { viewId = it },
            label = { Text("View ID Selector") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = hint,
            onValueChange = { hint = it },
            label = { Text("Hint Selector (fallback)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (isAccessibilityConnected) {
            FilledTonalButton(
              onClick = onRepickLive,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("step_repick_live_button"),
            ) {
              Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Re-pick Live on Screen")
            }
          }
          OutlinedTextField(
            value = timeoutSecText,
            onValueChange = { timeoutSecText = it.filter(Char::isDigit) },
            label = { Text("Wait Timeout (seconds)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        when (step.kind) {
          RecordedStepKind.WAIT_FOR_ELEMENT, RecordedStepKind.IF_EXISTS_CLICK -> {
            OutlinedTextField(
              value = waitText,
              onValueChange = { waitText = it },
              label = {
                Text(
                  if (step.kind == RecordedStepKind.IF_EXISTS_CLICK)
                    "Optional Element Text (no-op if missing)"
                  else "Text to Wait For"
                )
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.FIXED_DELAY -> {
            OutlinedTextField(
              value = fixedDelayText,
              onValueChange = { fixedDelayText = it.filter(Char::isDigit) },
              label = { Text("Fixed Delay (ms)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.PAUSE_FOR_USER -> {
            OutlinedTextField(
              value = pauseMessage,
              onValueChange = { pauseMessage = it },
              label = { Text("Message Shown on HUD") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = pauseTimeoutSecText,
              onValueChange = { pauseTimeoutSecText = it.filter(Char::isDigit) },
              label = { Text("Optional Timeout (seconds, 0 = none)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            if ((pauseTimeoutSecText.toLongOrNull() ?: 0L) > 0L) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = pauseOnTimeout.equals("STOP", ignoreCase = true),
                  onClick = { pauseOnTimeout = "STOP" },
                  label = { Text("On Timeout: Stop") },
                )
                FilterChip(
                  selected = pauseOnTimeout.equals("SKIP", ignoreCase = true),
                  onClick = { pauseOnTimeout = "SKIP" },
                  label = { Text("On Timeout: Skip") },
                )
              }
            }
          }
          RecordedStepKind.CLEAR_APP_DATA -> {
            OutlinedTextField(
              value = clearAppDataPkg,
              onValueChange = { clearAppDataPkg = it },
              label = { Text("Target Package Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.AIRPLANE_MODE -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = airplaneModeOn,
                onClick = { airplaneModeOn = true },
                label = { Text("Turn ON") },
              )
              FilterChip(
                selected = !airplaneModeOn,
                onClick = { airplaneModeOn = false },
                label = { Text("Turn OFF") },
              )
            }
          }
          RecordedStepKind.WAIT_FOR_NETWORK -> {
            OutlinedTextField(
              value = timeoutSecText,
              onValueChange = { timeoutSecText = it.filter(Char::isDigit) },
              label = { Text("Network Wait Timeout (seconds)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RecordedStepKind.WAIT_FOR_OTP -> {
            OutlinedTextField(
              value = otpPackageFilter,
              onValueChange = { otpPackageFilter = it },
              label = { Text("Notification App / Text Filter (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = otpRegex,
              onValueChange = { otpRegex = it },
              label = { Text("OTP Regex (default 4–8 digits)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = "Falls back to Pause for User if no matching OTP arrives before timeout.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          RecordedStepKind.SYSTEM_ACTION -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              INSERTABLE_SYSTEM_ACTIONS.forEach { (key, label) ->
                FilterChip(
                  selected = sysActionType.equals(key, ignoreCase = true),
                  onClick = { sysActionType = key },
                  label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
          }
          RecordedStepKind.INPUT_TEXT -> {
            Text(
              "Field Type",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              FieldType.assignableTypes.forEach { ft ->
                FilterChip(
                  selected = fieldType == ft,
                  onClick = { fieldType = ft },
                  label = { Text(ft.chipLabel, style = MaterialTheme.typography.labelSmall) },
                )
              }
            }
            if (fieldType == FieldType.CUSTOM) {
              OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("Custom Field Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            Box(modifier = Modifier.fillMaxWidth()) {
              OutlinedTextField(
                value = columnMapping,
                onValueChange = { columnMapping = it },
                label = { Text("Table Column Mapping (optional)") },
                placeholder = { Text("Auto-matches by field type") },
                singleLine = true,
                trailingIcon =
                  if (availableColumns.isNotEmpty()) {
                    {
                      IconButton(onClick = { showColumnMenu = true }) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Pick column")
                      }
                    }
                  } else null,
                modifier = Modifier.fillMaxWidth(),
              )
              DropdownMenu(
                expanded = showColumnMenu,
                onDismissRequest = { showColumnMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Auto (by Field Type)") },
                  onClick = {
                    columnMapping = ""
                    showColumnMenu = false
                  },
                )
                availableColumns.forEach { col ->
                  DropdownMenuItem(
                    text = { Text(col) },
                    onClick = {
                      columnMapping = col
                      showColumnMenu = false
                    },
                  )
                }
              }
            }
            OutlinedTextField(
              value = fixedValue,
              onValueChange = { fixedValue = it },
              label = { Text("Fixed Value (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          else -> Unit
        }

        HorizontalDivider()
        Text(
          "On Failure",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StepOnFail.entries.forEach { policy ->
            FilterChip(
              selected = onFail == policy,
              onClick = { onFail = policy },
              label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        if (onFail == StepOnFail.RETRY) {
          OutlinedTextField(
            value = retryCountText,
            onValueChange = { retryCountText = it.filter(Char::isDigit) },
            label = { Text("Retry Attempts (1–10)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        } else if (onFail == StepOnFail.JUMP) {
          OutlinedTextField(
            value = jumpStepText,
            onValueChange = { jumpStepText = it.filter(Char::isDigit) },
            label = { Text("Jump to Step # (1–$totalSteps)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onRunSingle,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("Run Step", maxLines = 1)
          }
          OutlinedButton(
            onClick = onRunFromHere,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("From Here", maxLines = 1)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onApply(
            fieldType,
            customName,
            fixedValue,
            columnMapping,
            viewId,
            hint,
            waitText,
            (fixedDelayText.toLongOrNull() ?: 1_000L).coerceIn(50L, 120_000L),
            pauseMessage,
            sysActionType,
            ((timeoutSecText.toLongOrNull() ?: 8L).coerceIn(1L, 60L)) * 1_000L,
            onFail,
            (retryCountText.toIntOrNull() ?: 2).coerceIn(1, 10),
            ((jumpStepText.toIntOrNull() ?: 1).coerceIn(1, totalSteps.coerceAtLeast(1))) - 1,
            enabled,
            clearAppDataPkg.trim(),
            airplaneModeOn,
            otpPackageFilter.trim(),
            otpRegex.trim().ifBlank { com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX },
            ((pauseTimeoutSecText.toLongOrNull() ?: 0L).coerceIn(0L, 600L)) * 1_000L,
            pauseOnTimeout,
          )
        }
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
