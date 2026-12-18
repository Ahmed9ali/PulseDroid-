package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.workspaceToolsStore: DataStore<Preferences> by
  preferencesDataStore(name = "pulsemacro_workspace_tools")

class WorkspaceToolsRepository(private val context: Context) {
  private object Keys {
    val STATE_JSON = stringPreferencesKey("workspace_tools_json")
  }

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  val stateFlow: Flow<WorkspaceToolsState> =
    context.workspaceToolsStore.data.map { prefs ->
      val raw = prefs[Keys.STATE_JSON]
      if (raw.isNullOrBlank()) {
        defaultSeedWorkspaceState()
      } else {
        runCatching { json.decodeFromString<WorkspaceToolsState>(raw) }
          .getOrElse { defaultSeedWorkspaceState() }
      }
    }

  suspend fun ensureSeeded() {
    context.workspaceToolsStore.edit { prefs ->
      if (prefs[Keys.STATE_JSON].isNullOrBlank()) {
        prefs[Keys.STATE_JSON] = json.encodeToString(defaultSeedWorkspaceState())
      }
    }
  }

  private suspend fun updateState(transform: (WorkspaceToolsState) -> WorkspaceToolsState) {
    context.workspaceToolsStore.edit { prefs ->
      val current =
        prefs[Keys.STATE_JSON]?.let { raw ->
          runCatching { json.decodeFromString<WorkspaceToolsState>(raw) }.getOrNull()
        } ?: defaultSeedWorkspaceState()
      prefs[Keys.STATE_JSON] = json.encodeToString(transform(current))
    }
  }

  suspend fun addActionBlock(name: String, description: String, actions: List<MacroAction>) {
    updateState { state ->
      val item =
        ActionBlockItem(
          name = name.trim().ifBlank { "Action Block" },
          description = description.trim().ifBlank { "Reusable automation sequence" },
          actions = actions,
        )
      state.copy(actionBlocks = listOf(item) + state.actionBlocks)
    }
  }

  suspend fun deleteActionBlock(id: String) {
    updateState { state ->
      state.copy(actionBlocks = state.actionBlocks.filterNot { it.id == id })
    }
  }

  suspend fun upsertVariable(name: String, type: GlobalVarType, value: String) {
    val cleanName = name.trim().replace(" ", "_")
    if (cleanName.isBlank()) return
    updateState { state ->
      val existing = state.globalVariables.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
      val next =
        if (existing >= 0) {
          state.globalVariables.toMutableList().apply {
            this[existing] = this[existing].copy(name = cleanName, type = type, value = value)
          }
        } else {
          listOf(GlobalVariableItem(name = cleanName, type = type, value = value)) +
            state.globalVariables
        }
      state.copy(globalVariables = next)
    }
  }

  suspend fun deleteVariable(id: String) {
    updateState { state ->
      state.copy(globalVariables = state.globalVariables.filterNot { it.id == id })
    }
  }

  suspend fun addStopwatch(name: String) {
    updateState { state ->
      val sw = StopwatchItem(name = name.trim().ifBlank { "Stopwatch ${state.stopwatches.size + 1}" })
      state.copy(stopwatches = listOf(sw) + state.stopwatches)
    }
  }

  suspend fun toggleStopwatch(id: String, nowMs: Long) {
    updateState { state ->
      state.copy(
        stopwatches =
          state.stopwatches.map { sw ->
            if (sw.id != id) sw
            else if (sw.isRunning) {
              sw.copy(accumulatedMs = sw.elapsedAt(nowMs), startedAtMs = null)
            } else {
              sw.copy(startedAtMs = nowMs)
            }
          }
      )
    }
  }

  suspend fun resetStopwatch(id: String) {
    updateState { state ->
      state.copy(
        stopwatches =
          state.stopwatches.map { sw ->
            if (sw.id == id) sw.copy(accumulatedMs = 0L, startedAtMs = null) else sw
          }
      )
    }
  }

  suspend fun deleteStopwatch(id: String) {
    updateState { state ->
      state.copy(stopwatches = state.stopwatches.filterNot { it.id == id })
    }
  }

  suspend fun togglePlugin(id: String, enabled: Boolean) {
    updateState { state ->
      state.copy(
        plugins = state.plugins.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
      )
    }
  }

