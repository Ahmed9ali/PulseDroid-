package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.ui.components.EXTENDED_ACTION_TYPES
import com.example.ui.components.ExtendedActionConfigFields
import com.example.ui.components.buildExtendedMacroAction
import com.example.ui.components.isExtendedActionValid
import com.example.ui.components.populateExtendedActionConfigState
import com.example.ui.components.rememberExtendedActionConfigState
import com.example.data.preferences.ActionBlockItem
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.GlobalVarType
import com.example.data.preferences.GlobalVariableItem
import com.example.data.preferences.SharedSceneItem
import com.example.domain.model.ActionType
import com.example.domain.model.ConstraintType
import com.example.domain.model.CustomScript
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroConstraint
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.engine.MacroBackupCodec
import com.example.engine.MacroCodeParseResult
import com.example.engine.PulseAccessibilityService
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.GestureConfigSection
import com.example.ui.components.GestureSequenceConfigSection
import com.example.ui.components.GestureSwipePoint
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PinchZoomConfigSection
import com.example.ui.components.PulseDialog
import com.example.ui.components.ScheduleClockPicker
import com.example.ui.components.TwoFingerRotateConfigSection
import com.example.ui.components.formatScheduleTime12h
import com.example.ui.components.formatScheduleTime24h
import com.example.ui.components.resolveActionIcon
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

private enum class EditorToolSheet {
  LOAD,
  VARIABLE,
}

private sealed interface SelectedSubordinateBlock {
  data class Trigger(val item: MacroTrigger) : SelectedSubordinateBlock

  data class Constraint(val item: MacroConstraint) : SelectedSubordinateBlock

  data class Action(val item: MacroAction) : SelectedSubordinateBlock
}

private sealed interface CopiedSubordinateBlock {
  data class Trigger(val item: MacroTrigger) : CopiedSubordinateBlock

  data class Constraint(val item: MacroConstraint) : CopiedSubordinateBlock

  data class Action(val item: MacroAction) : CopiedSubordinateBlock
}

