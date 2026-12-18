package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ActionBlockItem
import com.example.data.preferences.GlobalVarType
import com.example.data.preferences.GlobalVariableItem
import com.example.data.preferences.StopwatchItem
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionBlockSheet(
  blocks: List<ActionBlockItem>,
  onRunBlock: (ActionBlockItem) -> Unit,
  onAddBlock: (name: String, desc: String) -> Unit,
  onDeleteBlock: (String) -> Unit,
  onOpenRecorder: () -> Unit,
  onOpenGestureStudio: () -> Unit,
  onOpenScripts: () -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var nameInput by remember { mutableStateOf("") }
  var descInput by remember { mutableStateOf("") }
  var statusNote by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SheetTitleRow(title = "Action Blocks & Studio", subtitle = "Reusable action sequences & capture tools", onDismiss = onDismiss)
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Quick Capture & Script Tools", style = MaterialTheme.typography.labelLarge)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
              onClick = {
                haptics.click()
                onDismiss()
                onOpenRecorder()
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f).testTag("toolbar_recorder"),
            ) {
              Icon(Icons.Filled.FiberManualRecord, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Record", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
              onClick = {
                haptics.click()
                onDismiss()
                onOpenGestureStudio()
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f).testTag("toolbar_gesture_studio"),
            ) {
              Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Gestures", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
              onClick = {
                haptics.click()
                onDismiss()
                onOpenScripts()
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f).testTag("toolbar_scripts"),
            ) {
              Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Scripts", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Create Action Block", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("Block Name") },
            placeholder = { Text("e.g., Night Quiet Alert") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = descInput,
            onValueChange = { descInput = it },
            label = { Text("Description") },
            placeholder = { Text("What this reusable sequence does") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              haptics.confirm()
              val blockName = nameInput.trim().ifBlank { "Action Block" }
              onAddBlock(nameInput, descInput)
              statusNote = "Saved action block \"$blockName\"."
              nameInput = ""
              descInput = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Action Block")
          }
        }
      }

      blocks.forEach { block ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(block.name, style = MaterialTheme.typography.titleMedium)
              Text(block.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("${block.actions.size} step(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(
              onClick = {
                haptics.confirm()
                onRunBlock(block)
                statusNote = "Executed \"${block.name}\"."
              }
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = "Run ${block.name}")
            }
            IconButton(
              onClick = {
                haptics.reject()
                onDeleteBlock(block.id)
              }
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${block.name}", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportSheet(
  macroCount: Int,
  exportedJson: String,
  onRefreshExport: () -> String,
  onImportJson: (String) -> Boolean,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var importInput by remember { mutableStateOf("") }
  var statusNote by remember { mutableStateOf<String?>(null) }

  val saveFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        val payload = onRefreshExport()
        runCatching {
          context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
        }.onSuccess {
          statusNote = "Saved backup file successfully."
        }.onFailure {
          statusNote = "Could not write backup file."
        }
      }
    }

  val openFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val content =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          }.getOrNull()
        if (!content.isNullOrBlank()) {
          importInput = content
          statusNote =
            if (onImportJson(content)) "Imported macros from file."
            else "Selected file is not valid macro JSON."
        } else {
          statusNote = "Selected file is empty."
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SheetTitleRow(title = "Import & Export", subtitle = "Backup or restore $macroCount macro(s) as JSON", onDismiss = onDismiss)
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Export Macros", style = MaterialTheme.typography.titleSmall)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                haptics.confirm()
                saveFileLauncher.launch("pulsedroid-macros-backup.json")
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save .JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
              onClick = {
                haptics.click()
                val text = onRefreshExport()
                clipboard.setText(AnnotatedString(text))
                statusNote = "Copied JSON backup to clipboard."
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
          OutlinedButton(
            onClick = {
              haptics.click()
              val text = onRefreshExport()
              val share =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "PulseDroid Macros Backup")
                  putExtra(Intent.EXTRA_TEXT, text)
                }
              context.startActivity(Intent.createChooser(share, "Share Macro Backup"))
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share Backup")
          }
          Surface(
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            Text(
              text = exportedJson.lines().take(6).joinToString("\n"),
              style = CodeTextStyle,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              maxLines = 6,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Import Macros", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = importInput,
            onValueChange = { importInput = it },
            label = { Text("Paste Backup JSON") },
            minLines = 3,
            maxLines = 6,
            textStyle = CodeTextStyle,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                haptics.click()
                openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pick File", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
              enabled = importInput.isNotBlank(),
              onClick = {
                haptics.confirm()
                if (onImportJson(importInput)) {
                  importInput = ""
                  statusNote = "Imported macros cleanly."
                } else {
                  statusNote = "Invalid or empty macro JSON."
                }
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text("Import JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalVariablesSheet(
  variables: List<GlobalVariableItem>,
  onSaveVariable: (name: String, type: GlobalVarType, value: String) -> Unit,
  onDeleteVariable: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var varName by remember { mutableStateOf("") }
  var varType by remember { mutableStateOf(GlobalVarType.STRING) }
  var varValue by remember { mutableStateOf("") }
  var statusNote by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SheetTitleRow(title = "Global Variables", subtitle = "Shared state across macros & scripts", onDismiss = onDismiss)
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Add or Update Variable", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = varName,
            onValueChange = { varName = it },
            label = { Text("Variable Name") },
            placeholder = { Text("e.g., commute_active") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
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
            label = { Text("Value") },
            placeholder = { Text(if (varType == GlobalVarType.BOOLEAN) "true / false" else "Value") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            enabled = varName.isNotBlank(),
            onClick = {
              val clean = varName.trim()
              if (clean.isNotBlank()) {
                haptics.confirm()
                onSaveVariable(clean, varType, varValue)
                statusNote = "Saved variable \"$clean\"."
                varName = ""
                varValue = ""
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Variable")
          }
        }
      }

      variables.forEach { item ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
              Text("${item.type.label} = ${item.value.ifBlank { "\"\"" }}", style = CodeTextStyle, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(
              onClick = {
                haptics.reject()
                onDeleteVariable(item.id)
              }
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${item.name}", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopWatchesSheet(
  stopwatches: List<StopwatchItem>,
  nowMs: Long,
  onAddStopwatch: (String) -> Unit,
  onToggleStopwatch: (String) -> Unit,
  onResetStopwatch: (String) -> Unit,
  onDeleteStopwatch: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var newName by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SheetTitleRow(title = "Stop Watches", subtitle = "Precision timers for macro delays & tracking", onDismiss = onDismiss)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("New Stopwatch") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              haptics.confirm()
              onAddStopwatch(newName)
              newName = ""
            }
          ) {
            Text("Add")
          }
        }
      }

      stopwatches.forEach { sw ->
        val elapsedMs = sw.elapsedAt(nowMs)
        val totalTenths = (elapsedMs / 100L)
        val tenths = (totalTenths % 10L)
        val totalSecs = (elapsedMs / 1000L)
        val secs = (totalSecs % 60L)
        val mins = ((totalSecs / 60L) % 60L)
        val hrs = (totalSecs / 3600L)
        val formatted =
          if (hrs > 0) String.format(Locale.US, "%02d:%02d:%02d.%d", hrs, mins, secs, tenths)
          else String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)

        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (sw.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                sw.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = formatted,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (sw.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
            }
            IconButton(
              onClick = {
                haptics.toggle(!sw.isRunning)
                onToggleStopwatch(sw.id)
              }
            ) {
              Icon(
                imageVector = if (sw.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (sw.isRunning) "Pause" else "Start",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = {
                haptics.click()
                onResetStopwatch(sw.id)
              }
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = "Reset")
            }
            IconButton(
              onClick = {
                haptics.reject()
                onDeleteStopwatch(sw.id)
              }
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
internal fun SheetInlineStatusBanner(message: String?) {
  if (!message.isNullOrBlank()) {
    Surface(
      shape = RoundedCornerShape(15.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      )
    }
  }
}

@Composable
internal fun SheetTitleRow(title: String, subtitle: String, onDismiss: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconButton(onClick = onDismiss) {
      Icon(Icons.Filled.Close, contentDescription = "Close")
    }
  }
}
