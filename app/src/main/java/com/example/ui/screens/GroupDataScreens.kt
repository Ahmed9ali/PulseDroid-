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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DataGroupItem
import com.example.data.preferences.GroupDataEntry
import com.example.data.preferences.GroupDataWorkspace
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupWorkspaceScreen(
  workspace: GroupDataWorkspace?,
  onCreateGroup: (String) -> Unit,
  onRenameGroup: (String, String) -> Unit,
  onDeleteGroup: (String) -> Unit,
  onOpenGroup: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var showCreateGroupDialog by rememberSaveable { mutableStateOf(false) }
  var groupNameDraft by rememberSaveable { mutableStateOf("") }
  var renameGroupTarget by remember { mutableStateOf<DataGroupItem?>(null) }
  var renameDraft by remember { mutableStateOf("") }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = workspace?.name ?: "Group Data",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("group_workspace_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    floatingActionButton = {
      if (workspace != null) {
        FloatingActionButton(
          onClick = {
            haptics.click()
            groupNameDraft = ""
            showCreateGroupDialog = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("group_workspace_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Create Group")
        }
      }
    },
  ) { innerPadding ->
    val groups = workspace?.groups.orEmpty()
    if (groups.isEmpty()) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 24.dp)
            .testTag("group_workspace_empty_state"),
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
              color = MaterialTheme.colorScheme.tertiaryContainer,
              modifier = Modifier.size(54.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(13.dp),
              )
            }
            Text(
              text = "No groups created yet",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Tap the + button below to create a group such as Phone Number.",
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
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(items = groups, key = { it.id }) { group ->
          var showMenu by remember { mutableStateOf(false) }
          PhysicsPressableCard(
            onClick = { onOpenGroup(group.id) },
            modifier = Modifier.testTag("group_card_${group.id}"),
            contentPadding = PaddingValues(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Phone,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.padding(10.dp),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = group.name,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val preview =
                  group.entries.take(2).joinToString(", ") { it.value }.ifBlank { "Tap to upload or type entries" }
                Text(
                  text = "${group.entries.size} item(s) • $preview",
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
                    showMenu = true
                  }
                ) {
                  Icon(Icons.Filled.MoreVert, contentDescription = "Group options")
                }
                DropdownMenu(
                  expanded = showMenu,
                  onDismissRequest = { showMenu = false },
                ) {
                  DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = {
                      showMenu = false
                      renameGroupTarget = group
                      renameDraft = group.name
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
                      showMenu = false
                      onDeleteGroup(group.id)
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateGroupDialog) {
    PulseDialog(
      onDismissRequest = { showCreateGroupDialog = false },
      icon = Icons.Filled.Groups,
      overline = "New Group",
      modifier = Modifier.testTag("create_group_dialog"),
      title = { Text("Create Group") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Name this group (e.g., Phone Number) and save.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = groupNameDraft,
            onValueChange = { groupNameDraft = it },
            label = { Text("Group Name") },
            placeholder = { Text("Phone Number") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("group_name_input"),
          )
          SuggestionChip(
            onClick = {
              haptics.tick()
              groupNameDraft = "Phone Number"
            },
            label = { Text("Phone Number") },
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            val clean = groupNameDraft.trim().ifBlank { "Phone Number" }
            showCreateGroupDialog = false
            onCreateGroup(clean)
          },
          modifier = Modifier.testTag("save_group_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateGroupDialog = false }) { Text("Cancel") }
      },
    )
  }

  renameGroupTarget?.let { target ->
    PulseDialog(
      onDismissRequest = { renameGroupTarget = null },
      icon = Icons.Filled.Edit,
      overline = "Rename",
      title = { Text("Rename Group") },
      text = {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          label = { Text("Group Name") },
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
            onRenameGroup(target.id, renameDraft)
            renameGroupTarget = null
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = { TextButton(onClick = { renameGroupTarget = null }) { Text("Cancel") } },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEntriesDetailScreen(
  group: DataGroupItem?,
  onAddEntries: (List<Pair<String, String>>) -> Unit,
  onUpdateEntry: (entryId: String, value: String, label: String) -> Unit,
  onToggleEntryEnabled: (entryId: String) -> Unit,
  onMoveEntry: (entryId: String, delta: Int) -> Unit,
  onDeleteEntry: (entryId: String) -> Unit,
  onDeduplicate: () -> Unit,
  onSort: () -> Unit,
  onClearAll: () -> Unit,
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val context = LocalContext.current
  @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var showTopMoreMenu by remember { mutableStateOf(false) }
  var fabExpanded by rememberSaveable { mutableStateOf(false) }
  BackHandler(enabled = fabExpanded) { fabExpanded = false }

  var showManualDialog by rememberSaveable { mutableStateOf(false) }
  var manualValueDraft by rememberSaveable { mutableStateOf("") }
  var manualLabelDraft by rememberSaveable { mutableStateOf("") }

  var showUploadDialog by rememberSaveable { mutableStateOf(false) }
  var bulkPasteDraft by rememberSaveable { mutableStateOf("") }

  var editingEntry by remember { mutableStateOf<GroupDataEntry?>(null) }
  var editValueDraft by remember { mutableStateOf("") }
  var editLabelDraft by remember { mutableStateOf("") }

  val uploadFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
          .onSuccess { text ->
            val parsed = parseBulkGroupValues(text.orEmpty())
            if (parsed.isNotEmpty()) {
              onAddEntries(parsed)
              showUploadDialog = false
            } else {
              onNotifyMessage("No entries found in selected file")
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
        title = group?.name ?: "Group",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("group_detail_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          Box {
            IconButton(
              onClick = {
                haptics.click()
                showTopMoreMenu = true
              },
              modifier = Modifier.testTag("group_detail_more_button"),
            ) {
              Icon(Icons.Filled.MoreVert, contentDescription = "Group modification options")
            }
            DropdownMenu(
              expanded = showTopMoreMenu,
              onDismissRequest = { showTopMoreMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Sort A–Z") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                onClick = {
                  showTopMoreMenu = false
                  onSort()
                },
              )
              DropdownMenuItem(
                text = { Text("Remove Duplicates") },
                leadingIcon = { Icon(Icons.Filled.FilterListOff, contentDescription = null) },
                onClick = {
                  showTopMoreMenu = false
                  onDeduplicate()
                },
              )
              DropdownMenuItem(
                text = { Text("Copy All Active") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = {
                  showTopMoreMenu = false
                  val active =
                    group?.entries.orEmpty().filter { it.isEnabled }.joinToString("\n") { it.value }
                  if (active.isNotBlank()) {
                    clipboard.setText(AnnotatedString(active))
                    onNotifyMessage("Copied all active entries")
                  } else {
                    onNotifyMessage("No active entries to copy")
                  }
                },
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              DropdownMenuItem(
                text = { Text("Clear All") },
                leadingIcon = {
                  Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  showTopMoreMenu = false
                  onClearAll()
                },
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
                bulkPasteDraft = ""
                showUploadDialog = true
              },
              icon = { Icon(Icons.Filled.UploadFile, contentDescription = null) },
              text = { Text("Upload") },
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.testTag("group_upload_button"),
            )
            ExtendedFloatingActionButton(
              onClick = {
                haptics.click()
                fabExpanded = false
                manualValueDraft = ""
                manualLabelDraft = ""
                showManualDialog = true
              },
              icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
              text = { Text("Manual") },
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.testTag("group_manual_add_button"),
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
          modifier = Modifier.testTag("group_detail_fab"),
        ) {
          Icon(
            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
            contentDescription = if (fabExpanded) "Close options" else "Add entries",
          )
        }
      }
    },
  ) { innerPadding ->
    val entries = group?.entries.orEmpty()
    Box(modifier = Modifier.fillMaxSize()) {
      if (entries.isEmpty()) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .padding(innerPadding)
              .padding(horizontal = 24.dp)
              .testTag("group_detail_empty_state"),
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
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(54.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.FolderOpen,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.padding(13.dp),
                )
              }
              Text(
                text = "No entries in ${group?.name ?: "group"} yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
              )
              Text(
                text = "Tap the + button below to choose Upload for a file or pasted list, or Manual to type entries one by one.",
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
          contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          itemsIndexed(items = entries, key = { _, e -> e.id }) { index, entry ->
            var showEntryMenu by remember { mutableStateOf(false) }
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .alpha(if (entry.isEnabled) 1f else 0.55f)
                  .testTag("group_entry_${entry.id}"),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text =
                      "#${index + 1}" +
                        (if (entry.label.isNotBlank()) " • ${entry.label}" else "") +
                        (if (!entry.isEnabled) " • Disabled" else ""),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color =
                      if (entry.isEnabled) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(
                    onClick = {
                      haptics.click()
                      editingEntry = entry
                      editValueDraft = entry.value
                      editLabelDraft = entry.label
                    }
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${entry.value}")
                  }
                  IconButton(
                    onClick = {
                      haptics.confirm()
                      clipboard.setText(AnnotatedString(entry.value))
                      onNotifyMessage("Copied ${entry.value}")
                    }
                  ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy ${entry.value}")
                  }
                  Box {
                    IconButton(
                      onClick = {
                        haptics.click()
                        showEntryMenu = true
                      }
                    ) {
                      Icon(Icons.Filled.MoreVert, contentDescription = "More entry options")
                    }
                    DropdownMenu(
                      expanded = showEntryMenu,
                      onDismissRequest = { showEntryMenu = false },
                    ) {
                      DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                          showEntryMenu = false
                          editingEntry = entry
                          editValueDraft = entry.value
                          editLabelDraft = entry.label
                        },
                      )
                      DropdownMenuItem(
                        text = { Text("Copy") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                          showEntryMenu = false
                          clipboard.setText(AnnotatedString(entry.value))
                          onNotifyMessage("Copied ${entry.value}")
                        },
                      )
                      if (index > 0) {
                        DropdownMenuItem(
                          text = { Text("Move Up") },
                          leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                          onClick = {
                            showEntryMenu = false
                            onMoveEntry(entry.id, -1)
                          },
                        )
                      }
                      if (index < entries.lastIndex) {
                        DropdownMenuItem(
                          text = { Text("Move Down") },
                          leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                          onClick = {
                            showEntryMenu = false
                            onMoveEntry(entry.id, 1)
                          },
                        )
                      }
                      DropdownMenuItem(
                        text = { Text(if (entry.isEnabled) "Disable" else "Enable") },
                        leadingIcon = {
                          Icon(
                            if (entry.isEnabled) Icons.Filled.Block
                            else Icons.Filled.CheckCircleOutline,
                            contentDescription = null,
                          )
                        },
                        onClick = {
                          showEntryMenu = false
                          onToggleEntryEnabled(entry.id)
                        },
                      )
                      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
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
                          showEntryMenu = false
                          onDeleteEntry(entry.id)
                        },
                      )
                    }
                  }
                }
                Text(
                  text = entry.value,
                  style =
                    MaterialTheme.typography.bodyLarge.copy(
                      fontWeight = FontWeight.Medium,
                      textDecoration =
                        if (entry.isEnabled) TextDecoration.None else TextDecoration.LineThrough,
                    ),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
                )
              }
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

  if (showManualDialog) {
    PulseDialog(
      onDismissRequest = { showManualDialog = false },
      icon = Icons.Filled.Add,
      overline = "Add Values",
      subtitle = "One per line to add multiple",
      modifier = Modifier.testTag("manual_entry_dialog"),
      title = { Text("Add to ${group?.name ?: "Group"}") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = manualValueDraft,
            onValueChange = { manualValueDraft = it },
            label = { Text("Number or Value(s)") },
            placeholder = { Text("+1 415 555 0199 (one per line for multiple)") },
            minLines = 1,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("manual_entry_value_input"),
          )
          OutlinedTextField(
            value = manualLabelDraft,
            onValueChange = { manualLabelDraft = it },
            label = { Text("Label (optional)") },
            placeholder = { Text("e.g., Primary, Work") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = manualValueDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            val items = parseBulkGroupValues(manualValueDraft, manualLabelDraft)
            if (items.isNotEmpty()) {
              onAddEntries(items)
            }
            showManualDialog = false
          },
          modifier = Modifier.testTag("save_manual_entry_button"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showManualDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showUploadDialog) {
    PulseDialog(
      onDismissRequest = { showUploadDialog = false },
      icon = Icons.Filled.UploadFile,
      overline = "Import",
      subtitle = "Choose a file or paste values",
      title = { Text("Upload to ${group?.name ?: "Group"}") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = { uploadFileLauncher.launch(arrayOf("text/*", "text/csv", "text/plain")) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Choose File (.txt / .csv)")
          }
          OutlinedTextField(
            value = bulkPasteDraft,
            onValueChange = { bulkPasteDraft = it },
            label = { Text("Or Paste Numbers (line or comma separated)") },
            placeholder = { Text("+14155550101\n+14155550102") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = bulkPasteDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            val parsed = parseBulkGroupValues(bulkPasteDraft)
            if (parsed.isNotEmpty()) {
              onAddEntries(parsed)
            }
            showUploadDialog = false
          },
        ) {
          Text("Import")
        }
      },
      dismissButton = {
        TextButton(onClick = { showUploadDialog = false }) { Text("Cancel") }
      },
    )
  }

  editingEntry?.let { entry ->
    PulseDialog(
      onDismissRequest = { editingEntry = null },
      icon = Icons.Filled.Edit,
      overline = "Entry",
      title = { Text("Edit Entry") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = editValueDraft,
            onValueChange = { editValueDraft = it },
            label = { Text("Value") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = editLabelDraft,
            onValueChange = { editLabelDraft = it },
            label = { Text("Label (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = editValueDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            onUpdateEntry(entry.id, editValueDraft, editLabelDraft)
            editingEntry = null
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingEntry = null }) { Text("Cancel") }
      },
    )
  }
}

private fun parseBulkGroupValues(raw: String, defaultLabel: String = ""): List<Pair<String, String>> =
  raw
    .split('\n', ',', ';')
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .map { it to defaultLabel.trim() }