private data class BlockHelpInfo(
  val sectionLabel: String,
  val title: String,
  val subtitle: String,
  val details: String,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MacroEditorScreen(
  initialMacro: Macro?,
  availableScripts: List<CustomScript>,
  existingMacros: List<Macro> = emptyList(),
  actionBlocks: List<ActionBlockItem> = emptyList(),
  sharedScenes: List<SharedSceneItem> = emptyList(),
  globalVariables: List<GlobalVariableItem> = emptyList(),
  onSaveGlobalVariable: (name: String, type: GlobalVarType, value: String) -> Unit = { _, _, _ -> },
  onDeleteGlobalVariable: (String) -> Unit = {},
  pickedCoordinates: Map<String, String>?,
  onClearPickedCoordinates: () -> Unit,
  onOpenGestureStudioForAction: (ActionType) -> Unit,
  recordedActionsToAppend: List<MacroAction>? = null,
  onClearRecordedActionsToAppend: () -> Unit = {},
  replacedActionsFromStepEditor: List<MacroAction>? = null,
  onClearReplacedActionsFromStepEditor: () -> Unit = {},
  defaultProfiles: List<DefaultDataProfile> = emptyList(),
  dataTables: List<DataTableItem> = emptyList(),
  onOpenStepEditorForMacro: (Macro, Boolean) -> Unit = { _, _ -> },
  onTestRunMacro: ((Macro) -> Unit)? = null,
  onSaveMacro: (Macro) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current

  var name by remember(initialMacro?.id) { mutableStateOf(initialMacro?.name ?: "") }
  var description by remember(initialMacro?.id) { mutableStateOf(initialMacro?.description ?: "") }
  var category by remember(initialMacro?.id) {
    mutableStateOf(initialMacro?.category ?: MacroCategory.SYSTEM)
  }
  var dataSourceType by remember(initialMacro?.id) {
    mutableStateOf(initialMacro?.dataSourceType.orEmpty())
  }
  var dataSourceId by remember(initialMacro?.id) {
    mutableStateOf(initialMacro?.dataSourceId.orEmpty())
  }
  val triggers = remember(initialMacro?.id) {
    mutableStateListOf<MacroTrigger>().apply { addAll(initialMacro?.triggers.orEmpty()) }
  }
  val actions = remember(initialMacro?.id) {
    mutableStateListOf<MacroAction>().apply { addAll(initialMacro?.actions.orEmpty()) }
  }
  val constraints = remember(initialMacro?.id) {
    mutableStateListOf<MacroConstraint>().apply { addAll(initialMacro?.constraints.orEmpty()) }
  }
  val localVariables = remember(initialMacro?.id) {
    mutableStateListOf<GlobalVariableItem>().apply { addAll(initialMacro?.localVariables.orEmpty()) }
  }

  // Receive picked coordinates back from Gesture Studio
  LaunchedEffect(pickedCoordinates) {
    if (pickedCoordinates != null) {
      val mode = pickedCoordinates["gestureMode"] ?: "TAP"
      when (mode) {
        "SWIPE" -> {
          val sx = pickedCoordinates["startX"] ?: "540"
          val sy = pickedCoordinates["startY"] ?: "1500"
          val ex = pickedCoordinates["endX"] ?: "540"
          val ey = pickedCoordinates["endY"] ?: "600"
          val dur = pickedCoordinates["durationMs"] ?: "320"
          actions +=
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SCREEN_SWIPE,
              label = "Swipe ($sx,$sy) → ($ex,$ey)",
              summary = "Duration: ${dur}ms",
              params =
                mapOf(
                  "startX" to sx,
                  "startY" to sy,
                  "endX" to ex,
                  "endY" to ey,
                  "durationMs" to dur,
                ),
            )
        }
        "LONG_PRESS" -> {
          val x = pickedCoordinates["x"] ?: "540"
          val y = pickedCoordinates["y"] ?: "1100"
          val dur = pickedCoordinates["durationMs"] ?: "750"
          actions +=
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.LONG_PRESS,
              label = "Long Press ($x, $y)",
              summary = "Hold: ${dur}ms",
              params = mapOf("x" to x, "y" to y, "durationMs" to dur),
            )
        }
        else -> {
          val x = pickedCoordinates["x"] ?: "540"
          val y = pickedCoordinates["y"] ?: "1100"
          val dur = pickedCoordinates["durationMs"] ?: "60"
          actions +=
            MacroAction(
              id = UUID.randomUUID().toString(),
              type = ActionType.SCREEN_TAP,
              label = "Tap ($x, $y)",
              summary = "X: $x, Y: $y • ${dur}ms",
              params = mapOf("x" to x, "y" to y, "durationMs" to dur),
            )
        }
      }
      onClearPickedCoordinates()
    }
  }

  var activePickerSection by rememberSaveable { mutableStateOf<BlockPickerSection?>(null) }
  var activeToolSheet by remember { mutableStateOf<EditorToolSheet?>(null) }
  var pendingTriggerConfig by remember { mutableStateOf<TriggerType?>(null) }
  var editingTrigger by remember { mutableStateOf<MacroTrigger?>(null) }
  var pendingActionConfig by remember { mutableStateOf<ActionType?>(null) }
  var editingAction by remember { mutableStateOf<MacroAction?>(null) }
  var pendingConstraintConfig by remember { mutableStateOf<ConstraintType?>(null) }
  var editingConstraint by remember { mutableStateOf<MacroConstraint?>(null) }
  var selectedSubordinate by remember { mutableStateOf<SelectedSubordinateBlock?>(null) }
  var copiedBlock by remember { mutableStateOf<CopiedSubordinateBlock?>(null) }
  var helpDialogInfo by remember { mutableStateOf<BlockHelpInfo?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  val editorContext = LocalContext.current

  var showDescriptionBar by rememberSaveable { mutableStateOf(false) }
  var isSearchActive by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
  var showCodeViewDialog by remember { mutableStateOf(false) }
  var codeViewText by remember { mutableStateOf("") }
  var codeViewError by remember { mutableStateOf<String?>(null) }

  // Receive recorded actions appended from ActionRecorderScreen(returnToEditor = true)
  LaunchedEffect(recordedActionsToAppend) {
    if (recordedActionsToAppend != null) {
      if (recordedActionsToAppend.isNotEmpty()) {
        actions.addAll(recordedActionsToAppend)
        snackbarHostState.showSnackbar("Added ${recordedActionsToAppend.size} recorded action(s)")
      }
      onClearRecordedActionsToAppend()
    }
  }

  // Sync back edited steps if returning from StepEditorScreen
  LaunchedEffect(replacedActionsFromStepEditor) {
    if (replacedActionsFromStepEditor != null) {
      actions.clear()
      actions.addAll(replacedActionsFromStepEditor)
      onClearReplacedActionsFromStepEditor()
    }
  }

  val buildDraftMacro: () -> Macro = {
    val finalName = name.trim().ifBlank { "Custom Automation" }
    val finalDesc =
      description.trim().ifBlank {
        "${triggers.size} trigger(s) → ${actions.size} action(s)"
      }
    (initialMacro ?: Macro(name = finalName, description = finalDesc)).copy(
      name = finalName,
      description = finalDesc,
      category = category,
      triggers = triggers.toList(),
      actions = actions.toList(),
      constraints = constraints.toList(),
      localVariables = localVariables.toList(),
      dataSourceType = dataSourceType,
      dataSourceId = dataSourceId,
    )
  }

  val commitSaveMacro = {
    haptics.confirm()
    onSaveMacro(buildDraftMacro())
  }

  val exportJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        val jsonText = MacroBackupCodec.exportMacroJson(buildDraftMacro())
        val written =
          runCatching {
            editorContext.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(jsonText.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")
          }
        coroutineScope.launch {
          snackbarHostState.showSnackbar(
            if (written.isSuccess) "Exported macro JSON (secrets redacted)"
            else "Export failed: ${written.exceptionOrNull()?.message ?: "unknown error"}"
          )
        }
      }
    }

  val importJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val result =
          runCatching {
            val raw =
              editorContext.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
              } ?: error("Unable to read selected file")
            MacroBackupCodec.importMacrosJson(raw).getOrThrow()
          }
        coroutineScope.launch {
          result
            .onSuccess { imported ->
              val first = imported.firstOrNull()
              if (first == null) {
                snackbarHostState.showSnackbar("No macros found in backup file")
              } else {
                if (name.isBlank()) name = first.name
                if (description.isBlank()) description = first.description
                if (actions.isEmpty() && triggers.isEmpty() && constraints.isEmpty()) {
                  category = first.category
                  triggers.addAll(first.triggers.map { it.copy(id = UUID.randomUUID().toString()) })
                  constraints.addAll(first.constraints.map { it.copy(id = UUID.randomUUID().toString()) })
                  actions.addAll(first.actions.map { it.copy(id = UUID.randomUUID().toString()) })
                } else {
                  actions.addAll(first.actions.map { it.copy(id = UUID.randomUUID().toString()) })
                }
                first.localVariables.forEach { v ->
                  if (localVariables.none { it.name.equals(v.name, ignoreCase = true) }) {
                    localVariables += v.copy(id = UUID.randomUUID().toString())
                  }
                }
                haptics.confirm()
                snackbarHostState.showSnackbar(
                  "Imported '${first.name}' (${first.actions.size} action(s))"
                )
              }
            }
            .onFailure { err ->
              snackbarHostState.showSnackbar(
                "Import failed: ${err.message ?: "invalid JSON"}"
              )
            }
        }
      }
    }

  val normalizedQuery = searchQuery.trim()
  val visibleTriggers =
    if (normalizedQuery.isBlank()) triggers.toList()
    else
      triggers.filter {
        it.label.contains(normalizedQuery, ignoreCase = true) ||
          it.summary.contains(normalizedQuery, ignoreCase = true)
      }
  val visibleConstraints =
    if (normalizedQuery.isBlank()) constraints.toList()
    else
      constraints.filter {
        it.label.contains(normalizedQuery, ignoreCase = true) ||
          it.summary.contains(normalizedQuery, ignoreCase = true)
      }
  val visibleActions =
    if (normalizedQuery.isBlank()) actions.toList()
    else
      actions.filter {
        it.label.contains(normalizedQuery, ignoreCase = true) ||
          it.summary.contains(normalizedQuery, ignoreCase = true)
      }

  if (activePickerSection != null) {
    MacroBlockPickerScreen(
      section = activePickerSection!!,
      initialQuery = normalizedQuery,
      onSelectTrigger = { type -> pendingTriggerConfig = type },
      onSelectConstraint = { type -> pendingConstraintConfig = type },
      onSelectAction = { type -> pendingActionConfig = type },
      onBack = { activePickerSection = null },
      modifier = modifier,
    )
  } else {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          TopAppBar(
            navigationIcon = {
              IconButton(
                onClick = {
                  haptics.click()
                  onBack()
                },
                modifier = Modifier.testTag("editor_back_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
              }
            },
            title = {
              BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle =
                  MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("macro_name_input"),
                decorationBox = { innerTextField ->
                  Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(end = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                  ) {
                    if (name.isEmpty()) {
                      Text(
                        text = "Enter macro name",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    innerTextField()
                  }
                },
              )
            },
            actions = {
              if (onTestRunMacro != null && actions.isNotEmpty()) {
                IconButton(
                  onClick = {
                    haptics.confirm()
                    onTestRunMacro(buildDraftMacro())
                  },
                  modifier = Modifier.testTag("editor_test_run_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Test Run Macro",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }

              IconButton(
                onClick = {
                  haptics.click()
                  val next = !showDescriptionBar
                  showDescriptionBar = next
                  if (next) {
                    isSearchActive = false
                    searchQuery = ""
                  }
                },
                modifier = Modifier.testTag("editor_description_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Description,
                  contentDescription = "Description",
                  tint =
                    if (showDescriptionBar) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
              }

              IconButton(
                onClick = {
                  haptics.click()
                  val next = !isSearchActive
                  isSearchActive = next
                  if (next) {
                    showDescriptionBar = false
                  } else {
                    searchQuery = ""
                  }
                },
                modifier = Modifier.testTag("editor_search_button"),
              ) {
                Icon(
                  imageVector = if (isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
                  contentDescription = if (isSearchActive) "Close search" else "Search",
                  tint =
                    if (isSearchActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
              }

              Box {
                IconButton(
                  onClick = {
                    haptics.click()
                    showMoreMenu = true
                  },
                  modifier = Modifier.testTag("editor_more_button"),
                ) {
                  Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(
                  expanded = showMoreMenu,
                  onDismissRequest = { showMoreMenu = false },
                ) {
                  DropdownMenuItem(
                    text = { Text(if (initialMacro == null) "Create Macro" else "Save Macro") },
                    leadingIcon = { Icon(Icons.Filled.Check, contentDescription = null) },
                    onClick = {
                      showMoreMenu = false
                      commitSaveMacro()
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Category: ${category.label}") },
                    leadingIcon = { Icon(Icons.Filled.Category, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      showCategoryDialog = true
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      Text(if (showDescriptionBar) "Hide Description" else "Edit Description")
                    },
                    leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      val next = !showDescriptionBar
                      showDescriptionBar = next
                      if (next) {
                        isSearchActive = false
                        searchQuery = ""
                      }
                    },
                  )
                  HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                  DropdownMenuItem(
                    text = { Text("Code View") },
                    leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      codeViewText = MacroBackupCodec.actionsToCode(actions.toList())
                      codeViewError = null
                      showCodeViewDialog = true
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Export Macro JSON") },
                    leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      val slug =
                        name
                          .trim()
                          .lowercase()
                          .replace(Regex("[^a-z0-9]+"), "_")
                          .trim('_')
                          .ifBlank { "pulsedroid_macro" }
                      exportJsonLauncher.launch("$slug.json")
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Import Macro JSON") },
                    leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                  )
                  HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                  DropdownMenuItem(
                    text = { Text("Clear All Blocks") },
                    leadingIcon = {
                      Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                      )
                    },
                    onClick = {
                      haptics.reject()
                      showMoreMenu = false
                      triggers.clear()
                      constraints.clear()
                      actions.clear()
                    },
                  )
                }
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
              ),
          )

          AnimatedVisibility(
            visible = showDescriptionBar && !isSearchActive,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            OutlinedTextField(
              value = description,
              onValueChange = { description = it },
              placeholder = { Text("Enter description...") },
              leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
              trailingIcon = {
                IconButton(
                  onClick = {
                    haptics.click()
                    showDescriptionBar = false
                  }
                ) {
                  Icon(Icons.Filled.Close, contentDescription = "Hide description")
                }
              },
              maxLines = 2,
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                  .testTag("macro_desc_input"),
            )
          }

          AnimatedVisibility(
            visible = isSearchActive,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search triggers, constraints, actions") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              trailingIcon = {
                IconButton(
                  onClick = {
                    haptics.click()
                    if (searchQuery.isNotEmpty()) {
                      searchQuery = ""
                    } else {
                      isSearchActive = false
                    }
                  }
                ) {
                  Icon(Icons.Filled.Close, contentDescription = "Clear or close search")
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                  .testTag("editor_search_input"),
            )
          }

          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    },
    bottomBar = {
      Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
          thickness = 0.5.dp,
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        )
        NavigationBar(modifier = Modifier.testTag("macro_editor_bottom_nav")) {
          NavigationBarItem(
            selected = activeToolSheet == EditorToolSheet.LOAD,
            onClick = {
              haptics.click()
              activeToolSheet = EditorToolSheet.LOAD
            },
            icon = { Icon(Icons.Filled.FolderOpen, contentDescription = "Load") },
            label = { Text("Load") },
            modifier = Modifier.testTag("editor_nav_load"),
          )
          NavigationBarItem(
            selected = activeToolSheet == EditorToolSheet.VARIABLE,
            onClick = {
              haptics.click()
              activeToolSheet = EditorToolSheet.VARIABLE
            },
            icon = { Icon(Icons.Filled.DataObject, contentDescription = "Variable") },
            label = { Text("Variable") },
            modifier = Modifier.testTag("editor_nav_variable"),
          )
          NavigationBarItem(
            selected = false,
            onClick = commitSaveMacro,
            icon = {
              Icon(
                Icons.Filled.CheckCircle,
                contentDescription = if (initialMacro == null) "Create" else "Save",
              )
            },
            label = { Text(if (initialMacro == null) "Create" else "Save") },
            modifier = Modifier.testTag("editor_nav_create"),
          )
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

      // TRIGGERS CARD (all created triggers live inside this card)
      item(key = "triggers_card") {
        val pasteTrigger = (copiedBlock as? CopiedSubordinateBlock.Trigger)?.item
        MacroSectionCard(
          title = "Trigger",
          subtitle =
            if (triggers.isEmpty()) "Events that start this macro"
            else "${triggers.size} configured",
          icon = Icons.Filled.Bolt,
          accentColor = pulseColors.triggerAccent,
          containerColor = pulseColors.triggerContainer,
          onAddClick = {
            haptics.click()
            activePickerSection = BlockPickerSection.TRIGGER
          },
          buttonTag = "add_trigger_button",
          cardTag = "trigger_section_card",
          onPasteClick =
            pasteTrigger?.let { clip ->
              {
                haptics.confirm()
                triggers += clip.copy(id = UUID.randomUUID().toString())
              }
            },
          pasteTag = "paste_trigger_button",
        ) {
          if (visibleTriggers.isNotEmpty()) {
            visibleTriggers.forEach { trig ->
              HorizontalDivider(
                thickness = 0.5.dp,
                color = pulseColors.triggerAccent.copy(alpha = 0.25f),
              )
              SubordinateBlockRow(
                title = trig.label,
                subtitle = trig.summary,
                accentColor = pulseColors.triggerAccent,
                isEnabled = trig.isEnabled,
                onClick = {
                  haptics.click()
                  selectedSubordinate = SelectedSubordinateBlock.Trigger(trig)
                },
                modifier = Modifier.testTag("trigger_item_${trig.id}"),
              )
            }
          } else if (triggers.isNotEmpty() && normalizedQuery.isNotBlank()) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = pulseColors.triggerAccent.copy(alpha = 0.25f),
            )
            Text(
              text = "No triggers match \"$normalizedQuery\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }
        }
      }

      // CONSTRAINTS CARD (all created constraints live inside this card)
      item(key = "constraints_card") {
        val pasteConstraint = (copiedBlock as? CopiedSubordinateBlock.Constraint)?.item
        MacroSectionCard(
          title = "Constraints",
          subtitle =
            if (constraints.isEmpty()) "Optional rules that must be true before running"
            else "${constraints.size} configured",
          icon = Icons.Filled.Shield,
          accentColor = pulseColors.constraintAccent,
          containerColor = pulseColors.constraintContainer,
          onAddClick = {
            haptics.click()
            activePickerSection = BlockPickerSection.CONSTRAINT
          },
          buttonTag = "add_constraint_button",
          cardTag = "constraint_section_card",
          onPasteClick =
            pasteConstraint?.let { clip ->
              {
                haptics.confirm()
                constraints += clip.copy(id = UUID.randomUUID().toString())
              }
            },
          pasteTag = "paste_constraint_button",
        ) {
          if (visibleConstraints.isNotEmpty()) {
            visibleConstraints.forEach { con ->
              HorizontalDivider(
                thickness = 0.5.dp,
                color = pulseColors.constraintAccent.copy(alpha = 0.25f),
              )
              SubordinateBlockRow(
                title = con.label,
                subtitle = con.summary,
                accentColor = pulseColors.constraintAccent,
                isEnabled = con.isEnabled,
                onClick = {
                  haptics.click()
                  selectedSubordinate = SelectedSubordinateBlock.Constraint(con)
                },
                modifier = Modifier.testTag("constraint_item_${con.id}"),
              )
            }
          } else if (constraints.isNotEmpty() && normalizedQuery.isNotBlank()) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = pulseColors.constraintAccent.copy(alpha = 0.25f),
            )
            Text(
              text = "No constraints match \"$normalizedQuery\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }
        }
      }

      // ACTIONS CARD (all created actions live inside this card)
      item(key = "actions_card") {
        val pasteAction = (copiedBlock as? CopiedSubordinateBlock.Action)?.item
        MacroSectionCard(
          title = "Action",
          subtitle =
            if (actions.isEmpty()) "System settings, screen taps, or scripts to run"
            else "${actions.size} configured",
          icon = Icons.Filled.PlayArrow,
          accentColor = pulseColors.actionAccent,
          containerColor = pulseColors.actionContainer,
          onAddClick = {
            haptics.click()
            activePickerSection = BlockPickerSection.ACTION
          },
          buttonTag = "add_action_button",
          cardTag = "action_section_card",
          onPasteClick =
            pasteAction?.let { clip ->
              {
                haptics.confirm()
                actions += clip.copy(id = UUID.randomUUID().toString())
              }
            },
          pasteTag = "paste_action_button",
        ) {
          if (visibleActions.isNotEmpty()) {
            visibleActions.forEach { act ->
              val realIndex = actions.indexOfFirst { it.id == act.id }
              HorizontalDivider(
                thickness = 0.5.dp,
                color = pulseColors.actionAccent.copy(alpha = 0.25f),
              )
              SubordinateActionRow(
                index = if (realIndex >= 0) realIndex else 0,
                total = actions.size,
                action = act,
                accentColor = pulseColors.actionAccent,
                onClick = {
                  haptics.click()
                  selectedSubordinate = SelectedSubordinateBlock.Action(act)
                },
                onMoveUp = {
                  if (realIndex > 0) {
                    haptics.tick()
                    val item = actions.removeAt(realIndex)
                    actions.add(realIndex - 1, item)
                  }
                },
                onMoveDown = {
                  if (realIndex >= 0 && realIndex < actions.lastIndex) {
                    haptics.tick()
                    val item = actions.removeAt(realIndex)
                    actions.add(realIndex + 1, item)
                  }
                },
                modifier = Modifier.testTag("action_item_${act.id}"),
              )
            }
          } else if (actions.isNotEmpty() && normalizedQuery.isNotBlank()) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = pulseColors.actionAccent.copy(alpha = 0.25f),
            )
            Text(
              text = "No actions match \"$normalizedQuery\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }
          if (actions.isNotEmpty()) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = pulseColors.actionAccent.copy(alpha = 0.25f),
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  haptics.click()
                  onOpenStepEditorForMacro(buildDraftMacro(), false)
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("editor_edit_steps_button"),
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit steps", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              FilledTonalButton(
                onClick = {
                  haptics.click()
                  onOpenStepEditorForMacro(buildDraftMacro(), true)
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("editor_repeat_run_button"),
              ) {
                Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Repeat run", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(48.dp)) }
    }
  }
  }

  selectedSubordinate?.let { selection ->
    val (blockTitle, blockSectionLabel, isCurrentlyEnabled) =
      when (selection) {
        is SelectedSubordinateBlock.Trigger ->
          Triple(selection.item.label, "Trigger", selection.item.isEnabled)
        is SelectedSubordinateBlock.Constraint ->
          Triple(selection.item.label, "Constraint", selection.item.isEnabled)
        is SelectedSubordinateBlock.Action ->
          Triple(selection.item.label, "Action", selection.item.isEnabled)
      }

    SubordinateOptionsDialog(
      title = blockTitle,
      sectionLabel = blockSectionLabel,
      isCurrentlyEnabled = isCurrentlyEnabled,
      onEdit = {
        haptics.click()
        when (selection) {
          is SelectedSubordinateBlock.Trigger -> {
            editingTrigger = selection.item
            pendingTriggerConfig = selection.item.type
          }
          is SelectedSubordinateBlock.Constraint -> {
            editingConstraint = selection.item
            pendingConstraintConfig = selection.item.type
          }
          is SelectedSubordinateBlock.Action -> {
            editingAction = selection.item
            pendingActionConfig = selection.item.type
          }
        }
        selectedSubordinate = null
      },
      onDelete = {
        haptics.reject()
        when (selection) {
          is SelectedSubordinateBlock.Trigger -> triggers.removeAll { it.id == selection.item.id }
          is SelectedSubordinateBlock.Constraint ->
            constraints.removeAll { it.id == selection.item.id }
          is SelectedSubordinateBlock.Action -> actions.removeAll { it.id == selection.item.id }
        }
        selectedSubordinate = null
      },
      onCut = {
        haptics.click()
        copiedBlock =
          when (selection) {
            is SelectedSubordinateBlock.Trigger -> {
              triggers.removeAll { it.id == selection.item.id }
              CopiedSubordinateBlock.Trigger(selection.item)
            }
            is SelectedSubordinateBlock.Constraint -> {
              constraints.removeAll { it.id == selection.item.id }
              CopiedSubordinateBlock.Constraint(selection.item)
            }
            is SelectedSubordinateBlock.Action -> {
              actions.removeAll { it.id == selection.item.id }
              CopiedSubordinateBlock.Action(selection.item)
            }
          }
        selectedSubordinate = null
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          val res =
            snackbarHostState.showSnackbar(
              message = "Cut '$blockTitle'",
              actionLabel = "Paste",
            )
          if (res == SnackbarResult.ActionPerformed) {
            when (val clip = copiedBlock) {
              is CopiedSubordinateBlock.Trigger ->
                triggers += clip.item.copy(id = UUID.randomUUID().toString())
              is CopiedSubordinateBlock.Constraint ->
                constraints += clip.item.copy(id = UUID.randomUUID().toString())
              is CopiedSubordinateBlock.Action ->
                actions += clip.item.copy(id = UUID.randomUUID().toString())
              null -> Unit
            }
          }
        }
      },
      onCopy = {
        haptics.click()
        copiedBlock =
          when (selection) {
            is SelectedSubordinateBlock.Trigger -> CopiedSubordinateBlock.Trigger(selection.item)
            is SelectedSubordinateBlock.Constraint ->
              CopiedSubordinateBlock.Constraint(selection.item)
            is SelectedSubordinateBlock.Action -> CopiedSubordinateBlock.Action(selection.item)
          }
        selectedSubordinate = null
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          val res =
            snackbarHostState.showSnackbar(
              message = "Copied '$blockTitle'",
              actionLabel = "Paste",
            )
          if (res == SnackbarResult.ActionPerformed) {
            when (val clip = copiedBlock) {
              is CopiedSubordinateBlock.Trigger ->
                triggers += clip.item.copy(id = UUID.randomUUID().toString())
              is CopiedSubordinateBlock.Constraint ->
                constraints += clip.item.copy(id = UUID.randomUUID().toString())
              is CopiedSubordinateBlock.Action ->
                actions += clip.item.copy(id = UUID.randomUUID().toString())
              null -> Unit
            }
          }
        }
      },
      onToggleEnabled = {
        haptics.tick()
        when (selection) {
          is SelectedSubordinateBlock.Trigger -> {
            val idx = triggers.indexOfFirst { it.id == selection.item.id }
            if (idx >= 0) {
              triggers[idx] = triggers[idx].copy(isEnabled = !triggers[idx].isEnabled)
            }
          }
          is SelectedSubordinateBlock.Constraint -> {
            val idx = constraints.indexOfFirst { it.id == selection.item.id }
            if (idx >= 0) {
              constraints[idx] = constraints[idx].copy(isEnabled = !constraints[idx].isEnabled)
            }
          }
          is SelectedSubordinateBlock.Action -> {
            val idx = actions.indexOfFirst { it.id == selection.item.id }
            if (idx >= 0) {
              actions[idx] = actions[idx].copy(isEnabled = !actions[idx].isEnabled)
            }
          }
        }
        selectedSubordinate = null
      },
      onHelp = {
        haptics.click()
        helpDialogInfo = buildBlockHelpInfo(selection)
        selectedSubordinate = null
      },
      onDismiss = { selectedSubordinate = null },
    )
  }

  helpDialogInfo?.let { info ->
    PulseDialog(
      onDismissRequest = { helpDialogInfo = null },
      overline = info.sectionLabel,
      subtitle = info.subtitle,
      icon = Icons.AutoMirrored.Filled.HelpOutline,
      title = { Text(info.title) },
      text = {
        Text(
          text = info.details,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.verticalScroll(rememberScrollState()),
        )
      },
      confirmButton = {
        TextButton(onClick = { helpDialogInfo = null }) {
          Text("Got it")
        }
      },
      modifier = Modifier.testTag("block_help_dialog"),
    )
  }

  if (showCategoryDialog) {
    PulseDialog(
      onDismissRequest = { showCategoryDialog = false },
      icon = Icons.Filled.Category,
      subtitle = "Choose how this macro is grouped in your library.",
      title = { Text("Macro Category") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ExpressiveConnectedFilterGroup(
            items = MacroCategory.entries.filter { it != MacroCategory.ALL },
            selectedItem = if (category == MacroCategory.ALL) MacroCategory.SYSTEM else category,
            labelProvider = { it.label },
            onSelect = {
              category = it
              showCategoryDialog = false
            },
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showCategoryDialog = false }) {
          Text("Done")
        }
      },
    )
  }

  pendingTriggerConfig?.let { type ->
    TriggerConfigDialog(
      type = type,
      editingTrigger = editingTrigger,
      onDismiss = {
        pendingTriggerConfig = null
        editingTrigger = null
      },
      onConfirm = { trig ->
        haptics.confirm()
        val prev = editingTrigger
        if (prev != null) {
          val idx = triggers.indexOfFirst { it.id == prev.id }
          if (idx >= 0) {
            triggers[idx] = trig.copy(id = prev.id, isEnabled = prev.isEnabled)
          } else {
            triggers += trig
          }
        } else {
          triggers += trig
        }
        pendingTriggerConfig = null
        editingTrigger = null
        activePickerSection = null
      },
    )
  }

  if (showCodeViewDialog) {
    PulseDialog(
      onDismissRequest = { showCodeViewDialog = false },
      modifier = Modifier.testTag("macro_code_view_dialog"),
      icon = Icons.Filled.Code,
      subtitle = "ACTION_TYPE | Label | key=val; key2=val2 (//DISABLED to skip)",
      title = { Text("Macro Code View") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (codeViewError != null) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth().testTag("code_view_error_banner"),
            ) {
              Text(
                text = codeViewError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
          OutlinedTextField(
            value = codeViewText,
            onValueChange = {
              codeViewText = it
              if (codeViewError != null) codeViewError = null
            },
            textStyle = CodeTextStyle,
            minLines = 6,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().testTag("code_view_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            when (val parsed = MacroBackupCodec.parseCodeToActions(codeViewText)) {
              is MacroCodeParseResult.Success -> {
                haptics.confirm()
                actions.clear()
                actions.addAll(parsed.actions)
                showCodeViewDialog = false
                codeViewError = null
                coroutineScope.launch {
                  snackbarHostState.showSnackbar("Applied ${parsed.actions.size} action(s) from Code View")
                }
              }
              is MacroCodeParseResult.Failure -> {
                haptics.reject()
                codeViewError = "Line ${parsed.lineNumber}: ${parsed.message}"
              }
            }
          },
          modifier = Modifier.testTag("code_view_apply_button"),
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCodeViewDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  pendingActionConfig?.let { type ->
    ActionConfigDialog(
      type = type,
      editingAction = editingAction,
      availableScripts = availableScripts,
      existingMacros = existingMacros.filter { it.id != initialMacro?.id },
      defaultProfiles = defaultProfiles,
      dataTables = dataTables,
      initialDataSourceType = dataSourceType,
      initialDataSourceId = dataSourceId,
      availableVariables =
        (localVariables.map { it.name } + globalVariables.map { it.name })
          .map { it.trim() }
          .filter { it.isNotEmpty() }
          .distinctBy { it.lowercase() },
      onOpenGestureStudio = {
        pendingActionConfig = null
        editingAction = null
        activePickerSection = null
        onOpenGestureStudioForAction(type)
      },
      onDismiss = {
        pendingActionConfig = null
        editingAction = null
      },
      onConfirm = { act ->
        haptics.confirm()
        val prev = editingAction
        if (prev != null) {
          val idx = actions.indexOfFirst { it.id == prev.id }
          if (idx >= 0) {
            actions[idx] = act.copy(id = prev.id, isEnabled = prev.isEnabled)
          } else {
            actions += act
          }
        } else {
          actions += act
        }
        pendingActionConfig = null
        editingAction = null
        activePickerSection = null
      },
    )
  }

  pendingConstraintConfig?.let { type ->
    ConstraintConfigDialog(
      type = type,
      editingConstraint = editingConstraint,
      onDismiss = {
        pendingConstraintConfig = null
        editingConstraint = null
      },
      onConfirm = { con ->
        haptics.confirm()
        val prev = editingConstraint
        if (prev != null) {
          val idx = constraints.indexOfFirst { it.id == prev.id }
          if (idx >= 0) {
            constraints[idx] = con.copy(id = prev.id, isEnabled = prev.isEnabled)
          } else {
            constraints += con
          }
        } else {
          constraints += con
        }
        pendingConstraintConfig = null
        editingConstraint = null
        activePickerSection = null
      },
    )
  }

  when (activeToolSheet) {
    EditorToolSheet.LOAD -> {
      LoadMacroTemplateSheet(
        existingMacros = existingMacros.filter { it.id != initialMacro?.id },
        actionBlocks = actionBlocks,
        sharedScenes = sharedScenes,
        onLoadTemplate = { tName, tDesc, tCat, tTriggers, tConstraints, tActions, tVars ->
          haptics.confirm()
          if (name.isBlank()) name = tName
          if (description.isBlank()) description = tDesc
          category = tCat
          triggers.addAll(tTriggers.map { it.copy(id = UUID.randomUUID().toString()) })
          constraints.addAll(tConstraints.map { it.copy(id = UUID.randomUUID().toString()) })
          actions.addAll(tActions.map { it.copy(id = UUID.randomUUID().toString()) })
          tVars.forEach { v ->
            if (localVariables.none { it.name.equals(v.name, ignoreCase = true) }) {
              localVariables += v.copy(id = UUID.randomUUID().toString())
            }
          }
          activeToolSheet = null
        },
        onDismiss = { activeToolSheet = null },
      )
    }
    EditorToolSheet.VARIABLE -> {
      MacroVariablesSheet(
        localVariables = localVariables,
        globalVariables = globalVariables,
        onSaveLocalVariable = { vName, vType, vValue ->
          val clean = vName.trim()
          if (clean.isNotBlank()) {
            val idx = localVariables.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
            val item = GlobalVariableItem(name = clean, type = vType, value = vValue)
            if (idx >= 0) {
              localVariables[idx] = item.copy(id = localVariables[idx].id)
            } else {
              localVariables += item
            }
          }
        },
        onDeleteLocalVariable = { id -> localVariables.removeAll { it.id == id } },
        onSaveGlobalVariable = onSaveGlobalVariable,
        onDeleteGlobalVariable = onDeleteGlobalVariable,
        onDismiss = { activeToolSheet = null },
      )
    }
    null -> Unit
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoadMacroTemplateSheet(
  existingMacros: List<Macro>,
  actionBlocks: List<ActionBlockItem>,
  sharedScenes: List<SharedSceneItem>,
  onLoadTemplate: (
    name: String,
    description: String,
    category: MacroCategory,
    triggers: List<MacroTrigger>,
    constraints: List<MacroConstraint>,
    actions: List<MacroAction>,
    localVariables: List<GlobalVariableItem>,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    LazyColumn(
      modifier = Modifier.navigationBarsPadding(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = "Load Template or Block",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          text = "Append triggers, constraints, and actions into this macro",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        Text(
          text = "Quick Starter Presets",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      item {
        PhysicsPressableCard(
          onClick = {
            onLoadTemplate(
              "Battery Saver Guard",
              "Dim display to 25% when battery drops below 20%",
              MacroCategory.BATTERY,
              listOf(
                MacroTrigger(
                  id = UUID.randomUUID().toString(),
                  type = TriggerType.BATTERY_LEVEL,
                  label = "Battery BELOW 20%",
                  summary = "Threshold: 20%",
                  params = mapOf("threshold" to "20", "mode" to "BELOW"),
                )
              ),
              listOf(
                MacroConstraint(
                  id = UUID.randomUUID().toString(),
                  type = ConstraintType.SCREEN_IS_ON,
                  label = "Screen Is On",
                  summary = "Only run while display is awake",
                )
              ),
              listOf(
                MacroAction(
                  id = UUID.randomUUID().toString(),
                  type = ActionType.SET_BRIGHTNESS,
                  label = "Brightness 25%",
                  summary = "Level: 25%",
                  params = mapOf("percent" to "25"),
                )
              ),
              emptyList(),
            )
          }
        ) {
          Text("Battery Saver Guard", style = MaterialTheme.typography.titleMedium)
          Text(
            "Trigger: Battery < 20% • Constraint: Screen On • Action: Brightness 25%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        PhysicsPressableCard(
          onClick = {
            onLoadTemplate(
              "Night Bedtime Quiet",
              "Enable Do Not Disturb and dim screen at night",
              MacroCategory.SYSTEM,
              listOf(
                MacroTrigger(
                  id = UUID.randomUUID().toString(),
                  type = TriggerType.MANUAL_QUICK,
                  label = "Manual / Quick Run",
                  summary = "On-Demand",
                )
              ),
              listOf(
                MacroConstraint(
                  id = UUID.randomUUID().toString(),
                  type = ConstraintType.TIME_WINDOW,
                  label = "22:00 – 7:00",
                  summary = "Active hours",
                  params = mapOf("startHour" to "22", "endHour" to "7"),
                )
              ),
              listOf(
                MacroAction(
                  id = UUID.randomUUID().toString(),
                  type = ActionType.SET_DND_MODE,
                  label = "DND ON",
                  summary = "Enabled: true",
                  params = mapOf("enabled" to "true"),
                ),
                MacroAction(
                  id = UUID.randomUUID().toString(),
                  type = ActionType.SET_BRIGHTNESS,
                  label = "Brightness 15%",
                  summary = "Level: 15%",
                  params = mapOf("percent" to "15"),
                ),
              ),
              emptyList(),
            )
          }
        ) {
          Text("Night Bedtime Quiet", style = MaterialTheme.typography.titleMedium)
          Text(
            "Constraint: 22:00–07:00 • Actions: DND ON + Brightness 15%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (actionBlocks.isNotEmpty()) {
        item {
          Text(
            text = "Action Blocks",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        items(items = actionBlocks, key = { "ab_${it.id}" }) { block ->
          PhysicsPressableCard(
            onClick = {
              onLoadTemplate(
                block.name,
                block.description,
                MacroCategory.SYSTEM,
                emptyList(),
                emptyList(),
                block.actions,
                emptyList(),
              )
            }
          ) {
            Text(block.name, style = MaterialTheme.typography.titleMedium)
            Text(
              "${block.actions.size} action(s) • ${block.description}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (sharedScenes.isNotEmpty()) {
        item {
          Text(
            text = "Shared Scenes",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        items(items = sharedScenes, key = { "ss_${it.id}" }) { scene ->
          PhysicsPressableCard(
            onClick = {
              onLoadTemplate(
                scene.title,
                scene.summary,
                MacroCategory.PRODUCTIVITY,
                emptyList(),
                emptyList(),
                scene.actions,
                emptyList(),
              )
            }
          ) {
            Text(scene.title, style = MaterialTheme.typography.titleMedium)
            Text(
              "${scene.category} • ${scene.summary}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (existingMacros.isNotEmpty()) {
        item {
          Text(
            text = "Saved Macros",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        items(items = existingMacros, key = { "em_${it.id}" }) { m ->
          PhysicsPressableCard(
            onClick = {
              onLoadTemplate(
                "${m.name} Copy",
                m.description,
                m.category,
                m.triggers,
                m.constraints,
                m.actions,
                m.localVariables,
              )
            }
          ) {
            Text(m.name, style = MaterialTheme.typography.titleMedium)
            Text(
              "${m.triggers.size} trigger(s) • ${m.constraints.size} constraint(s) • ${m.actions.size} action(s)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MacroVariablesSheet(
  localVariables: List<GlobalVariableItem>,
  globalVariables: List<GlobalVariableItem>,
  onSaveLocalVariable: (name: String, type: GlobalVarType, value: String) -> Unit,
  onDeleteLocalVariable: (String) -> Unit,
  onSaveGlobalVariable: (name: String, type: GlobalVarType, value: String) -> Unit,
  onDeleteGlobalVariable: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var isLocalScope by remember { mutableStateOf(true) }
  var varName by remember { mutableStateOf("") }
  var varType by remember { mutableStateOf(GlobalVarType.STRING) }
  var varValue by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Macro Variables",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
      )
      Text(
        text = "Manage local variables for this macro or shared global variables",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      ExpressiveConnectedFilterGroup(
        items = listOf(true, false),
        selectedItem = isLocalScope,
        labelProvider = { local -> if (local) "Local (${localVariables.size})" else "Global (${globalVariables.size})" },
        onSelect = { isLocalScope = it },
      )

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = if (isLocalScope) "Add Local Variable" else "Add Global Variable",
            style = MaterialTheme.typography.titleSmall,
          )
          OutlinedTextField(
            value = varName,
            onValueChange = { varName = it },
            label = { Text("Variable Name") },
            placeholder = { Text("e.g., retry_count") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("editor_var_name_input"),
          )
          ExpressiveConnectedFilterGroup(
            items = GlobalVarType.entries,
            selectedItem = varType,
            labelProvider = { it.label },
            onSelect = { varType = it },
          )
          OutlinedTextField(
            value = varValue,
            onValueChange = { varValue = it },
            label = { Text("Initial Value") },
            placeholder = { Text(if (varType == GlobalVarType.BOOLEAN) "true / false" else "Value") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("editor_var_value_input"),
          )
          Button(
            enabled = varName.isNotBlank(),
            onClick = {
              val clean = varName.trim()
              if (clean.isNotBlank()) {
                haptics.confirm()
                if (isLocalScope) {
                  onSaveLocalVariable(clean, varType, varValue)
                } else {
                  onSaveGlobalVariable(clean, varType, varValue)
                }
                varName = ""
                varValue = ""
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("editor_save_var_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isLocalScope) "Save Local Variable" else "Save Global Variable")
          }
        }
      }

      val activeList = if (isLocalScope) localVariables else globalVariables
      if (activeList.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Text(
            text =
              if (isLocalScope) "No local variables on this macro yet."
              else "No global variables created yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          )
        }
      } else {
        activeList.forEach { item ->
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.name,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                  text = "${item.type.label} = ${item.value.ifBlank { "\"\"" }}",
                  style = CodeTextStyle,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              IconButton(
                onClick = {
                  haptics.reject()
                  if (isLocalScope) onDeleteLocalVariable(item.id)
                  else onDeleteGlobalVariable(item.id)
                }
              ) {
                Icon(
                  Icons.Filled.DeleteOutline,
                  contentDescription = "Delete ${item.name}",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
private fun MacroSectionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  containerColor: Color,
  onAddClick: () -> Unit,
  buttonTag: String,
  cardTag: String,
  onPasteClick: (() -> Unit)? = null,
  pasteTag: String = "",
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .animateContentSize(
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = Spring.StiffnessMediumLow,
            )
        )
        .testTag(cardTag),
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (onPasteClick != null) {
            FilledTonalIconButton(
              onClick = onPasteClick,
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                  contentColor = accentColor,
                ),
              modifier = if (pasteTag.isNotEmpty()) Modifier.testTag(pasteTag) else Modifier,
            ) {
              Icon(Icons.Filled.ContentPaste, contentDescription = "Paste $title")
            }
          }
          FilledTonalIconButton(
            onClick = onAddClick,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                contentColor = accentColor,
              ),
            modifier = Modifier.testTag(buttonTag),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Add $title")
          }
        }
      }
      content()
    }
  }
}

@Composable
private fun SubordinateBlockRow(
  title: String,
  subtitle: String,
  accentColor: Color,
  isEnabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .alpha(if (isEnabled) 1f else 0.55f),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.width(3.dp)
          .height(28.dp)
          .background(accentColor.copy(alpha = if (isEnabled) 0.8f else 0.35f), RoundedCornerShape(999.dp))
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
          fontWeight = FontWeight.Medium,
          textDecoration = if (isEnabled) TextDecoration.None else TextDecoration.LineThrough,
        ),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = if (isEnabled) subtitle else "Disabled • $subtitle",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SubordinateActionRow(
  index: Int,
  total: Int,
  action: MacroAction,
  accentColor: Color,
  onClick: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(onClick = onClick)
        .padding(start = 16.dp, end = if (total > 1) 6.dp else 16.dp, top = 10.dp, bottom = 10.dp)
        .alpha(if (action.isEnabled) 1f else 0.55f),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.width(3.dp)
          .height(28.dp)
          .background(
            accentColor.copy(alpha = if (action.isEnabled) 0.8f else 0.35f),
            RoundedCornerShape(999.dp),
          )
    )
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = accentColor.copy(alpha = if (action.isEnabled) 0.14f else 0.08f),
      modifier = Modifier.size(34.dp),
    ) {
      Icon(
        imageVector = resolveActionIcon(action.type, action.label),
        contentDescription = action.label,
        tint = accentColor.copy(alpha = if (action.isEnabled) 1f else 0.55f),
        modifier = Modifier.padding(7.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "${index + 1}. ${action.label}",
        style = MaterialTheme.typography.titleSmall.copy(
          fontWeight = FontWeight.Medium,
          textDecoration = if (action.isEnabled) TextDecoration.None else TextDecoration.LineThrough,
        ),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = if (action.isEnabled) action.summary else "Disabled • ${action.summary}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (total > 1) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (index > 0) {
          IconButton(onClick = onMoveUp) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
          }
        }
        if (index < total - 1) {
          IconButton(onClick = onMoveDown) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
          }
        }
      }
    }
  }
}

@Composable
private fun SubordinateOptionsDialog(
  title: String,
  sectionLabel: String,
  isCurrentlyEnabled: Boolean,
  onEdit: (() -> Unit)? = null,
  onDelete: () -> Unit,
  onCut: () -> Unit,
  onCopy: () -> Unit,
  onToggleEnabled: () -> Unit,
  onHelp: () -> Unit,
  onDismiss: () -> Unit,
) {
  PulseDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("subordinate_options_dialog"),
    overline = sectionLabel,
    title = {
      Text(
        text = title,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (onEdit != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SubordinateDialogOptionRow(
              label = "Edit",
              icon = Icons.Filled.Edit,
              tint = MaterialTheme.colorScheme.primary,
              onClick = onEdit,
              modifier = Modifier.weight(1f).testTag("block_dialog_edit"),
            )
            SubordinateDialogOptionRow(
              label = "Help",
              icon = Icons.AutoMirrored.Filled.HelpOutline,
              tint = MaterialTheme.colorScheme.primary,
              onClick = onHelp,
              modifier = Modifier.weight(1f).testTag("block_dialog_help"),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SubordinateDialogOptionRow(
            label = "Cut",
            icon = Icons.Filled.ContentCut,
            tint = MaterialTheme.colorScheme.onSurface,
            onClick = onCut,
            modifier = Modifier.weight(1f).testTag("block_dialog_cut"),
          )
          SubordinateDialogOptionRow(
            label = "Copy",
            icon = Icons.Filled.ContentCopy,
            tint = MaterialTheme.colorScheme.onSurface,
            onClick = onCopy,
            modifier = Modifier.weight(1f).testTag("block_dialog_copy"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SubordinateDialogOptionRow(
            label = if (isCurrentlyEnabled) "Disable" else "Enable",
            icon =
              if (isCurrentlyEnabled) Icons.Filled.Block
              else Icons.Filled.CheckCircleOutline,
            tint = MaterialTheme.colorScheme.onSurface,
            onClick = onToggleEnabled,
            modifier = Modifier.weight(1f).testTag("block_dialog_disable"),
          )
          SubordinateDialogOptionRow(
            label = "Delete",
            icon = Icons.Filled.DeleteOutline,
            tint = MaterialTheme.colorScheme.error,
            onClick = onDelete,
            modifier = Modifier.weight(1f).testTag("block_dialog_delete"),
          )
        }
        if (onEdit == null) {
          SubordinateDialogOptionRow(
            label = "Help",
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            tint = MaterialTheme.colorScheme.primary,
            onClick = onHelp,
            modifier = Modifier.fillMaxWidth().testTag("block_dialog_help"),
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}

@Composable
private fun SubordinateDialogOptionRow(
  label: String,
  icon: ImageVector,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        color = tint,
      )
    }
  }
}

private fun buildBlockHelpInfo(selection: SelectedSubordinateBlock): BlockHelpInfo =
  when (selection) {
    is SelectedSubordinateBlock.Trigger -> {
      val t = selection.item
      BlockHelpInfo(
        sectionLabel = "Trigger",
        title = t.type.title,
        subtitle = t.type.subtitle,
        details =
          when (t.type) {
            TriggerType.TIME_INTERVAL ->
              "Schedule triggers automatically run this macro at the exact clock time (hour, minute, and second) you set while the automation engine is active."
            TriggerType.MANUAL_QUICK ->
              "Manual triggers let you launch this macro on demand from your macro library or quick controls."
            else ->
              "When this trigger event occurs and all enabled constraints pass, the macro executes its enabled actions in sequence."
          },
      )
    }
    is SelectedSubordinateBlock.Constraint -> {
      val c = selection.item
      BlockHelpInfo(
        sectionLabel = "Constraint",
        title = c.type.title,
        subtitle = c.type.subtitle,
        details =
          "Constraints act as safety checks before the macro runs. Every enabled constraint must be satisfied for actions to execute.",
      )
    }
    is SelectedSubordinateBlock.Action -> {
      val a = selection.item
      BlockHelpInfo(
        sectionLabel = "Action",
        title = a.type.title,
        subtitle = a.type.subtitle,
        details =
          "Actions run sequentially from top to bottom inside the Action card. You can disable an action temporarily without deleting it, or copy and paste it to reuse steps.",
      )
    }
  }

@Composable
private fun TriggerConfigDialog(
  type: TriggerType,
  editingTrigger: MacroTrigger? = null,
  onDismiss: () -> Unit,
  onConfirm: (MacroTrigger) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val initParams = editingTrigger?.params.orEmpty()
  var sliderValue by remember(type, editingTrigger?.id) {
    mutableFloatStateOf((initParams["threshold"]?.toFloatOrNull() ?: 20f).coerceIn(5f, 95f))
  }
  var boolOption by remember(type, editingTrigger?.id) {
    val parsed =
      when (type) {
        TriggerType.BATTERY_LEVEL -> !initParams["mode"].equals("BELOW", ignoreCase = true)
        TriggerType.CHARGING_STATE -> initParams["charging"]?.toBooleanStrictOrNull() ?: true
        TriggerType.WIFI_STATE -> initParams["connected"]?.toBooleanStrictOrNull() ?: true
        TriggerType.SCREEN_STATE -> !initParams["state"].equals("OFF", ignoreCase = true)
        TriggerType.HEADSET_PLUG -> initParams["plugged"]?.toBooleanStrictOrNull() ?: true
        else -> true
      }
    mutableStateOf(parsed)
  }
  var textInput by remember(type, editingTrigger?.id) {
    val initialText =
      when (type) {
        TriggerType.APP_LAUNCHED -> initParams["packageName"].orEmpty()
        TriggerType.NOTIFICATION_RECEIVED -> initParams["contains"].orEmpty()
        else -> ""
      }
    mutableStateOf(initialText)
  }
  val initialCal = remember { Calendar.getInstance() }
  var scheduleHour by remember(type, editingTrigger?.id) {
    mutableIntStateOf(initParams["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: initialCal.get(Calendar.HOUR_OF_DAY))
  }
  var scheduleMinute by remember(type, editingTrigger?.id) {
    mutableIntStateOf(initParams["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: initialCal.get(Calendar.MINUTE))
  }
  var scheduleSecond by remember(type, editingTrigger?.id) {
    mutableIntStateOf(initParams["second"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0)
  }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Trigger • ${type.category}",
    subtitle = type.subtitle,
    icon = Icons.Filled.Bolt,
    title = { Text(if (editingTrigger != null) "Edit ${type.title}" else type.title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (type) {
          TriggerType.BATTERY_LEVEL -> {
            Text("Threshold: ${sliderValue.roundToInt()}%")
            Slider(
              value = sliderValue,
              onValueChange = {
                sliderValue = it
                haptics.tick()
              },
              valueRange = 5f..95f,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { boolOption = false },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(if (!boolOption) "• Below" else "Below", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = { boolOption = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(if (boolOption) "• Above" else "Above", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          TriggerType.TIME_INTERVAL -> {
            ScheduleClockPicker(
              hour24 = scheduleHour,
              minute = scheduleMinute,
              second = scheduleSecond,
              onTimeChange = { h, m, s ->
                scheduleHour = h
                scheduleMinute = m
                scheduleSecond = s
              },
            )
            Text(
              text = "Runs automatically every day at ${formatScheduleTime12h(scheduleHour, scheduleMinute, scheduleSecond)} while the automation engine is active.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TriggerType.CHARGING_STATE,
          TriggerType.WIFI_STATE,
          TriggerType.SCREEN_STATE,
          TriggerType.HEADSET_PLUG -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { boolOption = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(
                  if (boolOption) "• Connected / On" else "Connected / On",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = { boolOption = false },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(
                  if (!boolOption) "• Disconnected / Off" else "Disconnected / Off",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          TriggerType.APP_LAUNCHED -> {
            OutlinedTextField(
              value = textInput,
              onValueChange = { textInput = it },
              label = { Text("App Package Filter") },
              placeholder = { Text("com.android.chrome") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          TriggerType.NOTIFICATION_RECEIVED -> {
            OutlinedTextField(
              value = textInput,
              onValueChange = { textInput = it },
              label = { Text("Keyword Filter (optional)") },
              placeholder = { Text("OTP, Alert, Urgent") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          TriggerType.SHAKE_DEVICE, TriggerType.MANUAL_QUICK -> Unit
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val id = UUID.randomUUID().toString()
          val trigger =
            when (type) {
              TriggerType.BATTERY_LEVEL -> {
                val pct = sliderValue.roundToInt()
                val mode = if (boolOption) "ABOVE" else "BELOW"
                MacroTrigger(
                  id,
                  type,
                  "Battery $mode $pct%",
                  "Threshold: $pct%",
                  mapOf("threshold" to pct.toString(), "mode" to mode),
                )
              }
              TriggerType.TIME_INTERVAL -> {
                val time12 = formatScheduleTime12h(scheduleHour, scheduleMinute, scheduleSecond)
                val time24 = formatScheduleTime24h(scheduleHour, scheduleMinute, scheduleSecond)
                MacroTrigger(
                  id = id,
                  type = TriggerType.TIME_INTERVAL,
                  label = "Schedule $time12",
                  summary = "Daily at $time24",
                  params =
                    mapOf(
                      "scheduleMode" to "CLOCK",
                      "hour" to scheduleHour.toString(),
                      "minute" to scheduleMinute.toString(),
                      "second" to scheduleSecond.toString(),
                      "timeLabel" to time12,
                    ),
                )
              }
              TriggerType.CHARGING_STATE ->
                MacroTrigger(
                  id,
                  type,
                  if (boolOption) "Power Connected" else "Power Disconnected",
                  "Charging: $boolOption",
                  mapOf("charging" to boolOption.toString()),
                )
              TriggerType.WIFI_STATE ->
                MacroTrigger(
                  id,
                  type,
                  if (boolOption) "Wi-Fi Connected" else "Wi-Fi Disconnected",
                  "Connected: $boolOption",
                  mapOf("connected" to boolOption.toString()),
                )
              TriggerType.SCREEN_STATE -> {
                val state = if (boolOption) "ON" else "OFF"
                MacroTrigger(id, type, "Screen Turns $state", "State: $state", mapOf("state" to state))
              }
              TriggerType.HEADSET_PLUG ->
                MacroTrigger(
                  id,
                  type,
                  if (boolOption) "Headset Plugged" else "Headset Unplugged",
                  "Plugged: $boolOption",
                  mapOf("plugged" to boolOption.toString()),
                )
              TriggerType.APP_LAUNCHED ->
                MacroTrigger(
                  id,
                  type,
                  "App Launched: ${textInput.ifBlank { "Any App" }}",
                  "Package: ${textInput.ifBlank { "*" }}",
                  mapOf("packageName" to textInput.trim()),
                )
              TriggerType.NOTIFICATION_RECEIVED ->
                MacroTrigger(
                  id,
                  type,
                  "Notification '${textInput.ifBlank { "Any" }}'",
                  "Filter: ${textInput.ifBlank { "All" }}",
                  mapOf("contains" to textInput.trim()),
                )
              TriggerType.SHAKE_DEVICE ->
                MacroTrigger(id, type, "Shake Device", "Accelerometer Shake")
              TriggerType.MANUAL_QUICK ->
                MacroTrigger(id, type, "Manual / Quick Run", "On-Demand")
            }
          onConfirm(
            trigger.copy(
              id = editingTrigger?.id ?: trigger.id,
              isEnabled = editingTrigger?.isEnabled ?: trigger.isEnabled,
            )
          )
        }
      ) {
        Text(if (editingTrigger != null) "Save Changes" else "Add Trigger")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

private enum class ClickTargetMode(
  val title: String,
  val subtitle: String,
) {
  CURRENT_FOCUS("Current Focus", "Click whichever element is focused"),
  TEXT_CONTENT("Text Content", "Find and click by visible text or label"),
  XY_LOCATION("X, Y Location", "Click at exact screen coordinates"),
  IDENTIFY_IN_APP("Identify in App", "Match target inside a specific app"),
  VIEW_ID("View ID", "Find and click by Android resource ID"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionConfigDialog(
  type: ActionType,
  editingAction: MacroAction? = null,
  availableScripts: List<CustomScript>,
  existingMacros: List<Macro> = emptyList(),
  defaultProfiles: List<DefaultDataProfile> = emptyList(),
  dataTables: List<DataTableItem> = emptyList(),
  initialDataSourceType: String = "",
  initialDataSourceId: String = "",
  availableVariables: List<String> = emptyList(),
  onOpenGestureStudio: () -> Unit,
  onDismiss: () -> Unit,
  onConfirm: (MacroAction) -> Unit,
) {
  val extState = rememberExtendedActionConfigState(type)
  LaunchedEffect(type, editingAction?.id, initialDataSourceType, initialDataSourceId, defaultProfiles, dataTables) {
    if (
      type == ActionType.READ_AND_FILL_MY_DATA &&
        editingAction == null &&
        extState.myDataSourceId.isBlank()
    ) {
      if (initialDataSourceType == "TABLE" && dataTables.any { it.id == initialDataSourceId }) {
        val t = dataTables.first { it.id == initialDataSourceId }
        extState.myDataSourceType = "TABLE"
        extState.myDataSourceId = t.id
        extState.myDataSourceName = t.name
      } else if (initialDataSourceType == "PROFILE" && defaultProfiles.any { it.id == initialDataSourceId }) {
        val p = defaultProfiles.first { it.id == initialDataSourceId }
        extState.myDataSourceType = "PROFILE"
        extState.myDataSourceId = p.id
        extState.myDataSourceName = p.name
      } else if (dataTables.isNotEmpty()) {
        val t = dataTables.first()
        extState.myDataSourceType = "TABLE"
        extState.myDataSourceId = t.id
        extState.myDataSourceName = t.name
      } else if (defaultProfiles.isNotEmpty()) {
        val p = defaultProfiles.first()
        extState.myDataSourceType = "PROFILE"
        extState.myDataSourceId = p.id
        extState.myDataSourceName = p.name
      }
    }
  }
  val haptics = LocalHapticEngine.current
  val context = LocalContext.current
  val isAccessibilityConnected by PulseAccessibilityService.isConnected.collectAsStateWithLifecycle()
  val capturedTarget by PulseAccessibilityService.capturedTarget.collectAsStateWithLifecycle()

  var sliderVal by remember { mutableFloatStateOf(65f) }
  var boolOption by remember { mutableStateOf(true) }
  var selectedScript by remember { mutableStateOf(availableScripts.firstOrNull()) }
  var textA by remember(type) {
    mutableStateOf(
      when (type) {
        ActionType.SET_VOLUME -> "MEDIA"
        ActionType.RUN_CUSTOM_SCRIPT -> availableScripts.firstOrNull()?.code.orEmpty()
        ActionType.GESTURE_SEQUENCE -> "540,1500,540,700,320\n540,700,540,1500,320"
        else -> ""
      }
    )
  }
  var textB by remember(type) {
    mutableStateOf(
      when (type) {
        ActionType.PINCH_ZOOM -> "260"
        ActionType.TWO_FINGER_ROTATE -> "220"
        ActionType.GESTURE_SEQUENCE -> "160"
        ActionType.SCREEN_SWIPE -> "320"
        else -> ""
      }
    )
  }
  var holdDurationStr by remember(type) { mutableStateOf("750") }
  var xStr by remember(type) { mutableStateOf("540") }
  var yStr by remember(type) { mutableStateOf("1150") }
  var endXStr by remember(type) { mutableStateOf("540") }
  var endYStr by remember(type) { mutableStateOf("550") }
  var clickMode by remember(type) { mutableStateOf(ClickTargetMode.XY_LOCATION) }
  var appPackage by remember(type) { mutableStateOf("") }
  var appLabel by remember(type) { mutableStateOf("") }
  var appSearchQuery by remember(type) { mutableStateOf("") }
  var scrollDirection by remember(type) { mutableStateOf("DOWN") }
  var scrollDistancePct by remember(type) { mutableFloatStateOf(55f) }
  var scrollDurationMs by remember(type) { mutableStateOf("350") }
  var waitDelayMsStr by remember(type) { mutableStateOf("1000") }
  var timeoutSecStr by remember(type) {
    mutableStateOf(
      when (type) {
        ActionType.WAIT_FOR_OTP -> "45"
        ActionType.WAIT_FOR_NETWORK -> "15"
        ActionType.PAUSE_FOR_USER -> "0"
        else -> "8"
      }
    )
  }
  var pauseOnTimeoutMode by remember(type) { mutableStateOf("STOP") }
  var airplaneOn by remember(type) { mutableStateOf(true) }
  var otpRegexStr by remember(type) {
    mutableStateOf(com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX)
  }
  var capturedViewId by remember(type) { mutableStateOf("") }
  var capturedElementText by remember(type) { mutableStateOf("") }
  var pasteUseCustomText by remember(type) { mutableStateOf(false) }
  var pasteCustomText by remember(type) { mutableStateOf("") }
  var pasteClearExisting by remember(type) { mutableStateOf(false) }
  var pasteTargetViewId by remember(type) { mutableStateOf(false) }
  var gestureUsePercentage by remember(type) { mutableStateOf(false) }
  var gestureTwoFinger by remember(type) { mutableStateOf(false) }
  var gestureShowTouchLocation by remember(type) { mutableStateOf(true) }
  var gestureBlockUntilComplete by remember(type) { mutableStateOf(true) }
  var seqUsePercentage by remember(type) { mutableStateOf(false) }
  var seqShowTouchLocation by remember(type) { mutableStateOf(true) }
  var seqShowTouchOverlay by remember(type) { mutableStateOf(true) }
  var seqStartX by remember(type) { mutableStateOf("540") }
  var seqStartY by remember(type) { mutableStateOf("1600") }
  var seqSwipes by remember(type) {
    mutableStateOf(
      listOf(
        GestureSwipePoint(x = "540", y = "700"),
        GestureSwipePoint(x = "540", y = "1400"),
      )
    )
  }
  var seqDurationStr by remember(type) { mutableStateOf("320") }
  var seqBlockUntilComplete by remember(type) { mutableStateOf(true) }
  var pinchUsePercentage by remember(type) { mutableStateOf(false) }
  var pinchShowTouchLocation by remember(type) { mutableStateOf(true) }
  var pinchShowTouchOverlay by remember(type) { mutableStateOf(true) }
  var pinchPoint1X by remember(type) { mutableStateOf("300") }
  var pinchPoint1Y by remember(type) { mutableStateOf("1100") }
  var pinchPoint2X by remember(type) { mutableStateOf("780") }
  var pinchPoint2Y by remember(type) { mutableStateOf("1100") }
  var pinchZoomIn by remember(type) { mutableStateOf(true) }
  var pinchZoomAmountPercent by remember(type) { mutableStateOf("50") }
  var pinchDurationStr by remember(type) { mutableStateOf("420") }
  var pinchBlockUntilComplete by remember(type) { mutableStateOf(true) }
  var rotateUsePercentage by remember(type) { mutableStateOf(false) }
  var rotateShowTouchLocation by remember(type) { mutableStateOf(true) }
  var rotateShowTouchOverlay by remember(type) { mutableStateOf(true) }
  var rotatePoint1X by remember(type) { mutableStateOf("300") }
  var rotatePoint1Y by remember(type) { mutableStateOf("1100") }
  var rotatePoint2X by remember(type) { mutableStateOf("780") }
  var rotatePoint2Y by remember(type) { mutableStateOf("1100") }
  var rotateDegreesStr by remember(type) { mutableStateOf("90") }
  var rotateDurationStr by remember(type) { mutableStateOf("520") }
  var rotateBlockUntilComplete by remember(type) { mutableStateOf(true) }

  var onFailPolicy by remember(type, editingAction?.id) {
    mutableStateOf(editingAction?.params?.get("onFail").orEmpty().ifBlank { "SKIP" }.uppercase())
  }
  var onFailRetryCountStr by remember(type, editingAction?.id) {
    mutableStateOf(editingAction?.params?.get("onFailRetryCount").orEmpty().ifBlank { "2" })
  }
  var onFailJumpStepStr by remember(type, editingAction?.id) {
    mutableStateOf(editingAction?.params?.get("onFailJumpStep").orEmpty().ifBlank { "1" })
  }
  var stepTimeoutSecStr by remember(type, editingAction?.id) {
    val ms = editingAction?.params?.get("stepTimeoutMs")?.toLongOrNull()
    mutableStateOf(if (ms != null && ms > 0L) ((ms + 500L) / 1000L).toString() else "")
  }
  var showOnFailOptions by remember(type, editingAction?.id) {
    val hasCustom =
      editingAction?.params?.get("onFail").orEmpty().let { it.isNotBlank() && it != "SKIP" } ||
        !editingAction?.params?.get("stepTimeoutMs").isNullOrBlank()
    mutableStateOf(hasCustom)
  }

  LaunchedEffect(editingAction?.id) {
    val edit = editingAction ?: return@LaunchedEffect
    val p = edit.params
    if (type in EXTENDED_ACTION_TYPES) {
      populateExtendedActionConfigState(extState, edit)
    }
    when (type) {
      ActionType.SET_BRIGHTNESS -> sliderVal = (p["percent"]?.toFloatOrNull() ?: 65f).coerceIn(5f, 100f)
      ActionType.SET_VOLUME -> {
        sliderVal = (p["percent"]?.toFloatOrNull() ?: 65f).coerceIn(5f, 100f)
        textA = p["stream"].orEmpty().ifBlank { "MEDIA" }
      }
      ActionType.SET_AUTO_ROTATE, ActionType.SET_DND_MODE ->
        boolOption = p["enabled"]?.toBooleanStrictOrNull() ?: true
      ActionType.TOGGLE_FLASHLIGHT ->
        boolOption = !p["mode"].equals("OFF", ignoreCase = true)
      ActionType.SCREEN_TAP, ActionType.LONG_PRESS, ActionType.CONTEXT_CLICK -> {
        clickMode =
          runCatching { ClickTargetMode.valueOf(p["clickMode"].orEmpty()) }
            .getOrDefault(ClickTargetMode.XY_LOCATION)
        p["x"]?.let { xStr = it }
        p["y"]?.let { yStr = it }
        p["durationMs"]?.let { holdDurationStr = it }
        p["appPackage"]?.let { appPackage = it }
        p["viewId"]?.let { capturedViewId = it }
        p["targetText"]?.let {
          capturedElementText = it
          if (clickMode == ClickTargetMode.TEXT_CONTENT) textA = it
        }
      }
      ActionType.PASTE_TEXT -> {
        pasteUseCustomText = p["pasteSource"].equals("CUSTOM_TEXT", ignoreCase = true)
        pasteCustomText = p["customText"].orEmpty()
        pasteClearExisting = p["clearExisting"]?.toBooleanStrictOrNull() ?: false
        pasteTargetViewId = p["pasteTarget"].equals("VIEW_ID", ignoreCase = true)
        capturedViewId = p["viewId"].orEmpty()
      }
      ActionType.SCREEN_SWIPE -> {
        gestureUsePercentage = p["coordUnit"].equals("PERCENTAGE", ignoreCase = true)
        gestureTwoFinger = p["fingers"].equals("TWO_FINGER", ignoreCase = true)
        gestureShowTouchLocation = p["showTouchLocation"]?.toBooleanStrictOrNull() ?: true
        gestureBlockUntilComplete = p["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
        p["startX"]?.let { xStr = it }
        p["startY"]?.let { yStr = it }
        p["endX"]?.let { endXStr = it }
        p["endY"]?.let { endYStr = it }
        p["durationMs"]?.let { textB = it }
      }
      ActionType.GESTURE_SEQUENCE -> {
        seqUsePercentage = p["coordUnit"].equals("PERCENTAGE", ignoreCase = true)
        seqShowTouchLocation = p["showTouchLocation"]?.toBooleanStrictOrNull() ?: true
        seqShowTouchOverlay = p["showTouchOverlay"]?.toBooleanStrictOrNull() ?: true
        seqBlockUntilComplete = p["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
        p["startX"]?.let { seqStartX = it }
        p["startY"]?.let { seqStartY = it }
        p["durationMs"]?.let { seqDurationStr = it }
        p["swipes"]?.split(';')?.mapNotNull { seg ->
          val parts = seg.split(',')
          if (parts.size == 2) GestureSwipePoint(parts[0].trim(), parts[1].trim()) else null
        }?.takeIf { it.isNotEmpty() }?.let { seqSwipes = it }
      }
      ActionType.PINCH_ZOOM -> {
        pinchUsePercentage = p["coordUnit"].equals("PERCENTAGE", ignoreCase = true)
        pinchShowTouchLocation = p["showTouchLocation"]?.toBooleanStrictOrNull() ?: true
        pinchShowTouchOverlay = p["showTouchOverlay"]?.toBooleanStrictOrNull() ?: true
        pinchBlockUntilComplete = p["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
        pinchZoomIn = !p["mode"].equals("OUT", ignoreCase = true)
        p["point1X"]?.let { pinchPoint1X = it }
        p["point1Y"]?.let { pinchPoint1Y = it }
        p["point2X"]?.let { pinchPoint2X = it }
        p["point2Y"]?.let { pinchPoint2Y = it }
        p["zoomAmountPercent"]?.let { pinchZoomAmountPercent = it }
        p["durationMs"]?.let { pinchDurationStr = it }
      }
      ActionType.TWO_FINGER_ROTATE -> {
        rotateUsePercentage = p["coordUnit"].equals("PERCENTAGE", ignoreCase = true)
        rotateShowTouchLocation = p["showTouchLocation"]?.toBooleanStrictOrNull() ?: true
        rotateShowTouchOverlay = p["showTouchOverlay"]?.toBooleanStrictOrNull() ?: true
        rotateBlockUntilComplete = p["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
        p["point1X"]?.let { rotatePoint1X = it }
        p["point1Y"]?.let { rotatePoint1Y = it }
        p["point2X"]?.let { rotatePoint2X = it }
        p["point2Y"]?.let { rotatePoint2Y = it }
        p["rotationDegrees"]?.let { rotateDegreesStr = it }
        p["durationMs"]?.let { rotateDurationStr = it }
      }
      ActionType.CLICK_NODE_BY_TEXT -> textA = p["targetText"].orEmpty()
      ActionType.INPUT_TEXT -> textA = p["text"].orEmpty()
      ActionType.SCROLL -> {
        scrollDirection = p["direction"].orEmpty().ifBlank { "DOWN" }
        scrollDistancePct = (p["distancePercent"]?.toFloatOrNull() ?: 55f).coerceIn(20f, 90f)
        scrollDurationMs = p["durationMs"].orEmpty().ifBlank { "350" }
      }
      ActionType.WAIT_DELAY -> waitDelayMsStr = p["delayMs"].orEmpty().ifBlank { "1000" }
      ActionType.WAIT_FOR_ELEMENT, ActionType.IF_EXISTS_CLICK -> {
        textA = p["targetText"].orEmpty().ifBlank { p["waitText"].orEmpty() }
        val ms = p["timeoutMs"]?.toLongOrNull() ?: 8000L
        timeoutSecStr = (ms / 1000L).coerceAtLeast(1L).toString()
      }
      ActionType.PAUSE_FOR_USER -> {
        textA = p["pauseMessage"].orEmpty().ifBlank { p["message"].orEmpty() }
        val ms = p["pauseTimeoutMs"]?.toLongOrNull() ?: 0L
        timeoutSecStr = (ms / 1000L).toString()
        pauseOnTimeoutMode = p["pauseOnTimeout"].orEmpty().ifBlank { "STOP" }
      }
      ActionType.WAIT_FOR_NETWORK -> {
        val ms = p["timeoutMs"]?.toLongOrNull() ?: 15_000L
        timeoutSecStr = (ms / 1000L).coerceAtLeast(1L).toString()
      }
      ActionType.WAIT_FOR_OTP -> {
        textA = p["otpPackageFilter"].orEmpty()
        otpRegexStr = p["otpRegex"].orEmpty().ifBlank { com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX }
        val ms = p["timeoutMs"]?.toLongOrNull() ?: 45_000L
        timeoutSecStr = (ms / 1000L).coerceAtLeast(5L).toString()
      }
      ActionType.AIRPLANE_MODE ->
        airplaneOn = p["airplaneModeEnabled"]?.toBooleanStrictOrNull() ?: true
      ActionType.HAPTIC_VIBRATE ->
        sliderVal = ((p["durationMs"]?.toFloatOrNull() ?: 325f) / 5f).coerceIn(5f, 100f)
      ActionType.SHOW_NOTIFICATION -> {
        textA = p["title"].orEmpty()
        textB = p["body"].orEmpty()
      }
      ActionType.LAUNCH_APP, ActionType.CLEAR_APP_DATA, ActionType.FORCE_STOP_APP -> {
        textA = p["packageName"].orEmpty().ifBlank { p["clearAppDataPackage"].orEmpty() }
        appPackage = textA
        appLabel = p["appName"].orEmpty()
      }
      ActionType.HTTP_WEBHOOK -> textA = p["url"].orEmpty()
      ActionType.RUN_CUSTOM_SCRIPT -> {
        textA = p["code"].orEmpty()
        val sName = p["scriptName"]
        if (!sName.isNullOrBlank()) {
          selectedScript = availableScripts.firstOrNull { it.name == sName }
        }
      }
      else -> Unit
    }
  }

  LaunchedEffect(capturedTarget) {
    val target = capturedTarget ?: return@LaunchedEffect
    appPackage = target.packageName
    appLabel = target.appLabel
    capturedViewId = target.viewId
    capturedElementText = target.text
    xStr = target.x.toString()
    yStr = target.y.toString()
    val pickedHintOrText = target.hint.ifBlank { target.text.ifBlank { target.viewId } }
    if (target.text.isNotBlank()) {
      textA = target.text
    }
    if (pickedHintOrText.isNotBlank()) {
      when (type) {
        ActionType.READ_AND_FILL_MY_DATA -> extState.myDataPlaceholder = pickedHintOrText
        ActionType.WAIT_ELEMENT_GONE,
        ActionType.SCROLL_UNTIL_FOUND -> extState.targetText = pickedHintOrText
        ActionType.READ_SCREEN_TEXT -> extState.query = pickedHintOrText
        ActionType.IF_CONDITION -> extState.opA = pickedHintOrText
        else -> Unit
      }
    }
    PulseAccessibilityService.consumeCapturedTarget()
  }

  DisposableEffect(type) {
    onDispose {
      PulseAccessibilityService.cancelScreenCapture()
    }
  }

  val isInputValid =
    when (type) {
      ActionType.SCREEN_TAP,
      ActionType.LONG_PRESS,
      ActionType.CONTEXT_CLICK ->
        when (clickMode) {
          ClickTargetMode.CURRENT_FOCUS,
          ClickTargetMode.XY_LOCATION -> true
          ClickTargetMode.TEXT_CONTENT -> textA.isNotBlank()
          ClickTargetMode.IDENTIFY_IN_APP -> appPackage.isNotBlank()
          ClickTargetMode.VIEW_ID -> capturedViewId.isNotBlank()
        }
      ActionType.PASTE_TEXT ->
        (!pasteUseCustomText || pasteCustomText.isNotBlank()) &&
          (!pasteTargetViewId || capturedViewId.isNotBlank())
      ActionType.CLICK_NODE_BY_TEXT,
      ActionType.WAIT_FOR_ELEMENT,
      ActionType.IF_EXISTS_CLICK,
      ActionType.INPUT_TEXT,
      ActionType.LAUNCH_APP,
      ActionType.CLEAR_APP_DATA,
      ActionType.FORCE_STOP_APP,
      ActionType.RUN_CUSTOM_SCRIPT -> textA.isNotBlank()
      ActionType.GESTURE_SEQUENCE -> seqSwipes.isNotEmpty()
      else -> if (type in EXTENDED_ACTION_TYPES) isExtendedActionValid(type, extState) else true
    }

  val launchScreenPicker: (PulseAccessibilityService.ScreenCaptureMode) -> Unit = { mode ->
    haptics.click()
    PulseAccessibilityService.beginScreenCapture(context, mode)
  }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Action",
    subtitle = type.subtitle,
    icon = resolveActionIcon(type),
    title = { Text(if (editingAction != null) "Edit ${type.title}" else type.title) },
    maxHeightFraction = 0.86f,
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        when (type) {
          ActionType.SET_BRIGHTNESS, ActionType.SET_VOLUME -> {
            Text("Level: ${sliderVal.roundToInt()}%")
            Slider(
              value = sliderVal,
              onValueChange = {
                sliderVal = it
                haptics.tick()
              },
              valueRange = 5f..100f,
            )
            if (type == ActionType.SET_VOLUME) {
              OutlinedTextField(
                value = textA,
                onValueChange = { textA = it },
                label = { Text("Stream (MEDIA, RING, ALARM)") },
                placeholder = { Text("MEDIA") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
          ActionType.SET_AUTO_ROTATE, ActionType.SET_DND_MODE, ActionType.TOGGLE_FLASHLIGHT -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { boolOption = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(
                  if (boolOption) "• Enable / On" else "Enable / On",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = { boolOption = false },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
              ) {
                Text(
                  if (!boolOption) "• Disable / Off" else "Disable / Off",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          ActionType.SCREEN_TAP,
          ActionType.LONG_PRESS,
          ActionType.CONTEXT_CLICK -> {
            val isLong = type == ActionType.LONG_PRESS
            val verbLabel =
              when (type) {
                ActionType.LONG_PRESS -> "long click"
                ActionType.CONTEXT_CLICK -> "right click / context click"
                else -> "click"
              }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              ClickTargetMode.entries.forEach { mode ->
                val selected = clickMode == mode
                Surface(
                  onClick = {
                    haptics.tick()
                    clickMode = mode
                  },
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                  border =
                    BorderStroke(
                      width = if (selected) 1.5.dp else 1.dp,
                      color =
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("click_mode_${mode.name.lowercase()}"),
                ) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector =
                        if (selected) Icons.Filled.CheckCircle
                        else Icons.Filled.CheckCircleOutline,
                      contentDescription = null,
                      tint =
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = mode.title,
                        style =
                          MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                          ),
                        color =
                          if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                          else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = mode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color =
                          if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }
            }

            if (clickMode != ClickTargetMode.CURRENT_FOCUS && !isAccessibilityConnected) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "Enable PulseMacro Accessibility Service to select directly on your mobile screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                  )
                  OutlinedButton(
                    onClick = {
                      haptics.click()
                      runCatching {
                        context.startActivity(
                          Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                          }
                        )
                      }
                    },
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text("Enable Accessibility Service")
                  }
                }
              }
            }

            when (clickMode) {
              ClickTargetMode.CURRENT_FOCUS -> {
                Text(
                  text = "Performs a $verbLabel on whichever UI element currently has focus.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              ClickTargetMode.TEXT_CONTENT -> {
                FilledTonalButton(
                  enabled = isAccessibilityConnected,
                  onClick = {
                    launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.TEXT_CONTENT)
                  },
                  modifier = Modifier.fillMaxWidth().testTag("select_on_screen_text_button"),
                ) {
                  Icon(Icons.Filled.TouchApp, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Select Text on Mobile Screen")
                }
                OutlinedTextField(
                  value = textA,
                  onValueChange = { textA = it },
                  label = { Text("Text Content") },
                  placeholder = { Text("Tap above or enter text") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("click_text_content_input"),
                )
              }
              ClickTargetMode.XY_LOCATION -> {
                FilledTonalButton(
                  enabled = isAccessibilityConnected,
                  onClick = {
                    launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.XY_LOCATION)
                  },
                  modifier = Modifier.fillMaxWidth().testTag("select_on_screen_xy_button"),
                ) {
                  Icon(Icons.Filled.TouchApp, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Select Point on Mobile Screen")
                }
                OutlinedButton(
                  onClick = onOpenGestureStudio,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text("Pick Visually on Touch Canvas")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = xStr,
                    onValueChange = { xStr = it },
                    label = { Text("X (px)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                  )
                  OutlinedTextField(
                    value = yStr,
                    onValueChange = { yStr = it },
                    label = { Text("Y (px)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                  )
                }
              }
              ClickTargetMode.IDENTIFY_IN_APP -> {
                FilledTonalButton(
                  enabled = isAccessibilityConnected,
                  onClick = {
                    launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.IDENTIFY_IN_APP)
                  },
                  modifier = Modifier.fillMaxWidth().testTag("select_on_screen_app_button"),
                ) {
                  Icon(Icons.Filled.TouchApp, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    if (appPackage.isBlank()) "Select App & Element on Screen"
                    else "Re-select App on Screen",
                  )
                }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth().testTag("captured_app_summary"),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    if (appPackage.isBlank()) {
                      Text(
                        text = "No app selected yet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = "Tap the button above, open the target app on your phone, and tap the item.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    } else {
                      Text(
                        text = appLabel.ifBlank { appPackage.substringAfterLast('.') },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Text(
                        text = appPackage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (capturedElementText.isNotBlank()) {
                        Text(
                          text = "Element: $capturedElementText",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                      }
                      if (capturedViewId.isNotBlank()) {
                        Text(
                          text = "ID: $capturedViewId",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
              ClickTargetMode.VIEW_ID -> {
                FilledTonalButton(
                  enabled = isAccessibilityConnected,
                  onClick = {
                    launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.VIEW_ID)
                  },
                  modifier = Modifier.fillMaxWidth().testTag("select_on_screen_view_id_button"),
                ) {
                  Icon(Icons.Filled.TouchApp, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    if (capturedViewId.isBlank()) "Select View ID on Mobile Screen"
                    else "Re-select View ID on Screen",
                  )
                }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth().testTag("captured_view_id_summary"),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    if (capturedViewId.isBlank()) {
                      Text(
                        text = "No View ID selected yet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = "Tap the button above, then tap the target button or field on your mobile screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    } else {
                      Text(
                        text = capturedViewId.substringAfterLast('/'),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Text(
                        text = capturedViewId,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      if (capturedElementText.isNotBlank()) {
                        Text(
                          text = "Label: $capturedElementText",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                      }
                    }
                  }
                }
              }
            }

            if (isLong) {
              OutlinedTextField(
                value = holdDurationStr,
                onValueChange = { holdDurationStr = it },
                label = { Text("Hold Duration (ms)") },
                placeholder = { Text("750") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("long_click_duration_input"),
              )
            }
          }
          ActionType.SCREEN_SWIPE -> {
            GestureConfigSection(
              usePercentage = gestureUsePercentage,
              onUsePercentageChange = { gestureUsePercentage = it },
              twoFinger = gestureTwoFinger,
              onTwoFingerChange = { gestureTwoFinger = it },
              showTouchLocation = gestureShowTouchLocation,
              onShowTouchLocationChange = { gestureShowTouchLocation = it },
              startXStr = xStr,
              onStartXChange = { xStr = it },
              startYStr = yStr,
              onStartYChange = { yStr = it },
              endXStr = endXStr,
              onEndXChange = { endXStr = it },
              endYStr = endYStr,
              onEndYChange = { endYStr = it },
              durationStr = textB,
              onDurationChange = { textB = it },
              blockUntilComplete = gestureBlockUntilComplete,
              onBlockUntilCompleteChange = { gestureBlockUntilComplete = it },
              onOpenGestureStudio = onOpenGestureStudio,
            )
          }
          ActionType.GESTURE_SEQUENCE -> {
            GestureSequenceConfigSection(
              usePercentage = seqUsePercentage,
              onUsePercentageChange = { seqUsePercentage = it },
              showTouchLocation = seqShowTouchLocation,
              onShowTouchLocationChange = { seqShowTouchLocation = it },
              showTouchOverlay = seqShowTouchOverlay,
              onShowTouchOverlayChange = { seqShowTouchOverlay = it },
              startXStr = seqStartX,
              onStartXChange = { seqStartX = it },
              startYStr = seqStartY,
              onStartYChange = { seqStartY = it },
              swipes = seqSwipes,
              onSwipesChange = { seqSwipes = it },
              durationStr = seqDurationStr,
              onDurationChange = { seqDurationStr = it },
              blockUntilComplete = seqBlockUntilComplete,
              onBlockUntilCompleteChange = { seqBlockUntilComplete = it },
            )
          }
          ActionType.PINCH_ZOOM -> {
            PinchZoomConfigSection(
              usePercentage = pinchUsePercentage,
              onUsePercentageChange = { pinchUsePercentage = it },
              showTouchLocation = pinchShowTouchLocation,
              onShowTouchLocationChange = { pinchShowTouchLocation = it },
              showTouchOverlay = pinchShowTouchOverlay,
              onShowTouchOverlayChange = { pinchShowTouchOverlay = it },
              point1XStr = pinchPoint1X,
              onPoint1XChange = { pinchPoint1X = it },
              point1YStr = pinchPoint1Y,
              onPoint1YChange = { pinchPoint1Y = it },
              point2XStr = pinchPoint2X,
              onPoint2XChange = { pinchPoint2X = it },
              point2YStr = pinchPoint2Y,
              onPoint2YChange = { pinchPoint2Y = it },
              zoomIn = pinchZoomIn,
              onZoomInChange = { pinchZoomIn = it },
              zoomAmountPercentStr = pinchZoomAmountPercent,
              onZoomAmountPercentChange = { pinchZoomAmountPercent = it },
              durationStr = pinchDurationStr,
              onDurationChange = { pinchDurationStr = it },
              blockUntilComplete = pinchBlockUntilComplete,
              onBlockUntilCompleteChange = { pinchBlockUntilComplete = it },
            )
          }
          ActionType.TWO_FINGER_ROTATE -> {
            TwoFingerRotateConfigSection(
              usePercentage = rotateUsePercentage,
              onUsePercentageChange = { rotateUsePercentage = it },
              showTouchLocation = rotateShowTouchLocation,
              onShowTouchLocationChange = { rotateShowTouchLocation = it },
              showTouchOverlay = rotateShowTouchOverlay,
              onShowTouchOverlayChange = { rotateShowTouchOverlay = it },
              point1XStr = rotatePoint1X,
              onPoint1XChange = { rotatePoint1X = it },
              point1YStr = rotatePoint1Y,
              onPoint1YChange = { rotatePoint1Y = it },
              point2XStr = rotatePoint2X,
              onPoint2XChange = { rotatePoint2X = it },
              point2YStr = rotatePoint2Y,
              onPoint2YChange = { rotatePoint2Y = it },
              rotationDegreesStr = rotateDegreesStr,
              onRotationDegreesChange = { rotateDegreesStr = it },
              durationStr = rotateDurationStr,
              onDurationChange = { rotateDurationStr = it },
              blockUntilComplete = rotateBlockUntilComplete,
              onBlockUntilCompleteChange = { rotateBlockUntilComplete = it },
            )
          }
          ActionType.PASTE_TEXT -> {
            Text(
              text = "Content Source",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  haptics.tick()
                  pasteUseCustomText = false
                },
                modifier = Modifier.weight(1f).testTag("paste_source_clipboard"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              ) {
                Text(
                  if (!pasteUseCustomText) "• Clipboard Text" else "Clipboard Text",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  haptics.tick()
                  pasteUseCustomText = true
                },
                modifier = Modifier.weight(1f).testTag("paste_source_custom"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              ) {
                Text(
                  if (pasteUseCustomText) "• Custom Text" else "Custom Text",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (pasteUseCustomText) {
              OutlinedTextField(
                value = pasteCustomText,
                onValueChange = { pasteCustomText = it },
                label = { Text("Custom Text") },
                placeholder = { Text("Enter text to paste") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("paste_custom_text_input"),
              )
            }
            Surface(
              onClick = {
                haptics.tick()
                pasteClearExisting = !pasteClearExisting
              },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("paste_clear_existing_row"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Checkbox(
                  checked = pasteClearExisting,
                  onCheckedChange = {
                    haptics.tick()
                    pasteClearExisting = it
                  },
                  modifier = Modifier.testTag("paste_clear_existing_checkbox"),
                )
                Text(
                  text = "Clear existing content",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            Text(
              text = "Paste Target",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  haptics.tick()
                  pasteTargetViewId = false
                },
                modifier = Modifier.weight(1f).testTag("paste_target_focus"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              ) {
                Text(
                  if (!pasteTargetViewId) "• Current Focus" else "Current Focus",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  haptics.tick()
                  pasteTargetViewId = true
                },
                modifier = Modifier.weight(1f).testTag("paste_target_view_id"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              ) {
                Text(
                  if (pasteTargetViewId) "• View ID" else "View ID",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (pasteTargetViewId) {
              if (!isAccessibilityConnected) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.tertiaryContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "Enable PulseMacro Accessibility Service to select a View ID on your mobile screen.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    OutlinedButton(
                      onClick = {
                        haptics.click()
                        runCatching {
                          context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                          )
                        }
                      },
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text("Enable Accessibility Service")
                    }
                  }
                }
              }
              FilledTonalButton(
                enabled = isAccessibilityConnected,
                onClick = {
                  launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.VIEW_ID)
                },
                modifier = Modifier.fillMaxWidth().testTag("paste_select_view_id_button"),
              ) {
                Icon(Icons.Filled.TouchApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  if (capturedViewId.isBlank()) "Select View ID on Mobile Screen"
                  else "Re-select View ID on Screen",
                )
              }
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("paste_captured_view_id_summary"),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  if (capturedViewId.isBlank()) {
                    Text(
                      text = "No View ID selected yet",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = "Tap the button above, then tap the target input field on your mobile screen.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    Text(
                      text = capturedViewId.substringAfterLast('/'),
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                      text = capturedViewId,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
          ActionType.COPY_TEXT,
          ActionType.CUT_TEXT,
          ActionType.CLEAR_SELECTION,
          ActionType.PRESS_ENTER -> Unit
          ActionType.CLICK_NODE_BY_TEXT -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Button or Node Text") },
              placeholder = { Text("Skip, Continue, Allow") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          ActionType.INPUT_TEXT -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Text to Auto-Type") },
              singleLine = false,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          ActionType.SCROLL -> {
            Text(
              text = "Direction",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(
                "DOWN" to "Down",
                "UP" to "Up",
                "LEFT" to "Left",
                "RIGHT" to "Right",
              ).forEach { (dirKey, dirLabel) ->
                FilterChip(
                  selected = scrollDirection == dirKey,
                  onClick = {
                    scrollDirection = dirKey
                    haptics.tick()
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = resolveActionIcon(ActionType.SCROLL, "Scroll $dirLabel"),
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(dirLabel) },
                  modifier = Modifier.testTag("scroll_dir_$dirKey"),
                )
              }
            }
            Text("Distance: ${scrollDistancePct.roundToInt()}%")
            Slider(
              value = scrollDistancePct,
              onValueChange = {
                scrollDistancePct = it
                haptics.tick()
              },
              valueRange = 20f..90f,
            )
            OutlinedTextField(
              value = scrollDurationMs,
              onValueChange = { scrollDurationMs = it.filter { ch -> ch.isDigit() }.take(4) },
              label = { Text("Duration (ms)") },
              placeholder = { Text("350") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("scroll_duration_input"),
            )
          }
          ActionType.WAIT_DELAY -> {
            val ms = waitDelayMsStr.toIntOrNull()?.coerceIn(50, 30_000) ?: 1000
            Text(
              text =
                if (ms >= 1000 && ms % 1000 == 0) "Wait: ${ms / 1000}s (${ms}ms)"
                else "Wait: ${ms}ms",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(500 to "0.5s", 1000 to "1s", 2000 to "2s", 5000 to "5s", 10000 to "10s")
                .forEach { (presetMs, label) ->
                  FilterChip(
                    selected = ms == presetMs,
                    onClick = {
                      waitDelayMsStr = presetMs.toString()
                      haptics.tick()
                    },
                    label = { Text(label) },
                  )
                }
            }
            Slider(
              value = ms.coerceIn(100, 10_000).toFloat(),
              onValueChange = {
                val snapped = ((it / 100f).roundToInt() * 100).coerceIn(100, 10_000)
                waitDelayMsStr = snapped.toString()
                haptics.tick()
              },
              valueRange = 100f..10_000f,
            )
            OutlinedTextField(
              value = waitDelayMsStr,
              onValueChange = { waitDelayMsStr = it.filter { ch -> ch.isDigit() }.take(5) },
              label = { Text("Exact delay (ms)") },
              placeholder = { Text("1000") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("wait_delay_ms_input"),
            )
          }
          ActionType.WAIT_FOR_ELEMENT,
          ActionType.IF_EXISTS_CLICK -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Element Text / Label") },
              placeholder = { Text("Continue, Allow, OK...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("element_wait_text_input"),
            )
            OutlinedTextField(
              value = timeoutSecStr,
              onValueChange = { timeoutSecStr = it.filter { ch -> ch.isDigit() }.take(3) },
              label = { Text("Timeout (seconds)") },
              placeholder = { Text("8") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("element_wait_timeout_input"),
            )
          }
          ActionType.PAUSE_FOR_USER -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Prompt Message") },
              placeholder = { Text("Complete captcha/OTP, then tap Continue") },
              modifier = Modifier.fillMaxWidth().testTag("pause_user_message_input"),
            )
            OutlinedTextField(
              value = timeoutSecStr,
              onValueChange = { timeoutSecStr = it.filter { ch -> ch.isDigit() }.take(4) },
              label = { Text("Auto-timeout seconds (0 = wait forever)") },
              placeholder = { Text("0") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("pause_user_timeout_input"),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = pauseOnTimeoutMode == "STOP",
                onClick = { pauseOnTimeoutMode = "STOP" },
                label = { Text("Stop on timeout") },
              )
              FilterChip(
                selected = pauseOnTimeoutMode == "SKIP",
                onClick = { pauseOnTimeoutMode = "SKIP" },
                label = { Text("Skip on timeout") },
              )
            }
          }
          ActionType.WAIT_FOR_NETWORK -> {
            OutlinedTextField(
              value = timeoutSecStr,
              onValueChange = { timeoutSecStr = it.filter { ch -> ch.isDigit() }.take(3) },
              label = { Text("Timeout (seconds)") },
              placeholder = { Text("15") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("wait_network_timeout_input"),
            )
          }
          ActionType.WAIT_FOR_OTP -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("App/Sender Filter (optional)") },
              placeholder = { Text("Messages, bank, whatsapp...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("wait_otp_filter_input"),
            )
            OutlinedTextField(
              value = otpRegexStr,
              onValueChange = { otpRegexStr = it },
              label = { Text("OTP Regex") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("wait_otp_regex_input"),
            )
            OutlinedTextField(
              value = timeoutSecStr,
              onValueChange = { timeoutSecStr = it.filter { ch -> ch.isDigit() }.take(3) },
              label = { Text("Timeout (seconds)") },
              placeholder = { Text("45") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("wait_otp_timeout_input"),
            )
          }
          ActionType.AIRPLANE_MODE -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = airplaneOn,
                onClick = { airplaneOn = true },
                label = { Text("Turn On") },
                modifier = Modifier.testTag("airplane_mode_on_chip"),
              )
              FilterChip(
                selected = !airplaneOn,
                onClick = { airplaneOn = false },
                label = { Text("Turn Off") },
                modifier = Modifier.testTag("airplane_mode_off_chip"),
              )
            }
          }
          ActionType.HAPTIC_VIBRATE -> {
            val ms = (sliderVal * 5f).roundToInt().coerceAtLeast(30)
            Text("Vibration: ${ms}ms")
            Slider(
              value = sliderVal,
              onValueChange = {
                sliderVal = it
                haptics.tick()
              },
              valueRange = 6f..100f,
            )
          }
          ActionType.SHOW_NOTIFICATION -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Title") },
              placeholder = { Text("PulseMacro Alert") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = textB,
              onValueChange = { textB = it },
              label = { Text("Message") },
              placeholder = { Text("Automation executed successfully") },
              modifier = Modifier.fillMaxWidth(),
            )
          }
          ActionType.LAUNCH_APP,
          ActionType.CLEAR_APP_DATA,
          ActionType.FORCE_STOP_APP -> {
            val installedApps =
              remember(context) {
                val pm = context.packageManager
                val intent =
                  Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
                pm.queryIntentActivities(intent, 0)
                  .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    pkg to label
                  }
                  .distinctBy { it.first }
                  .sortedBy { it.second.lowercase() }
              }
            val filteredApps =
              remember(installedApps, appSearchQuery) {
                val q = appSearchQuery.trim()
                if (q.isEmpty()) installedApps
                else
                  installedApps.filter { (pkg, label) ->
                    label.contains(q, ignoreCase = true) || pkg.contains(q, ignoreCase = true)
                  }
              }
            OutlinedTextField(
              value = appSearchQuery,
              onValueChange = { appSearchQuery = it },
              label = { Text("Search installed apps") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("open_app_search_input"),
            )
            if (filteredApps.isNotEmpty()) {
              Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                filteredApps.take(40).forEach { (pkg, label) ->
                  val isSelected = textA == pkg
                  Surface(
                    onClick = {
                      textA = pkg
                      appLabel = label
                      haptics.tick()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (isSelected) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color =
                          if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                          else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = pkg,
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
            OutlinedTextField(
              value = textA,
              onValueChange = {
                textA = it
                appLabel = ""
              },
              label = { Text("Package Name") },
              placeholder = { Text("com.android.settings") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("open_app_package_input"),
            )
          }
          ActionType.HTTP_WEBHOOK -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("HTTPS Endpoint URL") },
              placeholder = { Text("https://httpbin.org/uuid") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          ActionType.RUN_CUSTOM_SCRIPT -> {
            availableScripts.forEach { script ->
              OutlinedButton(
                onClick = {
                  selectedScript = script
                  textA = script.code
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  if (selectedScript?.id == script.id) "✓ ${script.name}" else script.name,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("PulseScript Code") },
              minLines = 3,
              maxLines = 5,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          ActionType.GLOBAL_BACK, ActionType.GLOBAL_HOME, ActionType.OPEN_QUICK_SETTINGS -> Unit
          else -> {
            if (type in EXTENDED_ACTION_TYPES) {
              ExtendedActionConfigFields(
                type = type,
                state = extState,
                existingMacros = existingMacros,
                defaultProfiles = defaultProfiles,
                dataTables = dataTables,
                onPickOnScreen = {
                  launchScreenPicker(PulseAccessibilityService.ScreenCaptureMode.TEXT_CONTENT)
                },
              )
            }
          }
        }
        val supportsVariables =
          type in setOf(
            ActionType.INPUT_TEXT,
            ActionType.PASTE_TEXT,
            ActionType.SHOW_NOTIFICATION,
            ActionType.HTTP_WEBHOOK,
            ActionType.SET_VARIABLE,
            ActionType.SET_CLIPBOARD,
            ActionType.OPEN_URL_INTENT,
            ActionType.HTTP_REQUEST,
            ActionType.FILE_OPERATION,
            ActionType.SHARE_OR_SEND,
            ActionType.IF_CONDITION,
            ActionType.SCROLL_UNTIL_FOUND,
            ActionType.WAIT_ELEMENT_GONE,
            ActionType.READ_AND_FILL_MY_DATA,
          )
        if (supportsVariables && availableVariables.isNotEmpty()) {
          Text(
            text = "Insert Variable",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            availableVariables.take(12).forEach { vName ->
              val token = "{{$vName}}"
              FilterChip(
                selected = false,
                onClick = {
                  haptics.tick()
                  when (type) {
                    ActionType.INPUT_TEXT, ActionType.HTTP_WEBHOOK, ActionType.SHOW_NOTIFICATION ->
                      textA += token
                    ActionType.PASTE_TEXT -> {
                      pasteUseCustomText = true
                      pasteCustomText += token
                    }
                    ActionType.SET_CLIPBOARD -> extState.clipText += token
                    ActionType.OPEN_URL_INTENT -> extState.uri += token
                    ActionType.HTTP_REQUEST -> extState.httpBody += token
                    ActionType.FILE_OPERATION -> extState.fileContent += token
                    ActionType.SHARE_OR_SEND -> extState.shareBody += token
                    ActionType.SET_VARIABLE, ActionType.IF_CONDITION -> extState.opA += token
                    ActionType.SCROLL_UNTIL_FOUND, ActionType.WAIT_ELEMENT_GONE -> extState.targetText += token
                    ActionType.READ_AND_FILL_MY_DATA -> extState.myDataPlaceholder += token
                    else -> Unit
                  }
                },
                label = { Text(token, style = CodeTextStyle) },
                modifier = Modifier.testTag("insert_var_chip_$vName"),
              )
            }
          }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable {
                haptics.click()
                showOnFailOptions = !showOnFailOptions
              }
              .padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "On Fail & Timeout",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = if (showOnFailOptions) "Hide" else onFailPolicy,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AnimatedVisibility(visible = showOnFailOptions) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf("SKIP" to "Skip", "STOP" to "Stop", "RETRY" to "Retry", "JUMP" to "Jump").forEach { (key, label) ->
                FilterChip(
                  selected = onFailPolicy == key,
                  onClick = { onFailPolicy = key },
                  label = { Text(label) },
                )
              }
            }
            if (onFailPolicy == "RETRY") {
              OutlinedTextField(
                value = onFailRetryCountStr,
                onValueChange = { onFailRetryCountStr = it.filter(Char::isDigit) },
                label = { Text("Retry attempts (1-5)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("action_onfail_retry"),
              )
            }
            if (onFailPolicy == "JUMP") {
              OutlinedTextField(
                value = onFailJumpStepStr,
                onValueChange = { onFailJumpStepStr = it.filter(Char::isDigit) },
                label = { Text("Jump to step # (starts at 1)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("action_onfail_jump"),
              )
            }
            OutlinedTextField(
              value = stepTimeoutSecStr,
              onValueChange = { stepTimeoutSecStr = it.filter(Char::isDigit) },
              label = { Text("Step timeout seconds (optional)") },
              placeholder = { Text("Default") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("action_step_timeout"),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = isInputValid,
        onClick = {
          val id = editingAction?.id ?: UUID.randomUUID().toString()
          val action =
            when (type) {
              ActionType.SET_BRIGHTNESS -> {
                val pct = sliderVal.roundToInt()
                MacroAction(id, type, "Brightness $pct%", "Level: $pct%", mapOf("percent" to "$pct"))
              }
              ActionType.SET_VOLUME -> {
                val pct = sliderVal.roundToInt()
                val stream = textA.ifBlank { "MEDIA" }.uppercase()
                MacroAction(
                  id,
                  type,
                  "$stream Vol $pct%",
                  "Stream: $stream",
                  mapOf("stream" to stream, "percent" to "$pct"),
                )
              }
              ActionType.SET_AUTO_ROTATE ->
                MacroAction(
                  id,
                  type,
                  "Auto-Rotate ${if (boolOption) "ON" else "OFF"}",
                  "Enabled: $boolOption",
                  mapOf("enabled" to boolOption.toString()),
                )
              ActionType.SET_DND_MODE ->
                MacroAction(
                  id,
                  type,
                  "DND ${if (boolOption) "ON" else "OFF"}",
                  "Enabled: $boolOption",
                  mapOf("enabled" to boolOption.toString()),
                )
              ActionType.TOGGLE_FLASHLIGHT -> {
                val mode = if (boolOption) "TOGGLE" else "OFF"
                MacroAction(id, type, "Flashlight $mode", "Mode: $mode", mapOf("mode" to mode))
              }
              ActionType.SCREEN_TAP,
              ActionType.LONG_PRESS,
              ActionType.CONTEXT_CLICK -> {
                val isLong = type == ActionType.LONG_PRESS
                val prefix =
                  when (type) {
                    ActionType.LONG_PRESS -> "Long Click"
                    ActionType.CONTEXT_CLICK -> "Context Click"
                    else -> "Click"
                  }
                val durMs =
                  if (isLong) (holdDurationStr.toLongOrNull() ?: 750L).coerceIn(450L, 4000L)
                  else 60L
                val holdSuffix = if (isLong) " • ${durMs}ms" else ""
                when (clickMode) {
                  ClickTargetMode.CURRENT_FOCUS ->
                    MacroAction(
                      id,
                      type,
                      "$prefix • Current Focus",
                      "$prefix focused element$holdSuffix",
                      mapOf("clickMode" to "CURRENT_FOCUS", "durationMs" to durMs.toString()),
                    )
                  ClickTargetMode.TEXT_CONTENT ->
                    MacroAction(
                      id,
                      type,
                      "$prefix '${textA.trim()}'",
                      "Match text content$holdSuffix",
                      mapOf(
                        "clickMode" to "TEXT_CONTENT",
                        "targetText" to textA.trim(),
                        "durationMs" to durMs.toString(),
                      ),
                    )
                  ClickTargetMode.XY_LOCATION ->
                    MacroAction(
                      id,
                      type,
                      "$prefix ($xStr, $yStr)",
                      "X: $xStr, Y: $yStr • ${durMs}ms",
                      mapOf(
                        "clickMode" to "XY_LOCATION",
                        "x" to xStr,
                        "y" to yStr,
                        "durationMs" to durMs.toString(),
                      ),
                    )
                  ClickTargetMode.IDENTIFY_IN_APP -> {
                    val pkg = appPackage.trim()
                    val displayApp = appLabel.ifBlank { pkg.substringAfterLast('.') }
                    val detail =
                      when {
                        capturedViewId.isNotBlank() -> "ID: ${capturedViewId.substringAfterLast('/')}"
                        capturedElementText.isNotBlank() -> "Element: $capturedElementText"
                        else -> "Focused element"
                      }
                    MacroAction(
                      id,
                      type,
                      "$prefix in $displayApp",
                      "$pkg • $detail$holdSuffix",
                      mapOf(
                        "clickMode" to "IDENTIFY_IN_APP",
                        "appPackage" to pkg,
                        "targetText" to capturedElementText.trim(),
                        "viewId" to capturedViewId.trim(),
                        "durationMs" to durMs.toString(),
                      ),
                    )
                  }
                  ClickTargetMode.VIEW_ID -> {
                    val vid = capturedViewId.trim()
                    MacroAction(
                      id,
                      type,
                      "$prefix ID '${vid.substringAfterLast('/')}'",
                      "$vid$holdSuffix",
                      mapOf(
                        "clickMode" to "VIEW_ID",
                        "viewId" to vid,
                        "durationMs" to durMs.toString(),
                      ),
                    )
                  }
                }
              }
              ActionType.COPY_TEXT ->
                MacroAction(id, type, "Copy", "Copy selected text")
              ActionType.CUT_TEXT ->
                MacroAction(id, type, "Cut", "Cut selected text")
              ActionType.PASTE_TEXT -> {
                val srcLabel = if (pasteUseCustomText) "Custom Text" else "Clipboard"
                val targetLabel =
                  if (pasteTargetViewId) "ID '${capturedViewId.substringAfterLast('/')}'"
                  else "Current Focus"
                val clearNote = if (pasteClearExisting) " • Clear first" else ""
                MacroAction(
                  id,
                  type,
                  "Paste $srcLabel • $targetLabel",
                  "${if (pasteUseCustomText) pasteCustomText.trim().take(24) else "Clipboard text"}$clearNote",
                  mapOf(
                    "pasteSource" to if (pasteUseCustomText) "CUSTOM_TEXT" else "CLIPBOARD",
                    "customText" to pasteCustomText,
                    "clearExisting" to pasteClearExisting.toString(),
                    "pasteTarget" to if (pasteTargetViewId) "VIEW_ID" else "CURRENT_FOCUS",
                    "viewId" to capturedViewId.trim(),
                  ),
                )
              }
              ActionType.CLEAR_SELECTION ->
                MacroAction(id, type, "Clear Selection", "Clear active text selection")
              ActionType.PRESS_ENTER ->
                MacroAction(id, type, "Press Enter", "Send Enter / IME submit")
              ActionType.SCREEN_SWIPE -> {
                val durMs = (textB.toLongOrNull() ?: 320L).coerceIn(40L, 4000L)
                val unitLabel = if (gestureUsePercentage) "%" else "px"
                val fingerLabel = if (gestureTwoFinger) "2-Finger" else "1-Finger"
                val blockNote = if (gestureBlockUntilComplete) " • Wait" else " • Async"
                MacroAction(
                  id,
                  type,
                  "$fingerLabel Gesture ($xStr$unitLabel,$yStr$unitLabel) → ($endXStr$unitLabel,$endYStr$unitLabel)",
                  "Duration: ${durMs}ms$blockNote",
                  mapOf(
                    "coordUnit" to if (gestureUsePercentage) "PERCENTAGE" else "PIXELS",
                    "fingers" to if (gestureTwoFinger) "TWO_FINGER" else "ONE_FINGER",
                    "showTouchLocation" to gestureShowTouchLocation.toString(),
                    "blockUntilComplete" to gestureBlockUntilComplete.toString(),
                    "startX" to xStr,
                    "startY" to yStr,
                    "endX" to endXStr,
                    "endY" to endYStr,
                    "durationMs" to durMs.toString(),
                  ),
                )
              }
              ActionType.GESTURE_SEQUENCE -> {
                val unitLabel = if (seqUsePercentage) "%" else "px"
                val durMs = (seqDurationStr.toLongOrNull() ?: 320L).coerceIn(40L, 4000L)
                val swipesEncoded =
                  seqSwipes.joinToString(";") { pt ->
                    "${pt.x.ifBlank { "0" }.trim()},${pt.y.ifBlank { "0" }.trim()}"
                  }
                val blockNote = if (seqBlockUntilComplete) "Blocking" else "Non-blocking"
                val swipeCount = seqSwipes.size
                MacroAction(
                  id,
                  type,
                  "Gesture Sequence ($swipeCount swipe${if (swipeCount == 1) "" else "s"})",
                  "Start (${seqStartX.ifBlank { "0" }}$unitLabel, ${seqStartY.ifBlank { "0" }}$unitLabel) · ${durMs}ms · $blockNote",
                  mapOf(
                    "coordUnit" to if (seqUsePercentage) "PERCENTAGE" else "PIXELS",
                    "showTouchLocation" to seqShowTouchLocation.toString(),
                    "showTouchOverlay" to seqShowTouchOverlay.toString(),
                    "blockUntilComplete" to seqBlockUntilComplete.toString(),
                    "startX" to seqStartX.ifBlank { "0" }.trim(),
                    "startY" to seqStartY.ifBlank { "0" }.trim(),
                    "swipes" to swipesEncoded,
                    "durationMs" to durMs.toString(),
                  ),
                )
              }
              ActionType.PINCH_ZOOM -> {
                val unitLabel = if (pinchUsePercentage) "%" else "px"
                val zoomAmt =
                  (pinchZoomAmountPercent.toFloatOrNull() ?: 50f).roundToInt().coerceIn(5, 100)
                val durMs = (pinchDurationStr.toLongOrNull() ?: 420L).coerceIn(80L, 4000L)
                val modeLabel = if (pinchZoomIn) "Zoom In" else "Zoom Out"
                val blockNote = if (pinchBlockUntilComplete) "Blocking" else "Non-blocking"
                val p1x = pinchPoint1X.ifBlank { "0" }.trim()
                val p1y = pinchPoint1Y.ifBlank { "0" }.trim()
                val p2x = pinchPoint2X.ifBlank { "0" }.trim()
                val p2y = pinchPoint2Y.ifBlank { "0" }.trim()
                MacroAction(
                  id,
                  type,
                  "Pinch $modeLabel ($zoomAmt%)",
                  "P1 ($p1x$unitLabel, $p1y$unitLabel) · P2 ($p2x$unitLabel, $p2y$unitLabel) · ${durMs}ms · $blockNote",
                  mapOf(
                    "coordUnit" to if (pinchUsePercentage) "PERCENTAGE" else "PIXELS",
                    "showTouchLocation" to pinchShowTouchLocation.toString(),
                    "showTouchOverlay" to pinchShowTouchOverlay.toString(),
                    "point1X" to p1x,
                    "point1Y" to p1y,
                    "point2X" to p2x,
                    "point2Y" to p2y,
                    "mode" to if (pinchZoomIn) "IN" else "OUT",
                    "zoomAmountPercent" to zoomAmt.toString(),
                    "durationMs" to durMs.toString(),
                    "blockUntilComplete" to pinchBlockUntilComplete.toString(),
                  ),
                )
              }
              ActionType.TWO_FINGER_ROTATE -> {
                val unitLabel = if (rotateUsePercentage) "%" else "px"
                val deg = (rotateDegreesStr.toFloatOrNull() ?: 90f).roundToInt().coerceIn(-360, 360)
                val durMs = (rotateDurationStr.toLongOrNull() ?: 520L).coerceIn(120L, 4000L)
                val blockNote = if (rotateBlockUntilComplete) "Blocking" else "Non-blocking"
                val p1x = rotatePoint1X.ifBlank { "0" }.trim()
                val p1y = rotatePoint1Y.ifBlank { "0" }.trim()
                val p2x = rotatePoint2X.ifBlank { "0" }.trim()
                val p2y = rotatePoint2Y.ifBlank { "0" }.trim()
                val dirLabel = if (deg >= 0) "CW" else "CCW"
                MacroAction(
                  id,
                  type,
                  "Rotate ${deg}° ($dirLabel)",
                  "P1 ($p1x$unitLabel, $p1y$unitLabel) · P2 ($p2x$unitLabel, $p2y$unitLabel) · ${durMs}ms · $blockNote",
                  mapOf(
                    "coordUnit" to if (rotateUsePercentage) "PERCENTAGE" else "PIXELS",
                    "showTouchLocation" to rotateShowTouchLocation.toString(),
                    "showTouchOverlay" to rotateShowTouchOverlay.toString(),
                    "point1X" to p1x,
                    "point1Y" to p1y,
                    "point2X" to p2x,
                    "point2Y" to p2y,
                    "rotationDegrees" to deg.toString(),
                    "direction" to dirLabel,
                    "durationMs" to durMs.toString(),
                    "blockUntilComplete" to rotateBlockUntilComplete.toString(),
                  ),
                )
              }
              ActionType.CLICK_NODE_BY_TEXT ->
                MacroAction(
                  id,
                  type,
                  "Click '$textA'",
                  "Node text match",
                  mapOf("targetText" to textA),
                )
              ActionType.INPUT_TEXT ->
                MacroAction(id, type, "Auto-Type Text", textA.take(28), mapOf("text" to textA))
              ActionType.SCROLL -> {
                val dirLabel =
                  when (scrollDirection) {
                    "UP" -> "Up"
                    "LEFT" -> "Left"
                    "RIGHT" -> "Right"
                    else -> "Down"
                  }
                val dist = scrollDistancePct.roundToInt().coerceIn(20, 90)
                val dur = (scrollDurationMs.toLongOrNull() ?: 350L).coerceIn(100L, 3000L)
                MacroAction(
                  id,
                  type,
                  "Scroll $dirLabel",
                  "Distance ${dist}% • ${dur}ms",
                  mapOf(
                    "direction" to scrollDirection,
                    "distancePercent" to "$dist",
                    "durationMs" to "$dur",
                  ),
                )
              }
              ActionType.WAIT_DELAY -> {
                val ms = (waitDelayMsStr.toIntOrNull() ?: 1000).coerceIn(50, 30_000)
                val pretty =
                  if (ms >= 1000 && ms % 1000 == 0) "${ms / 1000}s" else "${ms}ms"
                MacroAction(id, type, "Wait $pretty", "Delay: ${ms}ms", mapOf("delayMs" to "$ms"))
              }
              ActionType.WAIT_FOR_ELEMENT -> {
                val target = textA.trim()
                val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 8L).coerceIn(1L, 120L)) * 1000L
                MacroAction(
                  id,
                  type,
                  "Wait for '$target'",
                  "Timeout ${timeoutMs / 1000}s",
                  mapOf(
                    "targetText" to target,
                    "waitText" to target,
                    "timeoutMs" to timeoutMs.toString(),
                    "recordedStepKind" to "WAIT_FOR_ELEMENT",
                  ),
                )
              }
              ActionType.IF_EXISTS_CLICK -> {
                val target = textA.trim()
                val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 8L).coerceIn(1L, 60L)) * 1000L
                MacroAction(
                  id,
                  type,
                  "If exists, click '$target'",
                  "Optional • timeout ${timeoutMs / 1000}s",
                  mapOf(
                    "targetText" to target,
                    "waitText" to target,
                    "timeoutMs" to timeoutMs.toString(),
                    "recordedStepKind" to "IF_EXISTS_CLICK",
                  ),
                )
              }
              ActionType.PAUSE_FOR_USER -> {
                val msg = textA.trim().ifBlank { "Complete captcha/OTP, then tap Continue" }
                val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 0L).coerceIn(0L, 600L)) * 1000L
                MacroAction(
                  id,
                  type,
                  "Pause for User",
                  msg,
                  mapOf(
                    "pauseMessage" to msg,
                    "message" to msg,
                    "pauseTimeoutMs" to timeoutMs.toString(),
                    "pauseOnTimeout" to pauseOnTimeoutMode,
                    "recordedStepKind" to "PAUSE_FOR_USER",
                  ),
                )
              }
              ActionType.WAIT_FOR_NETWORK -> {
                val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 15L).coerceIn(1L, 120L)) * 1000L
                MacroAction(
                  id,
                  type,
                  "Wait for Network",
                  "Timeout ${timeoutMs / 1000}s",
                  mapOf(
                    "timeoutMs" to timeoutMs.toString(),
                    "recordedStepKind" to "WAIT_FOR_NETWORK",
                  ),
                )
              }
              ActionType.WAIT_FOR_OTP -> {
                val filter = textA.trim()
                val regex = otpRegexStr.trim().ifBlank { com.example.engine.OtpExtractor.DEFAULT_OTP_REGEX }
                val timeoutMs = ((timeoutSecStr.toLongOrNull() ?: 45L).coerceIn(5L, 300L)) * 1000L
                MacroAction(
                  id,
                  type,
                  if (filter.isBlank()) "Wait for OTP" else "Wait for OTP ($filter)",
                  "Timeout ${timeoutMs / 1000}s • secret",
                  mapOf(
                    "otpPackageFilter" to filter,
                    "otpRegex" to regex,
                    "timeoutMs" to timeoutMs.toString(),
                    "isSecret" to "true",
                    "recordedStepKind" to "WAIT_FOR_OTP",
                  ),
                )
              }
              ActionType.AIRPLANE_MODE -> {
                val stateLabel = if (airplaneOn) "On" else "Off"
                MacroAction(
                  id,
                  type,
                  "Airplane Mode $stateLabel",
                  "Toggle via Shizuku or Quick Settings",
                  mapOf(
                    "airplaneModeEnabled" to airplaneOn.toString(),
                    "recordedStepKind" to "AIRPLANE_MODE",
                  ),
                )
              }
              ActionType.HAPTIC_VIBRATE -> {
                val ms = (sliderVal * 5f).roundToInt().coerceAtLeast(30)
                MacroAction(id, type, "Vibrate ${ms}ms", "Pulse: ${ms}ms", mapOf("durationMs" to "$ms"))
              }
              ActionType.SHOW_NOTIFICATION ->
                MacroAction(
                  id,
                  type,
                  "Notify: ${textA.ifBlank { "PulseMacro Alert" }}",
                  textB.ifBlank { "Automation completed" },
                  mapOf(
                    "title" to textA.ifBlank { "PulseMacro Alert" },
                    "body" to textB.ifBlank { "Automation completed" },
                  ),
                )
              ActionType.LAUNCH_APP -> {
                val pkg = textA.trim()
                val display = appLabel.ifBlank { pkg.ifBlank { "App" } }
                MacroAction(
                  id,
                  type,
                  "Open $display",
                  pkg,
                  mapOf("packageName" to pkg, "appName" to display),
                )
              }
              ActionType.CLEAR_APP_DATA -> {
                val pkg = textA.trim()
                val display = appLabel.ifBlank { pkg.ifBlank { "App" } }
                MacroAction(
                  id,
                  type,
                  "Clear Data: $display",
                  pkg,
                  mapOf(
                    "packageName" to pkg,
                    "clearAppDataPackage" to pkg,
                    "appName" to display,
                    "recordedStepKind" to "CLEAR_APP_DATA",
                  ),
                )
              }
              ActionType.HTTP_WEBHOOK ->
                MacroAction(
                  id,
                  type,
                  "HTTP GET",
                  textA.ifBlank { "https://httpbin.org/uuid" },
                  mapOf("url" to textA.ifBlank { "https://httpbin.org/uuid" }),
                )
              ActionType.RUN_CUSTOM_SCRIPT -> {
                val code = textA.trim()
                val sName = selectedScript?.name ?: "Inline Script"
                MacroAction(
                  id,
                  type,
                  "Script: $sName",
                  "${code.lines().size} lines",
                  mapOf("scriptName" to sName, "code" to code),
                )
              }
              ActionType.FORCE_STOP_APP -> {
                val pkg = textA.trim()
                val display = appLabel.ifBlank { pkg.ifBlank { "App" } }
                MacroAction(
                  id,
                  type,
                  "Force Stop: $display",
                  pkg,
                  mapOf("packageName" to pkg, "appName" to display),
                )
              }
              ActionType.GLOBAL_BACK -> MacroAction(id, type, "Press Back", "System Back")
              ActionType.GLOBAL_HOME -> MacroAction(id, type, "Press Home", "System Home")
              ActionType.OPEN_QUICK_SETTINGS ->
                MacroAction(id, type, "Quick Settings", "Expand shade")
              else ->
                if (type in EXTENDED_ACTION_TYPES) {
                  buildExtendedMacroAction(id, type, extState)
                } else {
                  MacroAction(id, type, type.title, type.subtitle)
                }
            }
          val mergedParams = action.params.toMutableMap()
          if (onFailPolicy != "SKIP") {
            mergedParams["onFail"] = onFailPolicy
          } else {
            mergedParams.remove("onFail")
          }
          if (onFailPolicy == "RETRY") {
            mergedParams["onFailRetryCount"] =
              (onFailRetryCountStr.toIntOrNull() ?: 2).coerceIn(1, 5).toString()
          } else {
            mergedParams.remove("onFailRetryCount")
          }
          if (onFailPolicy == "JUMP") {
            mergedParams["onFailJumpStep"] =
              (onFailJumpStepStr.toIntOrNull() ?: 1).coerceAtLeast(1).toString()
          } else {
            mergedParams.remove("onFailJumpStep")
          }
          val timeoutSec = stepTimeoutSecStr.toLongOrNull()
          if (timeoutSec != null && timeoutSec > 0L) {
            mergedParams["stepTimeoutMs"] = (timeoutSec.coerceIn(1L, 180L) * 1000L).toString()
          } else {
            mergedParams.remove("stepTimeoutMs")
          }
          onConfirm(
            action.copy(
              isEnabled = editingAction?.isEnabled ?: action.isEnabled,
              params = mergedParams,
            )
          )
        }
      ) {
        Text(if (editingAction != null) "Save Changes" else "Add Action")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ConstraintConfigDialog(
  type: ConstraintType,
  editingConstraint: MacroConstraint? = null,
  onDismiss: () -> Unit,
  onConfirm: (MacroConstraint) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val initParams = editingConstraint?.params.orEmpty()
  var minBattery by remember(type, editingConstraint?.id) {
    mutableFloatStateOf((initParams["minPercent"]?.toFloatOrNull() ?: 20f).coerceIn(5f, 90f))
  }
  var startHour by remember(type, editingConstraint?.id) {
    mutableFloatStateOf((initParams["startHour"]?.toFloatOrNull() ?: 22f).coerceIn(0f, 23f))
  }
  var endHour by remember(type, editingConstraint?.id) {
    mutableFloatStateOf((initParams["endHour"]?.toFloatOrNull() ?: 7f).coerceIn(0f, 23f))
  }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Constraint",
    subtitle = type.subtitle,
    icon = Icons.Filled.Shield,
    title = { Text(if (editingConstraint != null) "Edit ${type.title}" else type.title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        when (type) {
          ConstraintType.BATTERY_ABOVE -> {
            Text("Minimum battery: ${minBattery.roundToInt()}%")
            Slider(
              value = minBattery,
              onValueChange = {
                minBattery = it
                haptics.tick()
              },
              valueRange = 5f..90f,
            )
          }
          ConstraintType.TIME_WINDOW -> {
            Text("Start Hour: ${startHour.roundToInt()}:00")
            Slider(
              value = startHour,
              onValueChange = {
                startHour = it
                haptics.tick()
              },
              valueRange = 0f..23f,
            )
            Text("End Hour: ${endHour.roundToInt()}:00")
            Slider(
              value = endHour,
              onValueChange = {
                endHour = it
                haptics.tick()
              },
              valueRange = 0f..23f,
            )
          }
          else -> Unit
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val id = UUID.randomUUID().toString()
          val con =
            when (type) {
              ConstraintType.BATTERY_ABOVE -> {
                val min = minBattery.roundToInt()
                MacroConstraint(
                  id,
                  type,
                  "Battery > $min%",
                  "Minimum: $min%",
                  mapOf("minPercent" to "$min"),
                )
              }
              ConstraintType.TIME_WINDOW -> {
                val s = startHour.roundToInt()
                val e = endHour.roundToInt()
                MacroConstraint(
                  id,
                  type,
                  "$s:00 – $e:00",
                  "Active hours",
                  mapOf("startHour" to "$s", "endHour" to "$e"),
                )
              }
              else -> MacroConstraint(id, type, type.title, type.subtitle)
            }
          onConfirm(
            con.copy(
              id = editingConstraint?.id ?: con.id,
              isEnabled = editingConstraint?.isEnabled ?: con.isEnabled,
            )
          )
        }
      ) {
        Text(if (editingConstraint != null) "Save Changes" else "Add Constraint")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
