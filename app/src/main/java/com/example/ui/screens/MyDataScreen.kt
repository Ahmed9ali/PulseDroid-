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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.preferences.DataGroupItem
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.GroupDataWorkspace
import com.example.ui.components.PhysicsPressableCard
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDataScreen(
  defaultProfiles: List<DefaultDataProfile>,
  groupWorkspaces: List<GroupDataWorkspace>,
  onGenerateNow: () -> Unit,
  onUploadFileContent: (fileName: String, rawText: String) -> Unit,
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
    if (defaultProfiles.isEmpty() && uploadedFiles.isEmpty()) {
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
                "Tap the generate icon in the top bar to create profile data, or tap the upload button below to upload a file and modify its entries.",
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
        if (uploadedFiles.isNotEmpty()) {
          item(key = "uploaded_header") {
            Text(
              text = "Uploaded Files (${uploadedFiles.size})",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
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
                  top = if (uploadedFiles.isNotEmpty()) 6.dp else 0.dp,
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
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = {
        Text(
          when (target) {
            is RenameDataTarget.Generated -> "Rename Generated Data"
            is RenameDataTarget.UploadedFile -> "Rename Uploaded File"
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
