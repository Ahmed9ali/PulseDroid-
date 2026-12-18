package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CellTowerGroupItem
import com.example.data.preferences.GeoFenceZoneItem
import com.example.data.preferences.PluginModuleItem
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsSheet(
  plugins: List<PluginModuleItem>,
  onTogglePlugin: (id: String, enabled: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SheetTitleRow(
        title = "Plugins",
        subtitle = "${plugins.count { it.isEnabled }} of ${plugins.size} automation modules enabled",
        onDismiss = onDismiss,
      )

      plugins.forEach { plugin ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(40.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(9.dp),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(plugin.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text(plugin.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(plugin.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            PhysicsSwitch(
              checked = plugin.isEnabled,
              onCheckedChange = { onTogglePlugin(plugin.id, it) },
            )
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CellTowersSheet(
  groups: List<CellTowerGroupItem>,
  onAddGroup: (name: String, cellIdsCsv: String) -> Unit,
  onToggleEnabled: (id: String, enabled: Boolean) -> Unit,
  onToggleZoneState: (id: String) -> Unit,
  onDeleteGroup: (id: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var groupName by remember { mutableStateOf("") }
  var cellIds by remember { mutableStateOf("") }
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
        title = "Cell Towers",
        subtitle = "Monitor cellular tower groups for zero-GPS area triggers",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Add Cell Tower Group", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = groupName,
            onValueChange = { groupName = it },
            label = { Text("Group Name") },
            placeholder = { Text("e.g., Campus Area") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = cellIds,
            onValueChange = { cellIds = it },
            label = { Text("Cell Tower IDs (MCC-MNC-CID)") },
            placeholder = { Text("e.g., 310-410-18421") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              haptics.confirm()
              val label = groupName.trim().ifBlank { "Cell Group" }
              onAddGroup(groupName, cellIds)
              statusNote = "Added tower group \"$label\"."
              groupName = ""
              cellIds = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Tower Group")
          }
        }
      }

      groups.forEach { group ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Filled.CellTower, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text(group.name, style = MaterialTheme.typography.titleMedium)
                Text(group.cellIdsCsv, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              PhysicsSwitch(
                checked = group.isEnabled,
                onCheckedChange = { onToggleEnabled(group.id, it) },
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = group.isInsideZone,
                onClick = {
                  haptics.tick()
                  onToggleZoneState(group.id)
                },
                label = { Text(if (group.isInsideZone) "In Tower Area" else "Outside Area") },
              )
              IconButton(
                onClick = {
                  haptics.reject()
                  onDeleteGroup(group.id)
                }
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${group.name}", tint = MaterialTheme.colorScheme.error)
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
fun GeoFencesSheet(
  zones: List<GeoFenceZoneItem>,
  onAddZone: (name: String, lat: Double, lng: Double, radiusMeters: Int) -> Unit,
  onToggleEnabled: (id: String, enabled: Boolean) -> Unit,
  onTogglePresence: (id: String) -> Unit,
  onDeleteZone: (id: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var zoneName by remember { mutableStateOf("") }
  var latInput by remember { mutableStateOf("37.4220") }
  var lngInput by remember { mutableStateOf("-122.0841") }
  var radiusInput by remember { mutableStateOf("250") }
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
        title = "Geo Fences",
        subtitle = "Manage location radius zones for arrival & exit triggers",
        onDismiss = onDismiss,
      )
      SheetInlineStatusBanner(statusNote)

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Create Geo Fence", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = zoneName,
            onValueChange = { zoneName = it },
            label = { Text("Zone Name") },
            placeholder = { Text("e.g., Gym / Studio") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = latInput,
              onValueChange = { latInput = it },
              label = { Text("Latitude") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = lngInput,
              onValueChange = { lngInput = it },
              label = { Text("Longitude") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          OutlinedTextField(
            value = radiusInput,
            onValueChange = { radiusInput = it.filter { ch -> ch.isDigit() } },
            label = { Text("Radius (meters)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              haptics.confirm()
              val lat = (latInput.toDoubleOrNull() ?: 37.4220).coerceIn(-90.0, 90.0)
              val lng = (lngInput.toDoubleOrNull() ?: -122.0841).coerceIn(-180.0, 180.0)
              val rad = (radiusInput.toIntOrNull() ?: 250).coerceIn(50, 50_000)
              val label = zoneName.trim().ifBlank { "Geo Zone" }
              onAddZone(zoneName, lat, lng, rad)
              statusNote = "Added geofence \"$label\" (${rad}m)."
              zoneName = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Geo Fence")
          }
        }
      }

      zones.forEach { zone ->
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text(zone.name, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${zone.latitude}, ${zone.longitude} • ${zone.radiusMeters}m radius",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              PhysicsSwitch(
                checked = zone.isEnabled,
                onCheckedChange = { onToggleEnabled(zone.id, it) },
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = zone.isInsideZone,
                onClick = {
                  haptics.tick()
                  onTogglePresence(zone.id)
                },
                label = { Text(if (zone.isInsideZone) "Inside Zone" else "Outside Zone") },
              )
              IconButton(
                onClick = {
                  haptics.reject()
                  onDeleteZone(zone.id)
                }
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${zone.name}", tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}