  suspend fun addCellTowerGroup(name: String, cellIdsCsv: String) {
    val cleanName = name.trim().ifBlank { "Cell Group" }
    val cleanIds = cellIdsCsv.trim().ifBlank { "410-01-9921" }
    updateState { state ->
      val item = CellTowerGroupItem(name = cleanName, cellIdsCsv = cleanIds)
      state.copy(cellTowers = listOf(item) + state.cellTowers)
    }
  }

  suspend fun toggleCellTowerGroup(id: String, enabled: Boolean) {
    updateState { state ->
      state.copy(
        cellTowers = state.cellTowers.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
      )
    }
  }

  suspend fun toggleCellTowerState(id: String) {
    updateState { state ->
      state.copy(
        cellTowers =
          state.cellTowers.map {
            if (it.id == id) it.copy(isInsideZone = !it.isInsideZone) else it
          }
      )
    }
  }

  suspend fun deleteCellTowerGroup(id: String) {
    updateState { state ->
      state.copy(cellTowers = state.cellTowers.filterNot { it.id == id })
    }
  }

  suspend fun addGeoFence(name: String, lat: Double, lng: Double, radiusMeters: Int) {
    updateState { state ->
      val zone =
        GeoFenceZoneItem(
          name = name.trim().ifBlank { "Geo Zone" },
          latitude = lat,
          longitude = lng,
          radiusMeters = radiusMeters.coerceIn(50, 50_000),
        )
      state.copy(geoFences = listOf(zone) + state.geoFences)
    }
  }

  suspend fun toggleGeoFence(id: String, enabled: Boolean) {
    updateState { state ->
      state.copy(
        geoFences = state.geoFences.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
      )
    }
  }

  suspend fun toggleGeoFencePresence(id: String) {
    updateState { state ->
      state.copy(
        geoFences =
          state.geoFences.map {
            if (it.id == id) it.copy(isInsideZone = !it.isInsideZone) else it
          }
      )
    }
  }

  suspend fun deleteGeoFence(id: String) {
    updateState { state ->
      state.copy(geoFences = state.geoFences.filterNot { it.id == id })
    }
  }

  suspend fun updateNotificationBarConfig(
    showOngoingBanner: Boolean? = null,
    compactStyle: Boolean? = null,
    showQuickButtons: Boolean? = null,
  ) {
    updateState { state ->
      val current = state.notificationBar
      state.copy(
        notificationBar =
          current.copy(
            showOngoingBanner = showOngoingBanner ?: current.showOngoingBanner,
            compactStyle = compactStyle ?: current.compactStyle,
            showQuickButtons = showQuickButtons ?: current.showQuickButtons,
          )
      )
    }
  }

  suspend fun addNotificationBarSlot(label: String, macroName: String) {
    updateState { state ->
      val slot =
        NotificationBarSlotItem(
          label = label.trim().ifBlank { "Quick Trigger" },
          macroName = macroName.trim().ifBlank { "Custom Macro" },
        )
      state.copy(
        notificationBar = state.notificationBar.copy(slots = listOf(slot) + state.notificationBar.slots)
      )
    }
  }

  suspend fun toggleNotificationBarSlot(id: String, enabled: Boolean) {
    updateState { state ->
      state.copy(
        notificationBar =
          state.notificationBar.copy(
            slots =
              state.notificationBar.slots.map {
                if (it.id == id) it.copy(isEnabled = enabled) else it
              }
          )
      )
    }
  }

  suspend fun deleteNotificationBarSlot(id: String) {
    updateState { state ->
      state.copy(
        notificationBar =
          state.notificationBar.copy(slots = state.notificationBar.slots.filterNot { it.id == id })
      )
    }
  }

  suspend fun updateRemoteControl(
    isEnabled: Boolean? = null,
    requirePin: Boolean? = null,
    newToken: String? = null,
  ) {
    updateState { state ->
      val current = state.remoteControl
      state.copy(
        remoteControl =
          current.copy(
            isEnabled = isEnabled ?: current.isEnabled,
            requirePin = requirePin ?: current.requirePin,
            deviceToken = newToken ?: current.deviceToken,
          )
      )
    }
  }

  suspend fun addRemoteCommand(name: String, commandKey: String, targetMacroName: String) {
    updateState { state ->
      val cleanKey =
        commandKey.trim().lowercase().replace(" ", "_").ifBlank { "cmd_${state.remoteControl.commands.size + 1}" }
      val cmd =
        RemoteCommandItem(
          name = name.trim().ifBlank { "Remote Trigger" },
          commandKey = cleanKey,
          targetMacroName = targetMacroName.trim().ifBlank { "Default Macro" },
        )
      state.copy(
        remoteControl = state.remoteControl.copy(commands = listOf(cmd) + state.remoteControl.commands)
      )
    }
  }

