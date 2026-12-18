package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import java.util.UUID
import kotlin.math.roundToInt

private enum class PickerSection {
  TRIGGER,
  ACTION,
  CONSTRAINT,
}

private enum class EditorToolSheet {
  LOAD,
  VARIABLE,
}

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

  var activeSheet by remember { mutableStateOf<PickerSection?>(null) }
  var activeToolSheet by remember { mutableStateOf<EditorToolSheet?>(null) }
  var pendingTriggerConfig by remember { mutableStateOf<TriggerType?>(null) }
  var pendingActionConfig by remember { mutableStateOf<ActionType?>(null) }
  var pendingConstraintConfig by remember { mutableStateOf<ConstraintType?>(null) }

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

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = if (initialMacro == null) "New Macro" else "Edit Macro",
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            }
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          Button(
            onClick = commitSaveMacro,
            modifier = Modifier.padding(end = 8.dp).testTag("save_macro_button"),
          ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (initialMacro == null) "Create" else "Save")
          }
        },
      )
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
      item(key = "meta_fields") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Macro Name") },
            placeholder = { Text("e.g., Auto-Tap Morning Routine") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("macro_name_input"),
            shape = MaterialTheme.shapes.medium,
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            placeholder = { Text("What does this automation do?") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("macro_desc_input"),
            shape = MaterialTheme.shapes.medium,
          )
          Text(
            text = "Category",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ExpressiveConnectedFilterGroup(
            items = MacroCategory.entries.filter { it != MacroCategory.ALL },
            selectedItem = if (category == MacroCategory.ALL) MacroCategory.SYSTEM else category,
            labelProvider = { it.label },
            onSelect = { category = it },
          )
        }
      }

      item(key = "quick_blocks_bar") {
        Row(
          modifier = Modifier.fillMaxWidth().testTag("editor_quick_blocks_row"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = {
              haptics.click()
              activeSheet = PickerSection.TRIGGER
            },
            modifier = Modifier.weight(1f).testTag("quick_add_trigger_pill"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
          ) {
            Icon(
              Icons.Filled.Bolt,
              contentDescription = null,
              tint = pulseColors.triggerAccent,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              "Trigger (${triggers.size})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.labelMedium,
            )
          }
          FilledTonalButton(
            onClick = {
              haptics.click()
              activeSheet = PickerSection.CONSTRAINT
            },
            modifier = Modifier.weight(1f).testTag("quick_add_constraint_pill"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
          ) {
            Icon(
              Icons.Filled.Shield,
              contentDescription = null,
              tint = pulseColors.constraintAccent,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              "Constraints (${constraints.size})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.labelMedium,
            )
          }
          FilledTonalButton(
            onClick = {
              haptics.click()
              activeSheet = PickerSection.ACTION
            },
            modifier = Modifier.weight(1f).testTag("quick_add_action_pill"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
          ) {
            Icon(
              Icons.Filled.PlayArrow,
              contentDescription = null,
              tint = pulseColors.actionAccent,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              "Action (${actions.size})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      // TRIGGERS SECTION
      item(key = "triggers_header") {
        SectionHeaderCard(
          title = "Trigger",
          subtitle = "Events that start this macro",
          icon = Icons.Filled.Bolt,
          accentColor = pulseColors.triggerAccent,
          containerColor = pulseColors.triggerContainer,
          onAddClick = {
            haptics.click()
            activeSheet = PickerSection.TRIGGER
          },
          buttonTag = "add_trigger_button",
        )
      }

      items(items = triggers, key = { "tr_${it.id}" }) { trig ->
        BlockStepRow(
          title = trig.label,
          subtitle = trig.summary,
          accentColor = pulseColors.triggerAccent,
          onDelete = {
            haptics.reject()
            triggers.remove(trig)
          },
          modifier = Modifier.animateItem(placementSpec = spring()),
        )
      }

      // CONSTRAINTS SECTION
      item(key = "constraints_header") {
        SectionHeaderCard(
          title = "Constraints",
          subtitle = "Optional rules that must be true before running",
          icon = Icons.Filled.Shield,
          accentColor = pulseColors.constraintAccent,
          containerColor = pulseColors.constraintContainer,
          onAddClick = {
            haptics.click()
            activeSheet = PickerSection.CONSTRAINT
          },
          buttonTag = "add_constraint_button",
        )
      }

      items(items = constraints, key = { "cn_${it.id}" }) { con ->
        BlockStepRow(
          title = con.label,
          subtitle = con.summary,
          accentColor = pulseColors.constraintAccent,
          onDelete = {
            haptics.reject()
            constraints.remove(con)
          },
          modifier = Modifier.animateItem(placementSpec = spring()),
        )
      }

      // ACTIONS SECTION
      item(key = "actions_header") {
        SectionHeaderCard(
          title = "Action",
          subtitle = "System settings, screen taps, or scripts to run",
          icon = Icons.Filled.PlayArrow,
          accentColor = pulseColors.actionAccent,
          containerColor = pulseColors.actionContainer,
          onAddClick = {
            haptics.click()
            activeSheet = PickerSection.ACTION
          },
          buttonTag = "add_action_button",
        )
      }

      itemsIndexed(items = actions, key = { _, item -> "ac_${item.id}" }) { index, act ->
        ActionStepRow(
          index = index,
          total = actions.size,
          action = act,
          accentColor = pulseColors.actionAccent,
          onMoveUp = {
            if (index > 0) {
              haptics.tick()
              val item = actions.removeAt(index)
              actions.add(index - 1, item)
            }
          },
          onMoveDown = {
            if (index < actions.lastIndex) {
              haptics.tick()
              val item = actions.removeAt(index)
              actions.add(index + 1, item)
            }
          },
          onDelete = {
            haptics.reject()
            actions.removeAt(index)
          },
          modifier =
            Modifier.animateItem(
              placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ),
        )
      }

      item { Spacer(Modifier.height(48.dp)) }
    }
  }

  // Bottom sheet pickers
  if (activeSheet != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { activeSheet = null },
      sheetState = sheetState,
    ) {
      when (activeSheet) {
        PickerSection.TRIGGER -> {
          LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            item {
              Text(
                "Choose a Trigger",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 6.dp),
              )
            }
            items(TriggerType.entries) { type ->
              PhysicsPressableCard(
                onClick = {
                  activeSheet = null
                  pendingTriggerConfig = type
                }
              ) {
                Text(type.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${type.category} • ${type.subtitle}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        PickerSection.ACTION -> {
          LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            item {
              Text(
                "Choose an Action",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 6.dp),
              )
            }
            items(ActionType.entries) { type ->
              PhysicsPressableCard(
                onClick = {
                  activeSheet = null
                  pendingActionConfig = type
                }
              ) {
                Text(type.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${type.category} • ${type.subtitle}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        PickerSection.CONSTRAINT -> {
          LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            item {
              Text(
                "Choose a Constraint",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 6.dp),
              )
            }
            items(ConstraintType.entries) { type ->
              PhysicsPressableCard(
                onClick = {
                  activeSheet = null
                  pendingConstraintConfig = type
                }
              ) {
                Text(type.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  type.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        null -> Unit
      }
    }
  }

  pendingTriggerConfig?.let { type ->
    TriggerConfigDialog(
      type = type,
      onDismiss = { pendingTriggerConfig = null },
      onConfirm = { trig ->
        haptics.confirm()
        triggers += trig
        pendingTriggerConfig = null
      },
    )
  }

  pendingActionConfig?.let { type ->
    ActionConfigDialog(
      type = type,
      availableScripts = availableScripts,
      onOpenGestureStudio = {
        pendingActionConfig = null
        onOpenGestureStudioForAction(type)
      },
      onDismiss = { pendingActionConfig = null },
      onConfirm = { act ->
        haptics.confirm()
        actions += act
        pendingActionConfig = null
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
private fun SectionHeaderCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  containerColor: Color,
  onAddClick: () -> Unit,
  buttonTag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      FilledTonalButton(onClick = onAddClick, modifier = Modifier.testTag(buttonTag)) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text("Add")
      }
    }
  }
}

@Composable
private fun BlockStepRow(
  title: String,
  subtitle: String,
  accentColor: Color,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onDelete) {
        Icon(
          Icons.Filled.DeleteOutline,
          contentDescription = "Remove block",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun ActionStepRow(
  index: Int,
  total: Int,
  action: MacroAction,
  accentColor: Color,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("${index + 1}. ${action.label}", style = MaterialTheme.typography.titleSmall)
        Text(
          action.summary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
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
      IconButton(onClick = onDelete) {
        Icon(
          Icons.Filled.DeleteOutline,
          contentDescription = "Remove action",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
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
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { boolOption = false }) {
                Text(if (!boolOption) "• Below" else "Below")
              }
              OutlinedButton(onClick = { boolOption = true }) {
                Text(if (boolOption) "• Above" else "Above")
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { boolOption = true }) {
                Text(if (boolOption) "• Connected / On" else "Connected / On")
              }
              OutlinedButton(onClick = { boolOption = false }) {
                Text(if (!boolOption) "• Disconnected / Off" else "Disconnected / Off")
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
            )
          }
          TriggerType.NOTIFICATION_RECEIVED -> {
            OutlinedTextField(
              value = textInput,
              onValueChange = { textInput = it },
              label = { Text("Keyword Filter (optional)") },
              placeholder = { Text("OTP, Alert, Urgent") },
              singleLine = true,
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
              )
            }
          }
          ActionType.SET_AUTO_ROTATE, ActionType.SET_DND_MODE, ActionType.TOGGLE_FLASHLIGHT -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { boolOption = true }) {
                Text(if (boolOption) "• Enable / On" else "Enable / On")
              }
              OutlinedButton(onClick = { boolOption = false }) {
                Text(if (!boolOption) "• Disable / Off" else "Disable / Off")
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
            )
          }
          ActionType.INPUT_TEXT -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Text to Auto-Type") },
              singleLine = false,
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
            )
            OutlinedTextField(
              value = textB,
              onValueChange = { textB = it },
              label = { Text("Message") },
              placeholder = { Text("Automation executed successfully") },
            )
          }
          ActionType.LAUNCH_APP -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("Package Name") },
              placeholder = { Text("com.android.settings") },
              singleLine = true,
            )
          }
          ActionType.HTTP_WEBHOOK -> {
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("HTTPS Endpoint URL") },
              placeholder = { Text("https://httpbin.org/uuid") },
              singleLine = true,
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
                )
              }
            }
            OutlinedTextField(
              value = textA,
              onValueChange = { textA = it },
              label = { Text("PulseScript Code") },
              minLines = 3,
              maxLines = 5,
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
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
