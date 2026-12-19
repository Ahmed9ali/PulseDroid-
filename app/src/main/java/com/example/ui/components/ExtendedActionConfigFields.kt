package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.engine.SecretVault

/**
 * Extended action types handled by [ExtendedActionConfigFields].
 * [ActionType.FORCE_STOP_APP] intentionally reuses the installed-app picker in `MacroEditorScreen`.
 */
val EXTENDED_ACTION_TYPES: Set<ActionType> =
  setOf(
    ActionType.IF_CONDITION,
    ActionType.LOOP_REPEAT,
    ActionType.RUN_MACRO,
    ActionType.STOP_MACRO,
    ActionType.WAIT_ELEMENT_GONE,
    ActionType.SCROLL_UNTIL_FOUND,
    ActionType.READ_AND_FILL_MY_DATA,
    ActionType.READ_SCREEN_TEXT,
    ActionType.SCREEN_TEXT_OCR,
    ActionType.SET_VARIABLE,
    ActionType.SET_CLIPBOARD,
    ActionType.GET_CLIPBOARD,
    ActionType.SELECT_ALL,
    ActionType.CLEAR_FIELD,
    ActionType.DISMISS_KEYBOARD,
    ActionType.PRESS_KEY,
    ActionType.OPEN_URL_INTENT,
    ActionType.GLOBAL_RECENTS,
    ActionType.GLOBAL_NOTIFICATIONS,
    ActionType.GLOBAL_LOCK_SCREEN,
    ActionType.GLOBAL_SPLIT_SCREEN,
    ActionType.MEDIA_CONTROL,
    ActionType.SET_RINGER_MODE,
    ActionType.KEEP_SCREEN_ON,
    ActionType.DEVICE_TOGGLE,
    ActionType.HTTP_REQUEST,
    ActionType.FILE_OPERATION,
    ActionType.SHARE_OR_SEND,
  )

@Stable
class ExtendedActionConfigState {
  // IF_CONDITION
  var conditionType by mutableStateOf("TEXT_VISIBLE")
  var opA by mutableStateOf("")
  var opB by mutableStateOf("")
  var skipCount by mutableStateOf("1")

  // LOOP_REPEAT
  var repeatCount by mutableStateOf("3")
  var backSteps by mutableStateOf("1")
  var untilText by mutableStateOf("")

  // RUN_MACRO
  var targetMacroId by mutableStateOf("")
  var targetMacroName by mutableStateOf("")

  // STOP_MACRO
  var stopMessage by mutableStateOf("")
  var stopAsFailure by mutableStateOf(false)

  // WAIT_ELEMENT_GONE / SCROLL_UNTIL_FOUND
  var targetText by mutableStateOf("")
  var timeoutSec by mutableStateOf("10")
  var scrollDirection by mutableStateOf("DOWN")
  var maxScrolls by mutableStateOf("8")
  var clickWhenFound by mutableStateOf(false)

  // Data / Variables / Clipboard
  var query by mutableStateOf("")
  var saveToVar by mutableStateOf("")
  var persistGlobal by mutableStateOf(false)
  var varName by mutableStateOf("")
  var varOp by mutableStateOf("SET")
  var clipText by mutableStateOf("")

  // READ_AND_FILL_MY_DATA
  var myDataSourceType by mutableStateOf("TABLE")
  var myDataSourceId by mutableStateOf("")
  var myDataSourceName by mutableStateOf("")
  var myDataTargetMode by mutableStateOf("PLACEHOLDER")
  var myDataRowMode by mutableStateOf("FIRST")
  var myDataRowIndex by mutableStateOf("1")
  var myDataFieldName by mutableStateOf("")
  var myDataPlaceholder by mutableStateOf("")
  var fallbackToClipboard by mutableStateOf(false)

  // SCREEN_TEXT_OCR
  var ocrMode by mutableStateOf("AUTO")

  // Input / Device / Media / Ringer / Timeout / Toggle
  var keyName by mutableStateOf("TAB")
  var uri by mutableStateOf("https://")
  var mediaCommand by mutableStateOf("PLAY_PAUSE")
  var ringerMode by mutableStateOf("VIBRATE")
  var screenTimeoutSec by mutableStateOf("60")
  var toggleType by mutableStateOf("WIFI")
  var toggleEnabled by mutableStateOf(true)

  // HTTP_REQUEST
  var httpMethod by mutableStateOf("POST")
  var httpUrl by mutableStateOf("https://")
  var httpHeaders by mutableStateOf("Content-Type: application/json")
  var httpBody by mutableStateOf("{}")

  // FILE_OPERATION
  var fileMode by mutableStateOf("WRITE")
  var fileName by mutableStateOf("macro_notes.txt")
  var fileContent by mutableStateOf("")

  // SHARE_OR_SEND
  var shareMode by mutableStateOf("SHARE")
  var shareTarget by mutableStateOf("")
  var shareSubject by mutableStateOf("")
  var shareBody by mutableStateOf("")
}