  suspend fun incrementRemoteCommandCount(id: String) {
    updateState { state ->
      state.copy(
        remoteControl =
          state.remoteControl.copy(
            commands =
              state.remoteControl.commands.map {
                if (it.id == id) it.copy(triggerCount = it.triggerCount + 1) else it
              }
          )
      )
    }
  }

  suspend fun deleteRemoteCommand(id: String) {
    updateState { state ->
      state.copy(
        remoteControl =
          state.remoteControl.copy(commands = state.remoteControl.commands.filterNot { it.id == id })
      )
    }
  }

  suspend fun addWidgetTile(title: String, macroName: String, styleLabel: String) {
    updateState { state ->
      val item =
        HomeWidgetTileItem(
          title = title.trim().ifBlank { "Macro Tile" },
          macroName = macroName.trim().ifBlank { "Quick Macro" },
          styleLabel = styleLabel.ifBlank { "Square Tile" },
        )
      state.copy(widgetTiles = listOf(item) + state.widgetTiles)
    }
  }

  suspend fun toggleWidgetTile(id: String, enabled: Boolean) {
    updateState { state ->
      state.copy(
        widgetTiles = state.widgetTiles.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
      )
    }
  }

  suspend fun deleteWidgetTile(id: String) {
    updateState { state ->
      state.copy(widgetTiles = state.widgetTiles.filterNot { it.id == id })
    }
  }

  suspend fun markSceneInstalled(id: String) {
    updateState { state ->
      state.copy(
        sharedScenes = state.sharedScenes.map { if (it.id == id) it.copy(isInstalled = true) else it }
      )
    }
  }

  suspend fun addSharedScene(title: String, category: String, summary: String, actions: List<MacroAction>) {
    updateState { state ->
      val scene =
        SharedSceneItem(
          title = title.trim().ifBlank { "Custom Scene" },
          author = "@you",
          category = category.ifBlank { "Custom" },
          summary = summary.ifBlank { "User-shared macro blueprint" },
          actions = actions,
          isInstalled = true,
        )
      state.copy(sharedScenes = listOf(scene) + state.sharedScenes)
    }
  }

  suspend fun uploadMacroAsTemplate(
    macro: Macro,
    title: String,
    description: String,
    category: MacroCategory,
    authorName: String,
  ) {
    val cleanAuthor =
      authorName.trim().let { raw ->
        when {
          raw.isBlank() -> "@you"
          raw.startsWith("@") -> raw
          else -> "@$raw"
        }
      }
    updateState { state ->
      val item =
        MacroTemplateItem(
          title = title.trim().ifBlank { macro.name },
          description = description.trim().ifBlank { macro.description },
          author = cleanAuthor,
          authorBadge = "You",
          authorScore = 750,
          category = if (category == MacroCategory.ALL) MacroCategory.SYSTEM else category,
          rating = 5.0f,
          ratingCount = 1,
          userRated = 5,
          downloads = 1,
          createdAtMs = System.currentTimeMillis(),
          triggers = macro.triggers,
          constraints = macro.constraints,
          actions = macro.actions,
          isUsed = false,
          isUserUploaded = true,
        )
      state.copy(templates = listOf(item) + state.templates)
    }
  }

  suspend fun markTemplateUsed(templateId: String) {
    updateState { state ->
      state.copy(
        templates =
          state.templates.map { tpl ->
            if (tpl.id == templateId) tpl.copy(downloads = tpl.downloads + 1, isUsed = true)
            else tpl
          }
      )
    }
  }

  suspend fun rateTemplate(templateId: String, stars: Int) {
    val clamped = stars.coerceIn(1, 5)
    updateState { state ->
      state.copy(
        templates =
          state.templates.map { tpl ->
            if (tpl.id != templateId) {
              tpl
            } else {
              val oldTotal = tpl.rating * tpl.ratingCount
              val nextCount = if (tpl.userRated > 0) tpl.ratingCount else tpl.ratingCount + 1
              val adjustedSum =
                if (tpl.userRated > 0) (oldTotal - tpl.userRated + clamped)
                else (oldTotal + clamped)
              val nextAvg = (adjustedSum / nextCount.coerceAtLeast(1)).coerceIn(1f, 5f)
              tpl.copy(rating = nextAvg, ratingCount = nextCount, userRated = clamped)
            }
          }
      )
    }
  }
}
