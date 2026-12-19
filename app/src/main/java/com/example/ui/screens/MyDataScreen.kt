package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.data.preferences.DataGroupItem
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.GroupDataWorkspace
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine

private data class UploadedFileCardItem(
  val workspaceId: String,
  val group: DataGroupItem,
)

private sealed interface RenameDataTarget {
  data class Generated(val profileId: String, val currentName: String) : RenameDataTarget

  data class UploadedFile(
    val workspaceId: String,
    val groupId: String,
    val currentName: String,
  ) : RenameDataTarget

  data class Table(val tableId: String, val currentName: String) : RenameDataTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDataScreen(
  defaultProfiles: List<DefaultDataProfile>,
  groupWorkspaces: List<GroupDataWorkspace>,
  dataTables: List<DataTableItem> = emptyList(),
  onGenerateNow: () -> Unit,
  onUploadFileContent: (fileName: String, rawText: String) -> Unit,
  onCreateTable: (name: String, columns: List<String>) -> Unit = { _, _ -> },
  onImportTableCsv: (name: String, rawText: String) -> Unit = { _, _ -> },
  onOpenTable: (tableId: String) -> Unit = {},
  onRenameTable: (tableId: String, newName: String) -> Unit = { _, _ -> },
  onDeleteTable: (tableId: String) -> Unit = {},
  onOpenDefaultProfile: (String) -> Unit,
  onRenameDefaultProfile: (String, String) -> Unit,
  onDeleteDefaultProfile: (String) -> Unit,
  onOpenUploadedFile: (workspaceId: String, groupId: String) -> Unit,
  onRenameUploadedFile: (workspaceId: String, groupId: String, newName: String) -> Unit,
  onDeleteUploadedFile: (workspaceId: String, groupId: String) -> Unit,
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val context = LocalContext.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var showNewTableDialog by remember { mutableStateOf(false) }
  var newTableName by remember { mutableStateOf("") }
  var newTableCols by remember { mutableStateOf("dob, email, phone, password") }
  var newTableCsvDraft by remember { mutableStateOf("") }
  var newTablePasteMode by remember { mutableStateOf(false) }

  val uploadedFiles =
    remember(groupWorkspaces) {
      groupWorkspaces.flatMap { ws ->
        ws.groups.map { grp -> UploadedFileCardItem(workspaceId = ws.id, group = grp) }
      }
    }

  var renameTarget by remember { mutableStateOf<RenameDataTarget?>(null) }
  var renameDraft by remember { mutableStateOf("") }

  val uploadFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        runCatching {
          val resolvedName = resolveDisplayName(context, uri)
          val text =
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          resolvedName to text.orEmpty()
        }
          .onSuccess { (fileName, text) ->
            if (text.isNotBlank()) {
              onUploadFileContent(fileName, text)
            } else {
              onNotifyMessage("Selected file is empty")
            }
          }
          .onFailure { onNotifyMessage("Unable to read selected file") }
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "My Data",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("my_data_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = {
              haptics.click()
              newTableName = ""
              newTableCols = "dob, email, phone, password"
              newTableCsvDraft = ""
              newTablePasteMode = false
              showNewTableDialog = true
            },
            modifier = Modifier.testTag("my_data_new_table_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.TableChart,
              contentDescription = "New Data Table",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = {
              haptics.confirm()
              onGenerateNow()
            },
            modifier = Modifier.testTag("my_data_generate_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = "Generate Data",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          haptics.click()
          uploadFileLauncher.launch(
            arrayOf("text/*", "text/csv", "text/plain", "application/json", "*/*")
          )
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("my_data_upload_fab"),
      ) {
        Icon(
          imageVector = Icons.Filled.UploadFile,
          contentDescription = "Upload file",
        )
      }
    },
  ) { innerPadding ->
    if (defaultProfiles.isEmpty() && uploadedFiles.isEmpty() && dataTables.isEmpty()) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 24.dp)
            .testTag("my_data_empty_state"),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(56.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Dataset,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(14.dp),
              )
            }
            Text(
              text = "No data yet",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
            Text(
              text =
                "Create a Table for multi-row runs, tap generate for a profile, or upload a CSV/text file below.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (dataTables.isNotEmpty()) {
          item(key = "tables_header") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Tables (${dataTables.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(
                onClick = {
                  newTableName = ""
                  newTableCols = "dob, email, phone, password"
                  newTableCsvDraft = ""
                  newTablePasteMode = false
                  showNewTableDialog = true
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Table")
              }
            }
          }
          items(items = dataTables, key = { "tbl_${it.id}" }) { table ->
            val colsPreview = table.columns.joinToString(", ")
            MyDataItemCard(
              title = table.name,
              subtitle = "${table.rows.size} row(s) • ($colsPreview)",
              badge = "Table",
              icon = Icons.Filled.TableChart,
              onClick = { onOpenTable(table.id) },
              onRename = {
                renameTarget = RenameDataTarget.Table(table.id, table.name)
                renameDraft = table.name
              },
              onDelete = { onDeleteTable(table.id) },
              modifier = Modifier.testTag("data_table_card_${table.id}"),
            )
          }
        }

        if (uploadedFiles.isNotEmpty()) {
          item(key = "uploaded_header") {
            Text(
              text = "Uploaded Files (${uploadedFiles.size})",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier =
                Modifier.padding(
                  start = 4.dp,
                  end = 4.dp,
                  top = if (dataTables.isNotEmpty()) 6.dp else 0.dp,
                ),
            )
          }
          items(items = uploadedFiles, key = { "uf_${it.workspaceId}_${it.group.id}" }) { item ->
            val preview =
              item.group.entries.take(2).joinToString(", ") { it.value }.ifBlank { "Tap to add or modify entries" }
            MyDataItemCard(
              title = item.group.name,
              subtitle = "${item.group.entries.size} item(s) • $preview",
              badge = "Uploaded File",
              icon = Icons.Filled.UploadFile,
              onClick = { onOpenUploadedFile(item.workspaceId, item.group.id) },
              onRename = {
                renameTarget =
                  RenameDataTarget.UploadedFile(
                    workspaceId = item.workspaceId,
                    groupId = item.group.id,
                    currentName = item.group.name,
                  )
                renameDraft = item.group.name
              },
              onDelete = { onDeleteUploadedFile(item.workspaceId, item.group.id) },
              modifier = Modifier.testTag("uploaded_file_card_${item.group.id}"),
            )
          }
        }

        if (defaultProfiles.isNotEmpty()) {
          item(key = "generated_header") {
            Text(
              text = "Generated (${defaultProfiles.size})",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier =
                Modifier.padding(
                  start = 4.dp,
                  end = 4.dp,
                  top = if (uploadedFiles.isNotEmpty() || dataTables.isNotEmpty()) 6.dp else 0.dp,
                ),
            )
          }
          items(items = defaultProfiles, key = { "dp_${it.id}" }) { profile ->
            MyDataItemCard(
              title = profile.name,
              subtitle =
                if (profile.fields.isEmpty()) "Empty • Tap to view or add fields"
                else "${profile.fields.size} fields configured",
              badge = "Generated",
              icon = Icons.Filled.AutoAwesome,
              onClick = { onOpenDefaultProfile(profile.id) },
              onRename = {
                renameTarget = RenameDataTarget.Generated(profile.id, profile.name)
                renameDraft = profile.name
              },
              onDelete = { onDeleteDefaultProfile(profile.id) },
              modifier = Modifier.testTag("default_profile_card_${profile.id}"),
            )
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    PulseDialog(
      onDismissRequest = { renameTarget = null },
      icon = Icons.Filled.Edit,
      overline = "Rename",
      title = {
        Text(
          when (target) {
            is RenameDataTarget.Generated -> "Rename Generated Data"
            is RenameDataTarget.UploadedFile -> "Rename Uploaded File"
            is RenameDataTarget.Table -> "Rename Data Table"
          }
        )
      },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          label = { Text("Name") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          enabled = renameDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            when (target) {
              is RenameDataTarget.Generated ->
                onRenameDefaultProfile(target.profileId, renameDraft)
              is RenameDataTarget.UploadedFile ->
                onRenameUploadedFile(target.workspaceId, target.groupId, renameDraft)
              is RenameDataTarget.Table ->
                onRenameTable(target.tableId, renameDraft)
            }
            renameTarget = null
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
    )
  }

  if (showNewTableDialog) {
    PulseDialog(
      onDismissRequest = { showNewTableDialog = false },
      icon = Icons.Filled.TableChart,
      overline = "Data Table",
      subtitle = "Define columns or paste CSV / TSV rows",
      title = { Text("Create Data Table") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = newTableName,
            onValueChange = { newTableName = it },
            label = { Text("Table Name") },
            placeholder = { Text("e.g., Signups") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("new_table_name_input"),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!newTablePasteMode) {
              FilledTonalButton(
                onClick = { newTablePasteMode = false },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) { Text("Columns", maxLines = 1) }
              OutlinedButton(
                onClick = { newTablePasteMode = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paste CSV", maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = { newTablePasteMode = false },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) { Text("Columns", maxLines = 1) }
              FilledTonalButton(
                onClick = { newTablePasteMode = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paste CSV", maxLines = 1)
              }
            }
          }
          if (!newTablePasteMode) {
            OutlinedTextField(
              value = newTableCols,
              onValueChange = { newTableCols = it },
              label = { Text("Columns (comma separated)") },
              placeholder = { Text("dob, email, phone, password") },
              singleLine = false,
              minLines = 2,
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            OutlinedTextField(
              value = newTableCsvDraft,
              onValueChange = { newTableCsvDraft = it },
              label = { Text("Paste CSV / TSV (first row = headers)") },
              placeholder = { Text("dob,email,phone\n1995-04-10,a@example.com,5550101") },
              minLines = 4,
              maxLines = 8,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            val cleanName = newTableName.trim().ifBlank { "Signups" }
            if (newTablePasteMode) {
              if (newTableCsvDraft.isBlank()) {
                onNotifyMessage("Paste CSV or TSV rows first")
                return@Button
              }
              onImportTableCsv(cleanName, newTableCsvDraft)
            } else {
              val cols = newTableCols.split(',').map { it.trim() }.filter { it.isNotBlank() }
              onCreateTable(cleanName, cols)
            }
            showNewTableDialog = false
          },
          modifier = Modifier.testTag("new_table_confirm_button"),
        ) {
          Text(if (newTablePasteMode) "Import Table" else "Create")
        }
      },
      dismissButton = { TextButton(onClick = { showNewTableDialog = false }) { Text("Cancel") } },
    )
  }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
  runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
      ?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) {
            val name = cursor.getString(idx)
            if (!name.isNullOrBlank()) return name
          }
        }
      }
  }
  return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "Uploaded File"
}

@Composable
private fun MyDataItemCard(
  title: String,
  subtitle: String,
  badge: String,
  icon: ImageVector,
  onClick: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  var showCardMenu by remember { mutableStateOf(false) }

  PhysicsPressableCard(
    onClick = onClick,
    modifier = modifier,
    contentPadding = PaddingValues(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(10.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = badge,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box {
        IconButton(
          onClick = {
            haptics.click()
            showCardMenu = true
          }
        ) {
          Icon(Icons.Filled.MoreVert, contentDescription = "Options for $title")
        }
        DropdownMenu(
          expanded = showCardMenu,
          onDismissRequest = { showCardMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
            onClick = {
              showCardMenu = false
              onRename()
            },
          )
          DropdownMenuItem(
            text = { Text("Delete") },
            leadingIcon = {
              Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
            },
            onClick = {
              showCardMenu = false
              onDelete()
            },
          )
        }
      }
    }
  }
}