@Composable
fun rememberExtendedActionConfigState(type: ActionType): ExtendedActionConfigState =
  remember(type) {
    ExtendedActionConfigState().apply {
      when (type) {
        ActionType.READ_SCREEN_TEXT -> saveToVar = "screen_text"
        ActionType.SCREEN_TEXT_OCR -> saveToVar = "visible_text"
        ActionType.GET_CLIPBOARD -> saveToVar = "clipboard"
        ActionType.HTTP_REQUEST -> saveToVar = "http_response"
        ActionType.FILE_OPERATION -> saveToVar = "file_text"
        else -> Unit
      }
    }
  }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtendedActionConfigFields(
  type: ActionType,
  state: ExtendedActionConfigState,
  existingMacros: List<Macro>,
  defaultProfiles: List<DefaultDataProfile> = emptyList(),
  dataTables: List<DataTableItem> = emptyList(),
  onPickOnScreen: (() -> Unit)? = null,
) {
  when (type) {
    ActionType.READ_AND_FILL_MY_DATA -> {
      Text("Data Source", style = MaterialTheme.typography.labelMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          "TABLE" to "My Data Table",
          "PROFILE" to "Profile",
          "CLIPBOARD" to "Clipboard",
        ).forEach { (key, label) ->
          FilterChip(
            selected = state.myDataSourceType == key,
            onClick = {
              if (state.myDataSourceType != key) {
                state.myDataSourceType = key
                state.myDataSourceId = ""
                state.myDataSourceName = ""
                state.myDataFieldName = ""
                if (key == "CLIPBOARD" && state.myDataTargetMode == "AUTO_MATCH") {
                  state.myDataTargetMode = "PLACEHOLDER"
                }
              }
            },
            label = { Text(label) },
          )
        }
      }

      val selectedTable =
        if (state.myDataSourceType == "TABLE") {
          dataTables.firstOrNull { it.id == state.myDataSourceId }
        } else null
      val selectedProfile =
        if (state.myDataSourceType == "PROFILE") {
          defaultProfiles.firstOrNull { it.id == state.myDataSourceId }
        } else null

      val isClipboardSource = state.myDataSourceType == "CLIPBOARD"
      if (isClipboardSource) {
        Text(
          "Reads the current clipboard text and fills the target input field. Works offline with no extra permissions.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else if (state.myDataSourceType == "TABLE") {
        if (dataTables.isEmpty()) {
          Text(
            "No tables found in My Data yet. Create a table in My Data first.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            dataTables.take(15).forEach { table ->
              val isSelected = state.myDataSourceId == table.id
              Surface(
                onClick = {
                  state.myDataSourceId = table.id
                  state.myDataSourceName = table.name
                  if (state.myDataFieldName.isBlank()) {
                    table.columns.firstOrNull()?.let { firstCol ->
                      state.myDataFieldName = firstCol
                      if (state.myDataPlaceholder.isBlank()) state.myDataPlaceholder = firstCol
                    }
                  }
                },
                shape = RoundedCornerShape(10.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ext_mydata_table_${table.id}"),
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                  Text(
                    text = table.name,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${table.rows.size} row(s) • ${table.columns.size} column(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      } else {
        if (defaultProfiles.isEmpty()) {
          Text(
            "No profiles found in My Data yet. Create a profile in My Data first.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            defaultProfiles.take(15).forEach { profile ->
              val isSelected = state.myDataSourceId == profile.id
              Surface(
                onClick = {
                  state.myDataSourceId = profile.id
                  state.myDataSourceName = profile.name
                  if (state.myDataFieldName.isBlank()) {
                    profile.fields.firstOrNull()?.let { firstField ->
                      state.myDataFieldName = firstField.label
                      if (state.myDataPlaceholder.isBlank()) state.myDataPlaceholder = firstField.label
                    }
                  }
                },
                shape = RoundedCornerShape(10.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ext_mydata_profile_${profile.id}"),
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                  Text(
                    text = profile.name,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${profile.fields.size} field(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      if (state.myDataSourceType == "TABLE") {
        Text("Which Row?", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            "FIRST" to "First",
            "NEXT_ROW" to "Next Row",
            "INDEX" to "Row #",
            "LAST" to "Last",
            "RANDOM" to "Random",
          ).forEach { (key, label) ->
            FilterChip(
              selected = state.myDataRowMode == key,
              onClick = { state.myDataRowMode = key },
              label = { Text(label) },
            )
          }
        }
        if (state.myDataRowMode == "NEXT_ROW") {
          Text(
            "Advances automatically after each run and wraps back to Row 1. Multiple fills from this table in the same run share the same row.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (state.myDataRowMode == "INDEX") {
          OutlinedTextField(
            value = state.myDataRowIndex,
            onValueChange = { state.myDataRowIndex = it.filter(Char::isDigit) },
            label = { Text("Row number (starts at 1)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ext_mydata_row_index"),
          )
        }
      }

      Text("How to Fill", style = MaterialTheme.typography.labelMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val targetOptions =
          if (isClipboardSource) {
            listOf("PLACEHOLDER" to "By Placeholder", "FOCUSED" to "Focused Field")
          } else {
            listOf(
              "PLACEHOLDER" to "By Placeholder",
              "AUTO_MATCH" to "Auto-match All",
              "FOCUSED" to "Focused Field",
            )
          }
        targetOptions.forEach { (key, label) ->
          FilterChip(
            selected = state.myDataTargetMode == key,
            onClick = { state.myDataTargetMode = key },
            label = { Text(label) },
          )
        }
      }

      if (state.myDataTargetMode == "AUTO_MATCH" && !isClipboardSource) {
        Text(
          "Scans all editable inputs on the current screen, matches each placeholder/hint to columns or profile fields, and fills them automatically. Secret values stay masked in logs.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        if (!isClipboardSource) {
          val fieldSuggestions: List<Pair<String, Boolean>> =
            when {
              selectedTable != null ->
                selectedTable.columns.map { col ->
                  col to (SecretVault.isSecretColumn(selectedTable, col) || SecretVault.isSecretLabel(col))
                }
              selectedProfile != null ->
                selectedProfile.fields.map { f ->
                  f.label to (SecretVault.isSecretField(f) || SecretVault.isSecretLabel(f.label))
                }
              else -> emptyList()
            }
          if (fieldSuggestions.isNotEmpty()) {
            Text(
              if (state.myDataSourceType == "TABLE") "Pick Column" else "Pick Field",
              style = MaterialTheme.typography.labelMedium,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              fieldSuggestions.forEach { (label, isSecret) ->
                FilterChip(
                  selected = state.myDataFieldName.equals(label, ignoreCase = true),
                  onClick = {
                    state.myDataFieldName = label
                    if (state.myDataPlaceholder.isBlank()) {
                      state.myDataPlaceholder = label
                    }
                  },
                  label = { Text(if (isSecret) "$label •" else label) },
                )
              }
            }
          }
          OutlinedTextField(
            value = state.myDataFieldName,
            onValueChange = { state.myDataFieldName = it },
            label = { Text(if (state.myDataSourceType == "TABLE") "Column name" else "Profile field name") },
            placeholder = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ext_mydata_field_name"),
          )
        }
        if (state.myDataTargetMode == "PLACEHOLDER") {
          OutlinedTextField(
            value = state.myDataPlaceholder,
            onValueChange = { state.myDataPlaceholder = it },
            label = { Text("Input placeholder / hint to fill") },
            placeholder = { Text(if (isClipboardSource) "Paste code or email here" else "Enter your email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ext_mydata_placeholder"),
          )
          if (onPickOnScreen != null) {
            PickOnScreenButton(
              label = "Pick input on screen",
              onClick = onPickOnScreen,
              testTag = "ext_mydata_pick_screen",
            )
          }
        }
        if (!isClipboardSource) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) {
            Checkbox(
              checked = state.fallbackToClipboard,
              onCheckedChange = { state.fallbackToClipboard = it },
            )
            Text("Fallback to Clipboard if empty", style = MaterialTheme.typography.bodyMedium)
          }
        }
        SaveVarFields(state)
      }
    }

    ActionType.IF_CONDITION -> {
      val condOptions = listOf(
        "TEXT_VISIBLE" to "Text visible",
        "TEXT_NOT_VISIBLE" to "Text missing",
        "APP_OPEN" to "App open",
        "VAR_EQUALS" to "Var =",
        "VAR_CONTAINS" to "Var has",
        "VAR_GT" to "Var >",
        "VAR_LT" to "Var <",
        "WIFI_ON" to "Online",
        "BATTERY_BELOW" to "Batt ≤ %",
        "BATTERY_ABOVE" to "Batt ≥ %",
        "CHARGING" to "Charging",
      )
      Text("Condition", style = MaterialTheme.typography.labelMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        condOptions.forEach { (key, label) ->
          FilterChip(
            selected = state.conditionType == key,
            onClick = { state.conditionType = key },
            label = { Text(label) },
          )
        }
      }
      val needsA = state.conditionType !in setOf("WIFI_ON", "CHARGING")
      val isVarCond = state.conditionType.startsWith("VAR_")
      if (needsA) {
        OutlinedTextField(
          value = state.opA,
          onValueChange = { state.opA = it },
          label = {
            Text(
              when {
                isVarCond -> "Variable name"
                state.conditionType == "APP_OPEN" -> "Package contains"
                state.conditionType.startsWith("BATTERY_") -> "Battery % (e.g. 20)"
                else -> "Screen text (supports {{var}})"
              }
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_if_operand_a"),
        )
        if (
          onPickOnScreen != null &&
            (state.conditionType == "TEXT_VISIBLE" || state.conditionType == "TEXT_NOT_VISIBLE")
        ) {
          PickOnScreenButton(
            label = "Pick text on screen",
            onClick = onPickOnScreen,
            testTag = "ext_if_pick_screen",
          )
        }
      }
      if (isVarCond) {
        OutlinedTextField(
          value = state.opB,
          onValueChange = { state.opB = it },
          label = { Text("Compare value (supports {{var}})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_if_operand_b"),
        )
      }
      OutlinedTextField(
        value = state.skipCount,
        onValueChange = { state.skipCount = it.filter(Char::isDigit) },
        label = { Text("If false, skip next N steps") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_if_skip_count"),
      )
    }

    ActionType.LOOP_REPEAT -> {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = state.repeatCount,
          onValueChange = { state.repeatCount = it.filter(Char::isDigit) },
          label = { Text("Repeat count") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("ext_loop_count"),
        )
        OutlinedTextField(
          value = state.backSteps,
          onValueChange = { state.backSteps = it.filter(Char::isDigit) },
          label = { Text("Jump back steps") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("ext_loop_back_steps"),
        )
      }
      OutlinedTextField(
        value = state.untilText,
        onValueChange = { state.untilText = it },
        label = { Text("Stop early if text appears (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_loop_until_text"),
      )
    }

    ActionType.RUN_MACRO -> {
      if (existingMacros.isEmpty()) {
        Text(
          "No other saved macros found yet. Save another macro first to call it as a sub-routine.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Text("Select macro to run", style = MaterialTheme.typography.labelMedium)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          existingMacros.take(25).forEach { m ->
            val selected = state.targetMacroId == m.id.toString()
            Surface(
              onClick = {
                state.targetMacroId = m.id.toString()
                state.targetMacroName = m.name
              },
              shape = RoundedCornerShape(10.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ext_run_macro_${m.id}"),
            ) {
              Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                  text = m.name,
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${m.actions.size} actions",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    ActionType.STOP_MACRO -> {
      OutlinedTextField(
        value = state.stopMessage,
        onValueChange = { state.stopMessage = it },
        label = { Text("Stop message (optional)") },
        placeholder = { Text("Stopped by condition") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_stop_message"),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Checkbox(
          checked = state.stopAsFailure,
          onCheckedChange = { state.stopAsFailure = it },
        )
        Text("Mark macro run as Failed", style = MaterialTheme.typography.bodyMedium)
      }
    }

    ActionType.WAIT_ELEMENT_GONE -> {
      OutlinedTextField(
        value = state.targetText,
        onValueChange = { state.targetText = it },
        label = { Text("Text to wait until gone") },
        placeholder = { Text("Loading...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_wait_gone_text"),
      )
      if (onPickOnScreen != null) {
        PickOnScreenButton(
          label = "Pick element on screen",
          onClick = onPickOnScreen,
          testTag = "ext_wait_gone_pick_screen",
        )
      }
      OutlinedTextField(
        value = state.timeoutSec,
        onValueChange = { state.timeoutSec = it.filter(Char::isDigit) },
        label = { Text("Timeout (seconds)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_wait_gone_timeout"),
      )
    }

    ActionType.SCROLL_UNTIL_FOUND -> {
      OutlinedTextField(
        value = state.targetText,
        onValueChange = { state.targetText = it },
        label = { Text("Text to find") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_scroll_find_text"),
      )
      if (onPickOnScreen != null) {
        PickOnScreenButton(
          label = "Pick target on screen",
          onClick = onPickOnScreen,
          testTag = "ext_scroll_find_pick_screen",
        )
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("DOWN", "UP", "LEFT", "RIGHT").forEach { dir ->
          FilterChip(
            selected = state.scrollDirection == dir,
            onClick = { state.scrollDirection = dir },
            label = { Text(dir) },
          )
        }
      }
      OutlinedTextField(
        value = state.maxScrolls,
        onValueChange = { state.maxScrolls = it.filter(Char::isDigit) },
        label = { Text("Max scrolls (1-30)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_scroll_find_max"),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Checkbox(
          checked = state.clickWhenFound,
          onCheckedChange = { state.clickWhenFound = it },
        )
        Text("Tap element when found", style = MaterialTheme.typography.bodyMedium)
      }
    }

    ActionType.READ_SCREEN_TEXT -> {
      OutlinedTextField(
        value = state.query,
        onValueChange = { state.query = it },
        label = { Text("Element text or View ID filter (blank = first)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_read_query"),
      )
      if (onPickOnScreen != null) {
        PickOnScreenButton(
          label = "Pick text on screen",
          onClick = onPickOnScreen,
          testTag = "ext_read_pick_screen",
        )
      }
      SaveVarFields(state)
    }

    ActionType.SCREEN_TEXT_OCR -> {
      Text("Capture Mode", style = MaterialTheme.typography.labelMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          "AUTO" to "ML Kit OCR + Fallback",
          "ACCESSIBILITY" to "Accessibility Text",
        ).forEach { (key, label) ->
          FilterChip(
            selected = state.ocrMode == key,
            onClick = { state.ocrMode = key },
            label = { Text(label) },
          )
        }
      }
      Text(
        if (state.ocrMode == "ACCESSIBILITY") {
          "Reads all visible accessibility text directly (fastest, works on all Android versions)."
        } else {
          "Uses bundled offline ML Kit OCR on a screenshot (Android 11+) to read canvas/image text, with automatic fallback to Accessibility text."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      SaveVarFields(state)
    }

    ActionType.SET_VARIABLE -> {
      OutlinedTextField(
        value = state.varName,
        onValueChange = { state.varName = it },
        label = { Text("Variable name") },
        placeholder = { Text("counter") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_var_name"),
      )
      val ops = listOf("SET", "ADD", "SUB", "MUL", "DIV", "APPEND", "REPLACE", "UPPER", "LOWER", "TRIM", "REGEX")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ops.forEach { op ->
          FilterChip(
            selected = state.varOp == op,
            onClick = { state.varOp = op },
            label = { Text(op) },
          )
        }
      }
      if (state.varOp !in setOf("UPPER", "LOWER", "TRIM")) {
        OutlinedTextField(
          value = state.opA,
          onValueChange = { state.opA = it },
          label = {
            Text(
              when (state.varOp) {
                "REPLACE" -> "Find text"
                "REGEX" -> "Regex pattern (group 1 or match)"
                "ADD", "SUB", "MUL", "DIV" -> "Number (supports {{var}})"
                else -> "Value (supports {{var}})"
              }
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_var_op_a"),
        )
      }
      if (state.varOp == "REPLACE") {
        OutlinedTextField(
          value = state.opB,
          onValueChange = { state.opB = it },
          label = { Text("Replace with") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_var_op_b"),
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Checkbox(
          checked = state.persistGlobal,
          onCheckedChange = { state.persistGlobal = it },
        )
        Text("Save to global variables", style = MaterialTheme.typography.bodyMedium)
      }
    }

    ActionType.SET_CLIPBOARD -> {
      OutlinedTextField(
        value = state.clipText,
        onValueChange = { state.clipText = it },
        label = { Text("Clipboard text (supports {{var}})") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("ext_clipboard_text"),
      )
    }

    ActionType.GET_CLIPBOARD -> SaveVarFields(state)

    ActionType.PRESS_KEY -> {
      val keys = listOf(
        "TAB", "BACKSPACE", "ESCAPE", "SPACE", "ENTER",
        "VOLUME_UP", "VOLUME_DOWN", "MEDIA_PLAY_PAUSE", "MEDIA_NEXT", "MEDIA_PREVIOUS",
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        keys.forEach { k ->
          FilterChip(
            selected = state.keyName == k,
            onClick = { state.keyName = k },
            label = { Text(k.replace('_', ' ')) },
          )
        }
      }
    }

    ActionType.OPEN_URL_INTENT -> {
      OutlinedTextField(
        value = state.uri,
        onValueChange = { state.uri = it },
        label = { Text("URL, deep link, or intent: URI") },
        placeholder = { Text("https://example.com or myapp://open") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_open_uri"),
      )
    }

    ActionType.MEDIA_CONTROL -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("PLAY_PAUSE", "PLAY", "PAUSE", "NEXT", "PREVIOUS", "STOP").forEach { cmd ->
          FilterChip(
            selected = state.mediaCommand == cmd,
            onClick = { state.mediaCommand = cmd },
            label = { Text(cmd.replace('_', ' ')) },
          )
        }
      }
    }

    ActionType.SET_RINGER_MODE -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("NORMAL", "VIBRATE", "SILENT").forEach { mode ->
          FilterChip(
            selected = state.ringerMode == mode,
            onClick = { state.ringerMode = mode },
            label = { Text(mode) },
          )
        }
      }
    }

    ActionType.KEEP_SCREEN_ON -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("15", "30", "60", "120", "300", "600", "1800").forEach { sec ->
          FilterChip(
            selected = state.screenTimeoutSec == sec,
            onClick = { state.screenTimeoutSec = sec },
            label = { Text(if (sec.toInt() >= 60) "${sec.toInt() / 60}m" else "${sec}s") },
          )
        }
      }
      OutlinedTextField(
        value = state.screenTimeoutSec,
        onValueChange = { state.screenTimeoutSec = it.filter(Char::isDigit) },
        label = { Text("Timeout in seconds (15-1800)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_screen_timeout_sec"),
      )
    }

    ActionType.DEVICE_TOGGLE -> {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf("WIFI", "BLUETOOTH", "MOBILE_DATA", "LOCATION", "DARK_MODE").forEach { t ->
          FilterChip(
            selected = state.toggleType == t,
            onClick = { state.toggleType = t },
            label = { Text(t.replace('_', ' ')) },
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (state.toggleEnabled) "Turn ON" else "Turn OFF",
          style = MaterialTheme.typography.bodyMedium,
        )
        Switch(
          checked = state.toggleEnabled,
          onCheckedChange = { state.toggleEnabled = it },
        )
      }
      Text(
        "Uses Shizuku when authorized; otherwise opens the matching system Settings screen.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    ActionType.HTTP_REQUEST -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("POST", "PUT", "PATCH", "DELETE", "GET").forEach { m ->
          FilterChip(
            selected = state.httpMethod == m,
            onClick = { state.httpMethod = m },
            label = { Text(m) },
          )
        }
      }
      OutlinedTextField(
        value = state.httpUrl,
        onValueChange = { state.httpUrl = it },
        label = { Text("URL (supports {{var}})") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_http_url"),
      )
      OutlinedTextField(
        value = state.httpHeaders,
        onValueChange = { state.httpHeaders = it },
        label = { Text("Headers (one Key: Value per line)") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("ext_http_headers"),
      )
      if (state.httpMethod != "GET") {
        OutlinedTextField(
          value = state.httpBody,
          onValueChange = { state.httpBody = it },
          label = { Text("Request body") },
          minLines = 2,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("ext_http_body"),
        )
      }
      OutlinedTextField(
        value = state.saveToVar,
        onValueChange = { state.saveToVar = it },
        label = { Text("Save response body to variable (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_http_save_var"),
      )
    }

    ActionType.FILE_OPERATION -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("WRITE", "APPEND", "READ").forEach { mode ->
          FilterChip(
            selected = state.fileMode == mode,
            onClick = { state.fileMode = mode },
            label = { Text(mode) },
          )
        }
      }
      OutlinedTextField(
        value = state.fileName,
        onValueChange = { state.fileName = it },
        label = { Text("Relative file name (inside app private storage)") },
        placeholder = { Text("notes.txt") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ext_file_name"),
      )
      if (state.fileMode == "READ") {
        SaveVarFields(state)
      } else {
        OutlinedTextField(
          value = state.fileContent,
          onValueChange = { state.fileContent = it },
          label = { Text("Text content (supports {{var}})") },
          minLines = 2,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("ext_file_content"),
        )
      }
      Text(
        "Stored strictly inside PulseDroid private storage — no broad storage permission required.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    ActionType.SHARE_OR_SEND -> {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("SHARE", "EMAIL", "SMS", "DIAL").forEach { mode ->
          FilterChip(
            selected = state.shareMode == mode,
            onClick = { state.shareMode = mode },
            label = { Text(mode) },
          )
        }
      }
      if (state.shareMode != "SHARE") {
        OutlinedTextField(
          value = state.shareTarget,
          onValueChange = { state.shareTarget = it },
          label = { Text(if (state.shareMode == "EMAIL") "Recipient email" else "Phone number") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_share_target"),
        )
      }
      if (state.shareMode == "SHARE" || state.shareMode == "EMAIL") {
        OutlinedTextField(
          value = state.shareSubject,
          onValueChange = { state.shareSubject = it },
          label = { Text("Subject (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ext_share_subject"),
        )
      }
      if (state.shareMode != "DIAL") {
        OutlinedTextField(
          value = state.shareBody,
          onValueChange = { state.shareBody = it },
          label = { Text("Message / text (supports {{var}})") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("ext_share_body"),
        )
      }
    }

    ActionType.SELECT_ALL,
    ActionType.CLEAR_FIELD,
    ActionType.DISMISS_KEYBOARD,
    ActionType.GLOBAL_RECENTS,
    ActionType.GLOBAL_NOTIFICATIONS,
    ActionType.GLOBAL_LOCK_SCREEN,
    ActionType.GLOBAL_SPLIT_SCREEN -> {
      Text(
        "No extra setup needed — tap Add Action to insert this step.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    else -> Unit
  }
}

@Composable
private fun PickOnScreenButton(
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  FilledTonalButton(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag),
  ) {
    Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(label)
  }
}

@Composable
private fun SaveVarFields(state: ExtendedActionConfigState) {
  OutlinedTextField(
    value = state.saveToVar,
    onValueChange = { state.saveToVar = it },
    label = { Text("Save to variable name") },
    singleLine = true,
    modifier = Modifier.fillMaxWidth().testTag("ext_save_to_var"),
  )
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
  ) {
    Checkbox(
      checked = state.persistGlobal,
      onCheckedChange = { state.persistGlobal = it },
    )
    Text("Also save to global variables", style = MaterialTheme.typography.bodyMedium)
  }
}

fun isExtendedActionValid(type: ActionType, state: ExtendedActionConfigState): Boolean =
  when (type) {
    ActionType.READ_AND_FILL_MY_DATA -> {
      if (state.myDataSourceType == "CLIPBOARD") {
        state.myDataTargetMode == "FOCUSED" || state.myDataPlaceholder.isNotBlank()
      } else {
        val hasSource = state.myDataSourceId.isNotBlank()
        val hasField =
          state.myDataTargetMode == "AUTO_MATCH" ||
            state.myDataFieldName.isNotBlank() ||
            state.myDataPlaceholder.isNotBlank()
        hasSource && hasField
      }
    }
    ActionType.IF_CONDITION ->
      state.conditionType in setOf("WIFI_ON", "CHARGING") || state.opA.isNotBlank()
    ActionType.LOOP_REPEAT -> (state.repeatCount.toIntOrNull() ?: 0) >= 1
    ActionType.RUN_MACRO -> state.targetMacroId.isNotBlank()
    ActionType.WAIT_ELEMENT_GONE -> state.targetText.isNotBlank()
    ActionType.SCROLL_UNTIL_FOUND -> state.targetText.isNotBlank()
    ActionType.SET_VARIABLE -> state.varName.isNotBlank()
    ActionType.OPEN_URL_INTENT -> state.uri.isNotBlank()
    ActionType.HTTP_REQUEST ->
      state.httpUrl.trim().startsWith("http://") || state.httpUrl.trim().startsWith("https://")
    ActionType.FILE_OPERATION -> {
      val clean = state.fileName.trim()
      clean.isNotEmpty() && !clean.contains("..") && !clean.startsWith("/")
    }
    ActionType.SHARE_OR_SEND ->
      when (state.shareMode) {
        "DIAL" -> state.shareTarget.isNotBlank()
        "SHARE" -> state.shareBody.isNotBlank() || state.shareSubject.isNotBlank()
        else -> true
      }
    else -> true
  }

fun buildExtendedMacroAction(
  id: String,
  type: ActionType,
  state: ExtendedActionConfigState,
): MacroAction =
  when (type) {
    ActionType.READ_AND_FILL_MY_DATA -> {
      val isClipboard = state.myDataSourceType == "CLIPBOARD"
      val srcName =
        if (isClipboard) "Clipboard"
        else state.myDataSourceName.ifBlank { state.myDataSourceType }
      val field = state.myDataFieldName.trim()
      val placeholder = state.myDataPlaceholder.trim()
      val isAuto = !isClipboard && state.myDataTargetMode == "AUTO_MATCH"
      val label =
        when {
          isAuto -> "Auto-fill from $srcName"
          state.myDataTargetMode == "FOCUSED" -> "Fill focused ← ${if (isClipboard) "Clipboard" else field.ifBlank { srcName }}"
          isClipboard -> "Fill '$placeholder' ← Clipboard"
          else -> "Fill '${placeholder.ifBlank { field }}' ← ${field.ifBlank { srcName }}"
        }
      val summary =
        when {
          isClipboard -> "From clipboard"
          state.myDataSourceType == "TABLE" -> {
            val rowText = if (state.myDataRowMode == "INDEX") "Row #${state.myDataRowIndex.ifBlank { "1" }}" else state.myDataRowMode
            "$srcName • $rowText" + if (state.fallbackToClipboard) " (or Clipboard)" else ""
          }
          else -> "Profile: $srcName" + if (state.fallbackToClipboard) " (or Clipboard)" else ""
        }
      MacroAction(
        id = id,
        type = type,
        label = label,
        summary = summary,
        params =
          mapOf(
            "sourceType" to state.myDataSourceType,
            "sourceId" to state.myDataSourceId,
            "sourceName" to srcName,
            "targetMode" to state.myDataTargetMode,
            "rowMode" to state.myDataRowMode,
            "rowIndex" to (state.myDataRowIndex.toIntOrNull()?.coerceAtLeast(1) ?: 1).toString(),
            "fieldName" to field,
            "placeholder" to placeholder,
            "fallbackToClipboard" to state.fallbackToClipboard.toString(),
            "saveToVar" to state.saveToVar.trim(),
            "persistGlobal" to state.persistGlobal.toString(),
          ),
      )
    }
    ActionType.IF_CONDITION -> {
      val skip = (state.skipCount.toIntOrNull() ?: 1).coerceAtLeast(1)
      MacroAction(
        id = id,
        type = type,
        label = "If ${state.conditionType.replace('_', ' ')}",
        summary = "Check ${state.opA.ifBlank { state.conditionType }} • skip $skip if false",
        params =
          mapOf(
            "conditionType" to state.conditionType,
            "operandA" to state.opA.trim(),
            "operandB" to state.opB.trim(),
            "skipCount" to skip.toString(),
          ),
      )
    }
    ActionType.LOOP_REPEAT -> {
      val count = (state.repeatCount.toIntOrNull() ?: 3).coerceIn(1, 50)
      val back = (state.backSteps.toIntOrNull() ?: 1).coerceAtLeast(1)
      MacroAction(
        id = id,
        type = type,
        label = "Loop ${count}×",
        summary = "Back $back step(s)" + if (state.untilText.isNotBlank()) " until '${state.untilText.trim()}'" else "",
        params =
          mapOf(
            "repeatCount" to count.toString(),
            "backSteps" to back.toString(),
            "untilText" to state.untilText.trim(),
          ),
      )
    }
    ActionType.RUN_MACRO -> {
      val name = state.targetMacroName.ifBlank { "Macro #${state.targetMacroId}" }
      MacroAction(
        id = id,
        type = type,
        label = "Run: $name",
        summary = "Sub-routine macro",
        params = mapOf("targetMacroId" to state.targetMacroId, "targetMacroName" to name),
      )
    }
    ActionType.STOP_MACRO ->
      MacroAction(
        id = id,
        type = type,
        label = if (state.stopAsFailure) "Stop (Fail)" else "Stop Macro",
        summary = state.stopMessage.trim().ifBlank { "End execution immediately" },
        params =
          mapOf(
            "stopMessage" to state.stopMessage.trim(),
            "stopAsFailure" to state.stopAsFailure.toString(),
          ),
      )
    ActionType.WAIT_ELEMENT_GONE -> {
      val sec = (state.timeoutSec.toLongOrNull() ?: 10L).coerceIn(1L, 120L)
      MacroAction(
        id = id,
        type = type,
        label = "Wait Gone: ${state.targetText.trim()}",
        summary = "Timeout ${sec}s",
        params =
          mapOf(
            "waitText" to state.targetText.trim(),
            "targetText" to state.targetText.trim(),
            "timeoutMs" to (sec * 1000L).toString(),
          ),
      )
    }
    ActionType.SCROLL_UNTIL_FOUND -> {
      val max = (state.maxScrolls.toIntOrNull() ?: 8).coerceIn(1, 30)
      MacroAction(
        id = id,
        type = type,
        label = "Scroll Find: ${state.targetText.trim()}",
        summary = "${state.scrollDirection} • max $max" + if (state.clickWhenFound) " • tap" else "",
        params =
          mapOf(
            "targetText" to state.targetText.trim(),
            "direction" to state.scrollDirection,
            "maxScrolls" to max.toString(),
            "clickWhenFound" to state.clickWhenFound.toString(),
          ),
      )
    }
    ActionType.READ_SCREEN_TEXT -> {
      val v = state.saveToVar.trim().ifBlank { "screen_text" }
      MacroAction(
        id = id,
        type = type,
        label = "Read Text → $v",
        summary = state.query.trim().ifBlank { "First visible text" },
        params =
          mapOf(
            "query" to state.query.trim(),
            "saveToVar" to v,
            "persistGlobal" to state.persistGlobal.toString(),
          ),
      )
    }
    ActionType.SCREEN_TEXT_OCR -> {
      val v = state.saveToVar.trim().ifBlank { "visible_text" }
      val modeLabel = if (state.ocrMode == "ACCESSIBILITY") "Accessibility text" else "ML Kit OCR + fallback"
      MacroAction(
        id = id,
        type = type,
        label = "Read Screen → $v",
        summary = modeLabel,
        params =
          mapOf(
            "ocrMode" to state.ocrMode,
            "saveToVar" to v,
            "persistGlobal" to state.persistGlobal.toString(),
          ),
      )
    }
    ActionType.SET_VARIABLE -> {
      val name = state.varName.trim()
      MacroAction(
        id = id,
        type = type,
        label = "Var $name (${state.varOp})",
        summary = state.opA.ifBlank { state.varOp },
        params =
          mapOf(
            "varName" to name,
            "op" to state.varOp,
            "operandA" to state.opA,
            "operandB" to state.opB,
            "persistGlobal" to state.persistGlobal.toString(),
          ),
      )
    }
    ActionType.SET_CLIPBOARD ->
      MacroAction(
        id = id,
        type = type,
        label = "Set Clipboard",
        summary = state.clipText.take(36),
        params = mapOf("text" to state.clipText),
      )
    ActionType.GET_CLIPBOARD -> {
      val v = state.saveToVar.trim().ifBlank { "clipboard" }
      MacroAction(
        id = id,
        type = type,
        label = "Read Clipboard → $v",
        summary = "Copy clipboard into variable",
        params = mapOf("saveToVar" to v, "persistGlobal" to state.persistGlobal.toString()),
      )
    }
    ActionType.PRESS_KEY ->
      MacroAction(
        id = id,
        type = type,
        label = "Key: ${state.keyName.replace('_', ' ')}",
        summary = "Dispatch key action",
        params = mapOf("keyName" to state.keyName),
      )
    ActionType.OPEN_URL_INTENT ->
      MacroAction(
        id = id,
        type = type,
        label = "Open URL",
        summary = state.uri.trim(),
        params = mapOf("uri" to state.uri.trim()),
      )
    ActionType.MEDIA_CONTROL ->
      MacroAction(
        id = id,
        type = type,
        label = "Media: ${state.mediaCommand.replace('_', ' ')}",
        summary = "Media transport command",
        params = mapOf("mediaCommand" to state.mediaCommand),
      )
    ActionType.SET_RINGER_MODE ->
      MacroAction(
        id = id,
        type = type,
        label = "Ringer: ${state.ringerMode}",
        summary = "Audio ringer mode",
        params = mapOf("ringerMode" to state.ringerMode),
      )
    ActionType.KEEP_SCREEN_ON -> {
      val sec = (state.screenTimeoutSec.toIntOrNull() ?: 60).coerceIn(15, 1800)
      MacroAction(
        id = id,
        type = type,
        label = "Screen Timeout ${sec}s",
        summary = "Display sleep delay",
        params = mapOf("timeoutMs" to (sec * 1000).toString()),
      )
    }
    ActionType.DEVICE_TOGGLE -> {
      val labelState = if (state.toggleEnabled) "ON" else "OFF"
      MacroAction(
        id = id,
        type = type,
        label = "${state.toggleType.replace('_', ' ')} $labelState",
        summary = "Shizuku or Settings fallback",
        params =
          mapOf(
            "toggleType" to state.toggleType,
            "enabled" to state.toggleEnabled.toString(),
          ),
      )
    }
    ActionType.HTTP_REQUEST ->
      MacroAction(
        id = id,
        type = type,
        label = "HTTP ${state.httpMethod}",
        summary = state.httpUrl.trim(),
        params =
          mapOf(
            "method" to state.httpMethod,
            "url" to state.httpUrl.trim(),
            "headers" to state.httpHeaders,
            "body" to state.httpBody,
            "saveToVar" to state.saveToVar.trim(),
          ),
      )
    ActionType.FILE_OPERATION ->
      MacroAction(
        id = id,
        type = type,
        label = "File ${state.fileMode}: ${state.fileName.trim()}",
        summary = if (state.fileMode == "READ") "→ ${state.saveToVar}" else "${state.fileContent.length} chars",
        params =
          mapOf(
            "fileMode" to state.fileMode,
            "fileName" to state.fileName.trim(),
            "content" to state.fileContent,
            "saveToVar" to state.saveToVar.trim(),
            "persistGlobal" to state.persistGlobal.toString(),
          ),
      )
    ActionType.SHARE_OR_SEND ->
      MacroAction(
        id = id,
        type = type,
        label = "${state.shareMode}: ${state.shareTarget.ifBlank { state.shareSubject.ifBlank { "Text" } }}",
        summary = "Zero-permission system intent",
        params =
          mapOf(
            "shareMode" to state.shareMode,
            "target" to state.shareTarget.trim(),
            "subject" to state.shareSubject.trim(),
            "body" to state.shareBody,
          ),
      )
    else -> MacroAction(id = id, type = type, label = type.title, summary = type.subtitle)
  }

/** Hydrates [state] from an existing [MacroAction] when editing an action in place. */
fun populateExtendedActionConfigState(
  state: ExtendedActionConfigState,
  action: MacroAction,
) {
  val p = action.params
  when (action.type) {
    ActionType.READ_AND_FILL_MY_DATA -> {
      state.myDataSourceType = p["sourceType"].orEmpty().ifBlank { "TABLE" }
      state.myDataSourceId = p["sourceId"].orEmpty()
      state.myDataSourceName = p["sourceName"].orEmpty()
      state.myDataTargetMode = p["targetMode"].orEmpty().ifBlank { "PLACEHOLDER" }
      state.myDataRowMode = p["rowMode"].orEmpty().ifBlank { "FIRST" }
      state.myDataRowIndex = p["rowIndex"].orEmpty().ifBlank { "1" }
      state.myDataFieldName = p["fieldName"].orEmpty()
      state.myDataPlaceholder = p["placeholder"].orEmpty()
      state.fallbackToClipboard = p["fallbackToClipboard"]?.toBooleanStrictOrNull() ?: false
      state.saveToVar = p["saveToVar"].orEmpty()
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.IF_CONDITION -> {
      state.conditionType = p["conditionType"].orEmpty().ifBlank { "TEXT_VISIBLE" }
      state.opA = p["operandA"].orEmpty()
      state.opB = p["operandB"].orEmpty()
      state.skipCount = p["skipCount"].orEmpty().ifBlank { "1" }
    }
    ActionType.LOOP_REPEAT -> {
      state.repeatCount = p["repeatCount"].orEmpty().ifBlank { "3" }
      state.backSteps = p["backSteps"].orEmpty().ifBlank { "1" }
      state.untilText = p["untilText"].orEmpty()
    }
    ActionType.RUN_MACRO -> {
      state.targetMacroId = p["targetMacroId"].orEmpty()
      state.targetMacroName = p["targetMacroName"].orEmpty()
    }
    ActionType.STOP_MACRO -> {
      state.stopMessage = p["stopMessage"].orEmpty()
      state.stopAsFailure = p["stopAsFailure"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.WAIT_ELEMENT_GONE -> {
      state.targetText = p["targetText"].orEmpty().ifBlank { p["waitText"].orEmpty() }
      val ms = p["timeoutMs"]?.toLongOrNull() ?: 10_000L
      state.timeoutSec = (ms / 1000L).coerceAtLeast(1L).toString()
    }
    ActionType.SCROLL_UNTIL_FOUND -> {
      state.targetText = p["targetText"].orEmpty()
      state.scrollDirection = p["direction"].orEmpty().ifBlank { "DOWN" }
      state.maxScrolls = p["maxScrolls"].orEmpty().ifBlank { "8" }
      state.clickWhenFound = p["clickWhenFound"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.READ_SCREEN_TEXT -> {
      state.query = p["query"].orEmpty()
      state.saveToVar = p["saveToVar"].orEmpty().ifBlank { "screen_text" }
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.SCREEN_TEXT_OCR -> {
      state.ocrMode = p["ocrMode"].orEmpty().ifBlank { "AUTO" }
      state.saveToVar = p["saveToVar"].orEmpty().ifBlank { "visible_text" }
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.SET_VARIABLE -> {
      state.varName = p["varName"].orEmpty()
      state.varOp = p["op"].orEmpty().ifBlank { "SET" }
      state.opA = p["operandA"].orEmpty()
      state.opB = p["operandB"].orEmpty()
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.SET_CLIPBOARD -> {
      state.clipText = p["text"].orEmpty()
    }
    ActionType.GET_CLIPBOARD -> {
      state.saveToVar = p["saveToVar"].orEmpty().ifBlank { "clipboard" }
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.PRESS_KEY -> {
      state.keyName = p["keyName"].orEmpty().ifBlank { "TAB" }
    }
    ActionType.OPEN_URL_INTENT -> {
      state.uri = p["uri"].orEmpty().ifBlank { "https://" }
    }
    ActionType.MEDIA_CONTROL -> {
      state.mediaCommand = p["mediaCommand"].orEmpty().ifBlank { "PLAY_PAUSE" }
    }
    ActionType.SET_RINGER_MODE -> {
      state.ringerMode = p["ringerMode"].orEmpty().ifBlank { "VIBRATE" }
    }
    ActionType.KEEP_SCREEN_ON -> {
      val ms = p["timeoutMs"]?.toLongOrNull() ?: 60_000L
      state.screenTimeoutSec = (ms / 1000L).coerceIn(15L, 1800L).toString()
    }
    ActionType.DEVICE_TOGGLE -> {
      state.toggleType = p["toggleType"].orEmpty().ifBlank { "WIFI" }
      state.toggleEnabled = p["enabled"]?.toBooleanStrictOrNull() ?: true
    }
    ActionType.HTTP_REQUEST -> {
      state.httpMethod = p["method"].orEmpty().ifBlank { "POST" }
      state.httpUrl = p["url"].orEmpty().ifBlank { "https://" }
      state.httpHeaders = p["headers"].orEmpty()
      state.httpBody = p["body"].orEmpty()
      state.saveToVar = p["saveToVar"].orEmpty()
    }
    ActionType.FILE_OPERATION -> {
      state.fileMode = p["fileMode"].orEmpty().ifBlank { "WRITE" }
      state.fileName = p["fileName"].orEmpty().ifBlank { "macro_notes.txt" }
      state.fileContent = p["content"].orEmpty()
      state.saveToVar = p["saveToVar"].orEmpty().ifBlank { "file_text" }
      state.persistGlobal = p["persistGlobal"]?.toBooleanStrictOrNull() ?: false
    }
    ActionType.SHARE_OR_SEND -> {
      state.shareMode = p["shareMode"].orEmpty().ifBlank { "SHARE" }
      state.shareTarget = p["target"].orEmpty()
      state.shareSubject = p["subject"].orEmpty()
      state.shareBody = p["body"].orEmpty()
    }
    ActionType.SELECT_ALL,
    ActionType.CLEAR_FIELD,
    ActionType.DISMISS_KEYBOARD,
    ActionType.GLOBAL_RECENTS,
    ActionType.GLOBAL_NOTIFICATIONS,
    ActionType.GLOBAL_LOCK_SCREEN,
    ActionType.GLOBAL_SPLIT_SCREEN -> Unit
    else -> Unit
  }
}
