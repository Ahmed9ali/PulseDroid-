package com.example.ui.components

import android.content.Intent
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Widgets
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
import com.example.data.preferences.HomeWidgetTileItem
import com.example.data.preferences.NotificationBarConfig
import com.example.data.preferences.RemoteCommandItem
import com.example.data.preferences.RemoteControlConfig
import com.example.data.preferences.SharedSceneItem
import com.example.domain.model.Macro
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationBarSheet(
  config: NotificationBarConfig,
  macros: List<Macro>,
  onUpdateConfig: (ongoing: Boolean?, compact: Boolean?, quickButtons: Boolean?) -> Unit,
  onAddSlot: (label: String, macroName: String) -> Unit,
  onToggleSlot: (id: String, enabled: Boolean) -> Unit,
  onDeleteSlot: (id: String) -> Unit,
  onPreviewNotification: () -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var slotLabel by remember { mutableStateOf("") }
  var macroName by remember { mutableStateOf(macros.firstOrNull()?.name ?: "") }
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
      SheetTitleRow(
        title = "Notification Bar Options",
        subtitle = "Customize persistent tray layout & quick-action buttons",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          NotificationOptionToggleRow(
            title = "Persistent Status Banner",
            subtitle = "Keep armed engine status pinned in shade",
            checked = config.showOngoingBanner,
            onCheckedChange = { onUpdateConfig(it, null, null) },
          )
          NotificationOptionToggleRow(
            title = "Compact Action Strip",
            subtitle = "Use denser layout for 3+ shortcut buttons",
            checked = config.compactStyle,
            onCheckedChange = { onUpdateConfig(null, it, null) },
          )
          NotificationOptionToggleRow(
            title = "Show Quick Trigger Buttons",
            subtitle = "Attach clickable macro buttons to notification",
            checked = config.showQuickButtons,
            onCheckedChange = { onUpdateConfig(null, null, it) },
          )
          FilledTonalButton(
            onClick = {
              haptics.confirm()
              onPreviewNotification()
              statusNote = "Sent preview notification to the system tray."
            },
            modifier = Modifier.fillMaxWidth().testTag("preview_notif_bar_button"),
          ) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Post Test Notification Bar")
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Pin Shortcut Button", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = slotLabel,
            onValueChange = { slotLabel = it },
            label = { Text("Button Label") },
            placeholder = { Text("e.g., Quiet Focus") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = macroName,
            onValueChange = { macroName = it },
            label = { Text("Target Macro Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              haptics.confirm()
              val label = slotLabel.trim().ifBlank { "Quick Trigger" }
              onAddSlot(slotLabel, macroName)
              statusNote = "Pinned \"$label\" to notification bar."
              slotLabel = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Notification Button")
          }
        }
      }

      config.slots.forEach { slot ->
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
            Column(modifier = Modifier.weight(1f)) {
              Text(
                slot.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "Runs: ${slot.macroName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            PhysicsSwitch(checked = slot.isEnabled, onCheckedChange = { onToggleSlot(slot.id, it) })
            IconButton(
              onClick = {
                haptics.reject()
                onDeleteSlot(slot.id)
              }
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${slot.label}", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
private fun NotificationOptionToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PhysicsSwitch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteControlSheet(
  config: RemoteControlConfig,
  macros: List<Macro>,
  onToggleEnabled: (Boolean) -> Unit,
  onTogglePin: (Boolean) -> Unit,
  onRegenerateToken: () -> Unit,
  onAddCommand: (name: String, key: String, macroName: String) -> Unit,
  onTriggerCommand: (RemoteCommandItem) -> Unit,
  onDeleteCommand: (id: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
  var cmdName by remember { mutableStateOf("") }
  var cmdKey by remember { mutableStateOf("") }
  var targetMacro by remember { mutableStateOf(macros.firstOrNull()?.name ?: "") }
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
      SheetTitleRow(
        title = "Remote Control",
        subtitle = "Trigger macros remotely via signed webhook commands",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          NotificationOptionToggleRow(
            title = "Remote Webhook Listener",
            subtitle = "Accept remote trigger links using device token",
            checked = config.isEnabled,
            onCheckedChange = onToggleEnabled,
          )
          NotificationOptionToggleRow(
            title = "Require Security Token",
            subtitle = "Verify device token header on incoming trigger",
            checked = config.requirePin,
            onCheckedChange = onTogglePin,
          )
          Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.SettingsRemote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text("Device Token", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(config.deviceToken, style = CodeTextStyle, color = MaterialTheme.colorScheme.onSurface)
              }
              IconButton(
                onClick = {
                  haptics.click()
                  clipboard.setText(AnnotatedString("${config.endpointUrl}?token=${config.deviceToken}"))
                  statusNote = "Copied endpoint URL with token to clipboard."
                }
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Endpoint URL")
              }
              IconButton(
                onClick = {
                  haptics.click()
                  onRegenerateToken()
                  statusNote = "Rotated remote device token."
                }
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Rotate Token")
              }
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
          Text("New Remote Command", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = cmdName,
            onValueChange = { cmdName = it },
            label = { Text("Command Title") },
            placeholder = { Text("e.g., Lock & Mute") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = cmdKey,
            onValueChange = { cmdKey = it },
            label = { Text("Slug Key") },
            placeholder = { Text("e.g., lock_mute") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = targetMacro,
            onValueChange = { targetMacro = it },
            label = { Text("Macro Name to Execute") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              haptics.confirm()
              val label = cmdName.trim().ifBlank { "Remote Trigger" }
              onAddCommand(cmdName, cmdKey, targetMacro)
              statusNote = "Created remote command \"$label\"."
              cmdName = ""
              cmdKey = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Create Remote Command")
          }
        }
      }

      config.commands.forEach { cmd ->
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
            Column(modifier = Modifier.weight(1f)) {
              Text(cmd.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text(
                text = "Key: ${cmd.commandKey} -> ${cmd.targetMacroName} (${cmd.triggerCount} runs)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = {
                haptics.confirm()
                onTriggerCommand(cmd)
                statusNote = "Triggered remote command \"${cmd.name}\"."
              }
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = "Test ${cmd.name}", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(
              onClick = {
                haptics.reject()
                onDeleteCommand(cmd.id)
              }
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${cmd.name}", tint = MaterialTheme.colorScheme.error)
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
fun WidgetsSheet(
  tiles: List<HomeWidgetTileItem>,
  macros: List<Macro>,
  onAddTile: (title: String, macroName: String, styleLabel: String) -> Unit,
  onToggleTile: (id: String, enabled: Boolean) -> Unit,
  onTriggerTile: (HomeWidgetTileItem) -> Unit,
  onDeleteTile: (id: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var tileTitle by remember { mutableStateOf("") }
  var macroName by remember { mutableStateOf(macros.firstOrNull()?.name ?: "") }
  var styleLabel by remember { mutableStateOf("Square Tile") }
  var statusNote by remember { mutableStateOf<String?>(null) }
  val styles = listOf("Square Tile", "Compact Pill", "Status Meter")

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
      SheetTitleRow(
        title = "Widgets",
        subtitle = "Configure quick-launch home widget tiles & tap to test",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Add Widget Tile", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = tileTitle,
            onValueChange = { tileTitle = it },
            label = { Text("Widget Title") },
            placeholder = { Text("e.g., Work Toggle") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = macroName,
            onValueChange = { macroName = it },
            label = { Text("Linked Macro Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          ExpressiveConnectedFilterGroup(
            items = styles,
            selectedItem = styleLabel,
            labelProvider = { it },
            onSelect = { styleLabel = it },
          )
          Button(
            onClick = {
              haptics.confirm()
              val label = tileTitle.trim().ifBlank { "Macro Tile" }
              onAddTile(tileTitle, macroName, styleLabel)
              statusNote = "Created widget tile \"$label\"."
              tileTitle = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Create Widget Tile")
          }
        }
      }

      tiles.forEach { tile ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  tile.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${tile.styleLabel} • ${tile.macroName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              PhysicsSwitch(checked = tile.isEnabled, onCheckedChange = { onToggleTile(tile.id, it) })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  haptics.confirm()
                  onTriggerTile(tile)
                  statusNote = "Launched widget tile \"${tile.title}\"."
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Launch Tile", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              IconButton(
                onClick = {
                  haptics.reject()
                  onDeleteTile(tile.id)
                }
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${tile.title}", tint = MaterialTheme.colorScheme.error)
              }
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
fun SharedScenesSheet(
  scenes: List<SharedSceneItem>,
  macros: List<Macro>,
  onInstallScene: (SharedSceneItem) -> Unit,
  onRunScenePreview: (SharedSceneItem) -> Unit,
  onShareMacroAsScene: (Macro) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var statusNote by remember { mutableStateOf<String?>(null) }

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
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SheetTitleRow(
        title = "Shared Scenes",
        subtitle = "Install ready-made automation scenes or share yours",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      macros.firstOrNull()?.let { latestMacro ->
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
            Column(modifier = Modifier.weight(1f)) {
              Text("Share \"${latestMacro.name}\"", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text("Publish to Shared Scenes & export blueprint", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
              onClick = {
                haptics.confirm()
                onShareMacroAsScene(latestMacro)
                statusNote = "Published \"${latestMacro.name}\" to Shared Scenes."
                val share =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "PulseDroid Scene: ${latestMacro.name}")
                    putExtra(Intent.EXTRA_TEXT, "${latestMacro.name}: ${latestMacro.description}")
                  }
                runCatching { context.startActivity(Intent.createChooser(share, "Share Scene")) }
              }
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share")
            }
          }
        }
      }

      scenes.forEach { scene ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(scene.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text("${scene.author} • ${scene.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              }
              if (scene.isInstalled) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Installed", tint = MaterialTheme.colorScheme.primary)
              }
            }
            Text(scene.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  haptics.click()
                  onRunScenePreview(scene)
                  statusNote = "Running preview of \"${scene.title}\"."
                },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Preview")
              }
              Button(
                onClick = {
                  haptics.confirm()
                  onInstallScene(scene)
                  statusNote = "Installed \"${scene.title}\" to your macros."
                },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (scene.isInstalled) "Re-Import" else "Install")
              }
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}
