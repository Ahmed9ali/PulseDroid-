package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.engine.CsvTableParser
import com.example.engine.FieldType
import com.example.engine.FieldTypeMapper
import com.example.engine.SecretVault
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DataTableDetailScreen(
  table: DataTableItem?,
  onAddColumn: (String) -> Unit,
  onRemoveColumn: (String) -> Unit,
  onUpsertRow: (rowId: String?, cells: Map<String, String>) -> Unit,
  onDeleteRow: (rowId: String) -> Unit,
  onImportRows: (rows: List<DataTableRow>, replaceExisting: Boolean) -> Unit,
  onGenerateRows: (count: Int) -> Unit,
  nextRowCursor: Int = 1,
  onResetRowCursor: () -> Unit = {},
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val context = LocalContext.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var showAddColDialog by remember { mutableStateOf(false) }
  var newColDraft by remember { mutableStateOf("") }

  var editingRow by remember { mutableStateOf<DataTableRow?>(null) }
  var showRowDialog by remember { mutableStateOf(false) }

  var showPasteCsvDialog by remember { mutableStateOf(false) }
  var pasteDraft by remember { mutableStateOf("") }
  var replaceOnImport by remember { mutableStateOf(false) }

  var showGenerateDialog by remember { mutableStateOf(false) }
  var generateCountDraft by remember { mutableStateOf("5") }

  val revealedRowIds = remember { mutableStateMapOf<String, Boolean>() }

  val csvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      val currentTable = table ?: return@rememberLauncherForActivityResult
      if (uri != null) {
        runCatching {
          context.readTextFromUri(uri)
        }
          .onSuccess { text ->
            val parsedRows = CsvTableParser.parseRowsForExistingTable(text, currentTable.columns)
            if (parsedRows.isEmpty()) {
              onNotifyMessage("No valid rows found in CSV file")
            } else {
              onImportRows(parsedRows, false)
              onNotifyMessage("Imported ${parsedRows.size} row(s)")
            }
          }
          .onFailure { onNotifyMessage("Unable to read selected CSV file") }
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = table?.name ?: "Data Table",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("data_table_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (table != null) {
            IconButton(
              onClick = {
                haptics.click()
                showGenerateDialog = true
              },
              modifier = Modifier.testTag("data_table_generate_rows_button"),
            ) {
              Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = "Generate rows",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (table != null && table.columns.isNotEmpty()) {
        FloatingActionButton(
          onClick = {
            haptics.click()
            editingRow = null
            showRowDialog = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("data_table_add_row_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Add row")
        }
      }
    },
  ) { innerPadding ->
    if (table == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text("Table not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      return@Scaffold
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (table.rows.isNotEmpty()) {
        item(key = "next_row_cursor_card") {
          val clampedCursor = nextRowCursor.coerceIn(1, table.rows.size)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("data_table_cursor_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Next Row Cursor: Row $clampedCursor of ${table.rows.size}",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = "Used by 'Next Row' My Data fills (wraps back to Row 1).",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              TextButton(
                onClick = {
                  haptics.click()
                  onResetRowCursor()
                  onNotifyMessage("Next Row cursor reset to Row 1")
                },
                enabled = clampedCursor > 1,
                modifier = Modifier.heightIn(min = 48.dp).testTag("data_table_reset_cursor_button"),
              ) {
                Text("Reset")
              }
            }
          }
        }
      }

      // Columns editor card
      item(key = "columns_card") {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Columns (${table.columns.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              )
              TextButton(
                onClick = {
                  newColDraft = ""
                  showAddColDialog = true
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("data_table_add_column_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Column")
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              table.columns.forEach { col ->
                val detected = FieldTypeMapper.classifyColumnName(col)
                val chipSuffix =
                  if (detected != FieldType.UNKNOWN) " (${detected.chipLabel})" else ""
                val canRemove = table.columns.size > 1
                InputChip(
                  selected = detected != FieldType.UNKNOWN,
                  enabled = canRemove || detected != FieldType.UNKNOWN,
                  onClick = {
                    if (canRemove) {
                      haptics.tick()
                      onRemoveColumn(col)
                    }
                  },
                  label = {
                    Text(
                      text = "$col$chipSuffix",
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                    )
                  },
                  trailingIcon =
                    if (canRemove) {
                      {
                        Icon(
                          Icons.Filled.Close,
                          contentDescription = "Remove column $col",
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    } else null,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  pasteDraft = ""
                  replaceOnImport = false
                  showPasteCsvDialog = true
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("data_table_paste_csv_button"),
              ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paste CSV / TSV")
              }
              OutlinedButton(
                onClick = {
                  csvPicker.launch(arrayOf("text/csv", "text/plain", "text/*", "*/*"))
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("data_table_import_csv_button"),
              ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import CSV File")
              }
            }
          }
        }
      }

      item(key = "rows_header") {
        Text(
          text = "Rows (${table.rows.size})",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
      }

      if (table.rows.isEmpty()) {
        item(key = "empty_rows") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.TableChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "No rows yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = "Tap + to add a record, paste CSV/TSV rows, import a CSV file, or auto-generate sample rows.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        itemsIndexed(items = table.rows, key = { _, r -> r.id }) { idx, row ->
          val isRevealed = revealedRowIds[row.id] == true
          val hasSecretCol =
            table.columns.any { col ->
              SecretVault.isSecretColumn(table, col) || SecretVault.isEncrypted(row.cells[col])
            }
          val missingCols =
            table.columns.filter { col -> row.cells[col].isNullOrBlank() }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                1.dp,
                if (missingCols.isNotEmpty()) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("table_row_card_$idx"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = "Row ${idx + 1}",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                  if (missingCols.isNotEmpty()) {
                    Text(
                      text = "${missingCols.size} blank",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (hasSecretCol) {
                    IconButton(
                      onClick = { revealedRowIds[row.id] = !isRevealed },
                    ) {
                      Icon(
                        imageVector =
                          if (isRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (isRevealed) "Hide secrets" else "Reveal secrets",
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  IconButton(
                    onClick = {
                      editingRow = row
                      showRowDialog = true
                    },
                  ) {
                    Icon(
                      Icons.Filled.Edit,
                      contentDescription = "Edit row ${idx + 1}",
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  IconButton(onClick = { onDeleteRow(row.id) }) {
                    Icon(
                      Icons.Filled.DeleteOutline,
                      contentDescription = "Delete row ${idx + 1}",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

              table.columns.forEach { col ->
                val raw = row.cells[col].orEmpty()
                val isSecret =
                  SecretVault.isSecretColumn(table, col) || SecretVault.isEncrypted(raw)
                val display =
                  when {
                    raw.isBlank() -> "—"
                    isSecret && !isRevealed -> FieldTypeMapper.maskValue(raw, true)
                    isSecret -> SecretVault.decryptIfEncrypted(raw)
                    else -> raw
                  }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = col,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(108.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = display,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                      if (raw.isBlank()) MaterialTheme.colorScheme.error
                      else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddColDialog) {
    PulseDialog(
      onDismissRequest = { showAddColDialog = false },
      icon = Icons.Filled.Add,
      overline = "Column",
      subtitle = "Maps automatically to known field types",
      title = { Text("Add Column") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = newColDraft,
            onValueChange = { newColDraft = it },
            label = { Text("Column Name") },
            placeholder = { Text("e.g., email, dob, phone, password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          val detected = FieldTypeMapper.classifyColumnName(newColDraft)
          if (newColDraft.isNotBlank() && detected != FieldType.UNKNOWN) {
            Text(
              text = "Maps automatically to: ${detected.label}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      },
      confirmButton = {
        Button(
          enabled = newColDraft.isNotBlank(),
          onClick = {
            onAddColumn(newColDraft.trim())
            showAddColDialog = false
          },
        ) {
          Text("Add")
        }
      },
      dismissButton = { TextButton(onClick = { showAddColDialog = false }) { Text("Cancel") } },
    )
  }

  if (showRowDialog && table != null) {
    val activeRow = editingRow
    val cellDrafts = remember(activeRow?.id, table.columns) {
      mutableStateMapOf<String, String>().apply {
        table.columns.forEach { col ->
          val raw = activeRow?.cells?.get(col).orEmpty()
          val isSecret = SecretVault.isSecretColumn(table, col) || SecretVault.isEncrypted(raw)
          put(col, if (isSecret) SecretVault.decryptIfEncrypted(raw) else raw)
        }
      }
    }
    PulseDialog(
      onDismissRequest = { showRowDialog = false },
      icon = if (activeRow == null) Icons.Filled.Add else Icons.Filled.Edit,
      overline = table.name,
      title = { Text(if (activeRow == null) "Add Row" else "Edit Row") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          table.columns.forEach { col ->
            val isSecret =
              SecretVault.isSecretColumn(table, col) ||
                SecretVault.isEncrypted(activeRow?.cells?.get(col))
            OutlinedTextField(
              value = cellDrafts[col].orEmpty(),
              onValueChange = { cellDrafts[col] = it },
              label = { Text(col) },
              singleLine = true,
              visualTransformation =
                if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            onUpsertRow(activeRow?.id, cellDrafts.toMap())
            showRowDialog = false
          }
        ) {
          Text("Save Row")
        }
      },
      dismissButton = { TextButton(onClick = { showRowDialog = false }) { Text("Cancel") } },
    )
  }

  if (showPasteCsvDialog && table != null) {
    PulseDialog(
      onDismissRequest = { showPasteCsvDialog = false },
      icon = Icons.Filled.ContentPaste,
      overline = "Bulk Import",
      subtitle = "Comma, semicolon, or tab separated",
      title = { Text("Paste CSV / TSV Rows") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Columns: ${table.columns.joinToString(", ")}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = pasteDraft,
            onValueChange = { pasteDraft = it },
            label = { Text("Paste rows (comma, semicolon, or tab separated)") },
            placeholder = { Text(table.columns.joinToString(",")) },
            minLines = 5,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Checkbox(
              checked = replaceOnImport,
              onCheckedChange = { replaceOnImport = it },
            )
            Text("Replace existing rows", style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          enabled = pasteDraft.isNotBlank(),
          onClick = {
            val parsed = CsvTableParser.parseRowsForExistingTable(pasteDraft, table.columns)
            if (parsed.isEmpty()) {
              onNotifyMessage("No valid rows found in pasted text")
            } else {
              onImportRows(parsed, replaceOnImport)
              onNotifyMessage("Added ${parsed.size} row(s)")
              showPasteCsvDialog = false
            }
          },
        ) {
          Text("Import")
        }
      },
      dismissButton = { TextButton(onClick = { showPasteCsvDialog = false }) { Text("Cancel") } },
    )
  }

  if (showGenerateDialog) {
    PulseDialog(
      onDismissRequest = { showGenerateDialog = false },
      icon = Icons.Filled.AutoAwesome,
      overline = "Auto Fill",
      subtitle = "Generate 1–200 sample rows",
      title = { Text("Generate Rows") },
      text = {
        OutlinedTextField(
          value = generateCountDraft,
          onValueChange = { generateCountDraft = it.filter { ch -> ch.isDigit() } },
          label = { Text("Number of rows to generate (1–200)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val count = (generateCountDraft.toIntOrNull() ?: 5).coerceIn(1, 200)
            onGenerateRows(count)
            showGenerateDialog = false
          }
        ) {
          Text("Generate")
        }
      },
      dismissButton = { TextButton(onClick = { showGenerateDialog = false }) { Text("Cancel") } },
    )
  }
}

private fun Context.readTextFromUri(uri: Uri): String =
  contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
