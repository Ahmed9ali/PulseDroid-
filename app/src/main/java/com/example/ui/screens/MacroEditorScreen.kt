package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.preferences.ActionBlockItem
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
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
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
  var pendingActionConfig by remember { mutableStateOf<ActionType?>(null) }
  var pendingConstraintConfig by remember { mutableStateOf<ConstraintType?>(null) }
  var selectedSubordinate by remember { mutableStateOf<SelectedSubordinateBlock?>(null) }
  var copiedBlock by remember { mutableStateOf<CopiedSubordinateBlock?>(null) }
  var helpDialogInfo by remember { mutableStateOf<BlockHelpInfo?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()

  var showDescriptionBar by rememberSaveable { mutableStateOf(false) }
  var isSearchActive by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showCategoryDialog by rememberSaveable { mutableStateOf(false) }

  val commitSaveMacro = {
    haptics.confirm()
    val finalName = name.trim().ifBlank { "Custom Automation" }
    val finalDesc =
      description.trim().ifBlank {
        "${triggers.size} trigger(s) → ${actions.size} action(s)"
      }
    val result =
      (initialMacro ?: Macro(name = finalName, description = finalDesc)).copy(
        name = finalName,
        description = finalDesc,
        category = category,
        triggers = triggers.toList(),
        actions = actions.toList(),
        constraints = constraints.toList(),
        localVariables = localVariables.toList(),
      )
    onSaveMacro(result)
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
    AlertDialog(
      onDismissRequest = { helpDialogInfo = null },
      title = { Text("${info.sectionLabel} Help") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = info.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          )
          Text(
            text = info.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = info.details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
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
    AlertDialog(
      onDismissRequest = { showCategoryDialog = false },
      title = { Text("Macro Category") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Choose how this macro is grouped in your library.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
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
      onDismiss = { pendingTriggerConfig = null },
      onConfirm = { trig ->
        haptics.confirm()
        triggers += trig
        pendingTriggerConfig = null
        activePickerSection = null
      },
    )
  }

  pendingActionConfig?.let { type ->
    ActionConfigDialog(
      type = type,
      availableScripts = availableScripts,
      onOpenGestureStudio = {
        pendingActionConfig = null
        activePickerSection = null
        onOpenGestureStudioForAction(type)
      },
      onDismiss = { pendingActionConfig = null },
      onConfirm = { act ->
        haptics.confirm()
        actions += act
        pendingActionConfig = null
        activePickerSection = null
      },
    )
  }

  pendingConstraintConfig?.let { type ->
    ConstraintConfigDialog(
      type = type,
      onDismiss = { pendingConstraintConfig = null },
      onConfirm = { con ->
        haptics.confirm()
        constraints += con
        pendingConstraintConfig = null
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
  onDelete: () -> Unit,
  onCut: () -> Unit,
  onCopy: () -> Unit,
  onToggleEnabled: () -> Unit,
  onHelp: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("subordinate_options_dialog"),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = sectionLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SubordinateDialogOptionRow(
          label = "Delete",
          icon = Icons.Filled.DeleteOutline,
          tint = MaterialTheme.colorScheme.error,
          onClick = onDelete,
          modifier = Modifier.testTag("block_dialog_delete"),
        )
        SubordinateDialogOptionRow(
          label = "Cut",
          icon = Icons.Filled.ContentCut,
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onCut,
          modifier = Modifier.testTag("block_dialog_cut"),
        )
        SubordinateDialogOptionRow(
          label = "Copy",
          icon = Icons.Filled.ContentCopy,
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onCopy,
          modifier = Modifier.testTag("block_dialog_copy"),
        )
        SubordinateDialogOptionRow(
          label = if (isCurrentlyEnabled) "Disable" else "Enable",
          icon =
            if (isCurrentlyEnabled) Icons.Filled.Block
            else Icons.Filled.CheckCircleOutline,
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onToggleEnabled,
          modifier = Modifier.testTag("block_dialog_disable"),
        )
        SubordinateDialogOptionRow(
          label = "Help",
          icon = Icons.AutoMirrored.Filled.HelpOutline,
          tint = MaterialTheme.colorScheme.primary,
          onClick = onHelp,
          modifier = Modifier.testTag("block_dialog_help"),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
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
    shape = RoundedCornerShape(15.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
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
              "Schedule triggers automatically run this macro every configured number of minutes while the automation engine is active."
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
  onDismiss: () -> Unit,
  onConfirm: (MacroTrigger) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  var sliderValue by remember { mutableFloatStateOf(20f) }
  var boolOption by remember { mutableStateOf(true) }
  var textInput by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(type.title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(type.subtitle, style = MaterialTheme.typography.bodyMedium)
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
            val mins = sliderValue.roundToInt().coerceAtLeast(1)
            Text("Run every $mins minute(s)")
            Slider(
              value = sliderValue.coerceIn(1f, 120f),
              onValueChange = {
                sliderValue = it
                haptics.tick()
              },
              valueRange = 1f..120f,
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
                val mins = sliderValue.roundToInt().coerceAtLeast(1)
                MacroTrigger(
                  id,
                  type,
                  "Every $mins min",
                  "Interval: $mins minutes",
                  mapOf("intervalMinutes" to mins.toString()),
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
          onConfirm(trigger)
        }
      ) {
        Text("Add Trigger")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ActionConfigDialog(
  type: ActionType,
  availableScripts: List<CustomScript>,
  onOpenGestureStudio: () -> Unit,
  onDismiss: () -> Unit,
  onConfirm: (MacroAction) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  var sliderVal by remember { mutableFloatStateOf(65f) }
  var boolOption by remember { mutableStateOf(true) }
  var selectedScript by remember { mutableStateOf(availableScripts.firstOrNull()) }
  var textA by remember(type) {
    mutableStateOf(
      when (type) {
        ActionType.SET_VOLUME -> "MEDIA"
        ActionType.RUN_CUSTOM_SCRIPT -> availableScripts.firstOrNull()?.code.orEmpty()
        else -> ""
      }
    )
  }
  var textB by remember(type) { mutableStateOf("") }
  var xStr by remember(type) { mutableStateOf("540") }
  var yStr by remember(type) { mutableStateOf("1150") }
  var endXStr by remember(type) { mutableStateOf("540") }
  var endYStr by remember(type) { mutableStateOf("550") }

  val isInputValid =
    when (type) {
      ActionType.CLICK_NODE_BY_TEXT,
      ActionType.INPUT_TEXT,
      ActionType.LAUNCH_APP,
      ActionType.RUN_CUSTOM_SCRIPT -> textA.isNotBlank()
      else -> true
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(type.title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(type.subtitle, style = MaterialTheme.typography.bodySmall)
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
          ActionType.SCREEN_TAP, ActionType.LONG_PRESS -> {
            FilledTonalButton(onClick = onOpenGestureStudio, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Filled.TouchApp, contentDescription = null)
              Spacer(Modifier.width(8.dp))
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
          ActionType.SCREEN_SWIPE -> {
            FilledTonalButton(onClick = onOpenGestureStudio, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Filled.TouchApp, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Draw Swipe Path Visually")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = xStr,
                onValueChange = { xStr = it },
                label = { Text("Start X") },
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = yStr,
                onValueChange = { yStr = it },
                label = { Text("Start Y") },
                modifier = Modifier.weight(1f),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = endXStr,
                onValueChange = { endXStr = it },
                label = { Text("End X") },
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = endYStr,
                onValueChange = { endYStr = it },
                label = { Text("End Y") },
                modifier = Modifier.weight(1f),
              )
            }
          }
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
          ActionType.WAIT_DELAY -> {
            val ms = (sliderVal * 30f).roundToInt().coerceAtLeast(100)
            Text("Delay: ${ms}ms")
            Slider(
              value = sliderVal,
              onValueChange = {
                sliderVal = it
                haptics.tick()
              },
              valueRange = 5f..100f,
            )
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
          ActionType.LAUNCH_APP -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Package Name") },
              placeholder = { Text("com.android.settings") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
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
        }
      }
    },
    confirmButton = {
      Button(
        enabled = isInputValid,
        onClick = {
          val id = UUID.randomUUID().toString()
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
              ActionType.SCREEN_TAP ->
                MacroAction(
                  id,
                  type,
                  "Tap ($xStr, $yStr)",
                  "X: $xStr, Y: $yStr • 60ms",
                  mapOf("x" to xStr, "y" to yStr, "durationMs" to "60"),
                )
              ActionType.LONG_PRESS ->
                MacroAction(
                  id,
                  type,
                  "Long Press ($xStr, $yStr)",
                  "Hold: 750ms",
                  mapOf("x" to xStr, "y" to yStr, "durationMs" to "750"),
                )
              ActionType.SCREEN_SWIPE ->
                MacroAction(
                  id,
                  type,
                  "Swipe ($xStr,$yStr) → ($endXStr,$endYStr)",
                  "Duration: 320ms",
                  mapOf(
                    "startX" to xStr,
                    "startY" to yStr,
                    "endX" to endXStr,
                    "endY" to endYStr,
                    "durationMs" to "320",
                  ),
                )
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
              ActionType.WAIT_DELAY -> {
                val ms = (sliderVal * 30f).roundToInt().coerceAtLeast(100)
                MacroAction(id, type, "Wait ${ms}ms", "Delay: ${ms}ms", mapOf("delayMs" to "$ms"))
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
              ActionType.LAUNCH_APP ->
                MacroAction(
                  id,
                  type,
                  "Launch ${textA.ifBlank { "App" }}",
                  textA,
                  mapOf("packageName" to textA.trim()),
                )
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
              ActionType.GLOBAL_BACK -> MacroAction(id, type, "Press Back", "System Back")
              ActionType.GLOBAL_HOME -> MacroAction(id, type, "Press Home", "System Home")
              ActionType.OPEN_QUICK_SETTINGS ->
                MacroAction(id, type, "Quick Settings", "Expand shade")
            }
          onConfirm(action)
        }
      ) {
        Text("Add Action")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ConstraintConfigDialog(
  type: ConstraintType,
  onDismiss: () -> Unit,
  onConfirm: (MacroConstraint) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  var minBattery by remember { mutableFloatStateOf(20f) }
  var startHour by remember { mutableFloatStateOf(22f) }
  var endHour by remember { mutableFloatStateOf(7f) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(type.title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(type.subtitle, style = MaterialTheme.typography.bodyMedium)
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
          onConfirm(con)
        }
      ) {
        Text("Add Constraint")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
