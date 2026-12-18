package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.GroupDataWorkspace
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDataScreen(
  defaultProfiles: List<DefaultDataProfile>,
  groupWorkspaces: List<GroupDataWorkspace>,
  onOpenDefaultProfile: (String) -> Unit,
  onOpenGroupWorkspace: (String) -> Unit,
  onCreateDefaultProfile: (String) -> Unit,
  onRenameDefaultProfile: (String, String) -> Unit,
  onDeleteDefaultProfile: (String) -> Unit,
  onCreateGroupWorkspace: (String) -> Unit,
  onRenameGroupWorkspace: (String, String) -> Unit,
  onDeleteGroupWorkspace: (String) -> Unit,
  onExportJson: () -> String,
  onImportJson: (String) -> Unit,
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val context = LocalContext.current
  @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var showMoreMenu by remember { mutableStateOf(false) }
  var fabExpanded by rememberSaveable { mutableStateOf(false) }
  BackHandler(enabled = fabExpanded) { fabExpanded = false }
  var showCreateDefaultDialog by rememberSaveable { mutableStateOf(false) }
  var defaultNameDraft by rememberSaveable { mutableStateOf("") }
  var showCreateGroupDialog by rememberSaveable { mutableStateOf(false) }
  var groupNameDraft by rememberSaveable { mutableStateOf("") }

  var renameTarget by remember { mutableStateOf<Pair<Boolean, Pair<String, String>>?>(null) }
  var renameDraft by remember { mutableStateOf("") }

  var showImportDialog by rememberSaveable { mutableStateOf(false) }
  var importJsonDraft by rememberSaveable { mutableStateOf("") }
  var showExportDialog by rememberSaveable { mutableStateOf(false) }
  var exportPreviewJson by remember { mutableStateOf("") }

  val importFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
          .onSuccess { text ->
            if (!text.isNullOrBlank()) {
              onImportJson(text)
              showImportDialog = false
            } else {
              onNotifyMessage("Selected file is empty")
            }
          }
          .onFailure { onNotifyMessage("Unable to read selected file") }
      }
    }

  val exportFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri: Uri? ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
            it.write(onExportJson())
          }
        }
          .onSuccess {
            showExportDialog = false
            onNotifyMessage("Exported My Data JSON")
          }
          .onFailure { onNotifyMessage("Unable to write export file") }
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
          Box {
            IconButton(
              onClick = {
                haptics.click()
                showMoreMenu = true
              },
              modifier = Modifier.testTag("my_data_more_button"),
            ) {
              Icon(Icons.Filled.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(
              expanded = showMoreMenu,
              onDismissRequest = { showMoreMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Import") },
                leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                onClick = {
                  haptics.click()
                  showMoreMenu = false
                  importJsonDraft = ""
                  showImportDialog = true
                },
                modifier = Modifier.testTag("my_data_import_option"),
              )
              DropdownMenuItem(
                text = { Text("Export") },
                leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                onClick = {
                  haptics.click()
                  showMoreMenu = false
                  exportPreviewJson = onExportJson()
                  showExportDialog = true
                },
                modifier = Modifier.testTag("my_data_export_option"),
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AnimatedVisibility(
          visible = fabExpanded,
          enter = fadeIn() + slideInVertically { it / 2 },
          exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
          Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ExtendedFloatingActionButton(
              onClick = {
                haptics.click()
                fabExpanded = false
                defaultNameDraft = ""
                showCreateDefaultDialog = true
              },
              icon = { Icon(Icons.Filled.Badge, contentDescription = null) },
              text = { Text("Default Data") },
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.testTag("my_data_option_default"),
            )
            ExtendedFloatingActionButton(
              onClick = {
                haptics.click()
                fabExpanded = false
                groupNameDraft = ""
                showCreateGroupDialog = true
              },
              icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
              text = { Text("Group Data") },
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.testTag("my_data_option_group"),
            )
          }
        }
        FloatingActionButton(
          onClick = {
            haptics.click()
            fabExpanded = !fabExpanded
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("my_data_fab"),
        ) {
          Icon(
            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
            contentDescription = if (fabExpanded) "Close options" else "Create Data",
          )
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      if (defaultProfiles.isEmpty() && groupWorkspaces.isEmpty()) {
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
                text = "No data sets yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
              )
              Text(
                text =
                  "Tap the + button below to create Default Data profiles or Group Data collections for your macros.",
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
          if (defaultProfiles.isNotEmpty()) {
            item(key = "default_header") {
              Text(
                text = "Default Data (${defaultProfiles.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
              )
            }
            items(items = defaultProfiles, key = { "dp_${it.id}" }) { profile ->
              MyDataItemCard(
                title = profile.name,
                subtitle =
                  if (profile.fields.isEmpty()) "Empty • Tap to generate or add fields"
                  else "${profile.fields.size} fields configured",
                badge = "Default Data",
                icon = Icons.Filled.Badge,
                onClick = { onOpenDefaultProfile(profile.id) },
                onRename = {
                  renameTarget = true to (profile.id to profile.name)
                  renameDraft = profile.name
                },
                onDelete = { onDeleteDefaultProfile(profile.id) },
                modifier = Modifier.testTag("default_profile_card_${profile.id}"),
              )
            }
          }

          if (groupWorkspaces.isNotEmpty()) {
            item(key = "group_header") {
              Text(
                text = "Group Data (${groupWorkspaces.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
              )
            }
            items(items = groupWorkspaces, key = { "gw_${it.id}" }) { workspace ->
              val totalEntries = workspace.groups.sumOf { it.entries.size }
              MyDataItemCard(
                title = workspace.name,
                subtitle =
                  if (workspace.groups.isEmpty()) "No groups yet • Tap to open"
                  else "${workspace.groups.size} group(s) • $totalEntries item(s)",
                badge = "Group Data",
                icon = Icons.Filled.Groups,
                onClick = { onOpenGroupWorkspace(workspace.id) },
                onRename = {
                  renameTarget = false to (workspace.id to workspace.name)
                  renameDraft = workspace.name
                },
                onDelete = { onDeleteGroupWorkspace(workspace.id) },
                modifier = Modifier.testTag("group_workspace_card_${workspace.id}"),
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = fabExpanded,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.34f))
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { fabExpanded = false },
              )
        )
      }
    }
  }

  if (showCreateDefaultDialog) {
    AlertDialog(
      onDismissRequest = { showCreateDefaultDialog = false },
      modifier = Modifier.testTag("create_default_data_dialog"),
      title = { Text("New Default Data") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Enter a name for this default data profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = defaultNameDraft,
            onValueChange = { defaultNameDraft = it },
            label = { Text("Default Data Name") },
            placeholder = { Text("e.g., Signup Profile") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("default_data_name_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            val clean = defaultNameDraft.trim().ifBlank { "Default Profile" }
            showCreateDefaultDialog = false
            onCreateDefaultProfile(clean)
          },
          modifier = Modifier.testTag("confirm_default_data_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDefaultDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showCreateGroupDialog) {
    AlertDialog(
      onDismissRequest = { showCreateGroupDialog = false },
      modifier = Modifier.testTag("create_group_workspace_dialog"),
      title = { Text("New Group Data") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Enter a name for your group data workspace.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = groupNameDraft,
            onValueChange = { groupNameDraft = it },
            label = { Text("Group Data Name") },
            placeholder = { Text("e.g., Contact Lists") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("group_workspace_name_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            val clean = groupNameDraft.trim().ifBlank { "Group Data" }
            showCreateGroupDialog = false
            onCreateGroupWorkspace(clean)
          },
          modifier = Modifier.testTag("confirm_group_workspace_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateGroupDialog = false }) { Text("Cancel") }
      },
    )
  }

  renameTarget?.let { (isDefault, idAndName) ->
    val targetId = idAndName.first
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text(if (isDefault) "Rename Default Data" else "Rename Group Data") },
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
            if (isDefault) onRenameDefaultProfile(targetId, renameDraft)
            else onRenameGroupWorkspace(targetId, renameDraft)
            renameTarget = null
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
    )
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import My Data") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.FileDownload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Choose JSON File")
          }
          OutlinedTextField(
            value = importJsonDraft,
            onValueChange = { importJsonDraft = it },
            label = { Text("Or Paste Backup JSON") },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = importJsonDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            onImportJson(importJsonDraft)
            showImportDialog = false
          },
        ) {
          Text("Import")
        }
      },
      dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
    )
  }

  if (showExportDialog) {
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      title = { Text("Export My Data") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text =
              "Export ${defaultProfiles.size} default profile(s) and ${groupWorkspaces.size} group collection(s).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = { exportFileLauncher.launch("pulsemacro_my_data.json") },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.FileUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save JSON File")
          }
          OutlinedButton(
            onClick = {
              clipboard.setText(AnnotatedString(exportPreviewJson))
              showExportDialog = false
              onNotifyMessage("Copied My Data JSON to clipboard")
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Copy JSON")
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showExportDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun MyDataItemCard(
  title: String,
  subtitle: String,
  badge: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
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
