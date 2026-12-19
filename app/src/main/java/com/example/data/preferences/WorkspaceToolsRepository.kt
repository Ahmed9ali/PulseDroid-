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
import com.example.engine.ScheduledRunItem
import com.example.engine.SecretVault
import java.util.UUID
import kotlin.random.Random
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
      val raw = prefs[Keys.STATE_JSON]
      if (raw.isNullOrBlank()) {
        val (encrypted, _) = encryptSecretsInState(defaultSeedWorkspaceState())
        prefs[Keys.STATE_JSON] = json.encodeToString(encrypted)
      } else {
        val parsed = runCatching { json.decodeFromString<WorkspaceToolsState>(raw) }.getOrNull()
        if (parsed != null) {
          val (migrated, changed) = encryptSecretsInState(parsed)
          if (changed) {
            prefs[Keys.STATE_JSON] = json.encodeToString(migrated)
          }
        }
      }
    }
  }

  private suspend fun updateState(transform: (WorkspaceToolsState) -> WorkspaceToolsState) {
    context.workspaceToolsStore.edit { prefs ->
      val current =
        prefs[Keys.STATE_JSON]?.let { raw ->
          runCatching { json.decodeFromString<WorkspaceToolsState>(raw) }.getOrNull()
        } ?: defaultSeedWorkspaceState()
      val (encrypted, _) = encryptSecretsInState(transform(current))
      prefs[Keys.STATE_JSON] = json.encodeToString(encrypted)
    }
  }

  companion object {
    /**
     * Encrypts any unencrypted secret profile fields or table cells in [state].
     * Returns the updated state and `true` if any field/cell was migrated.
     */
    fun encryptSecretsInState(state: WorkspaceToolsState): Pair<WorkspaceToolsState, Boolean> {
      var changed = false

      val nextProfiles =
        state.defaultDataProfiles.map { profile ->
          var profileChanged = false
          val nextFields =
            profile.fields.map { field ->
              val secret = field.isSecret || SecretVault.isSecretLabel(field.label)
              if (secret) {
                val shouldEncrypt =
                  field.value.isNotBlank() &&
                    !SecretVault.isEncrypted(field.value) &&
                    !SecretVault.isExportPlaceholder(field.value)
                val encryptedValue =
                  when {
                    SecretVault.isExportPlaceholder(field.value) -> ""
                    shouldEncrypt -> SecretVault.encryptIfNeeded(field.value)
                    else -> field.value
                  }
                if (field.isSecret != true || encryptedValue != field.value) {
                  profileChanged = true
                  changed = true
                  field.copy(value = encryptedValue, isSecret = true)
                } else {
                  field
                }
              } else {
                field
              }
            }
          if (profileChanged) profile.copy(fields = nextFields) else profile
        }

      val nextTables =
        state.dataTables.map { table ->
          var tableChanged = false
          val autoSecretCols =
            table.columns.filter { SecretVault.isSecretLabel(it) }.toSet()
          val mergedSecretCols = table.secretColumns + autoSecretCols
          if (mergedSecretCols != table.secretColumns) {
            tableChanged = true
            changed = true
          }
          val tempTable = table.copy(secretColumns = mergedSecretCols)
          val nextRows =
            table.rows.map { row ->
              var rowChanged = false
              val nextCells =
                row.cells.mapValues { (col, rawVal) ->
                  val secret = SecretVault.isSecretColumn(tempTable, col)
                  if (secret) {
                    val sanitized =
                      when {
                        SecretVault.isExportPlaceholder(rawVal) -> ""
                        rawVal.isNotBlank() && !SecretVault.isEncrypted(rawVal) ->
                          SecretVault.encryptIfNeeded(rawVal)
                        else -> rawVal
                      }
                    if (sanitized != rawVal) {
                      rowChanged = true
                      tableChanged = true
                      changed = true
                    }
                    sanitized
                  } else {
                    rawVal
                  }
                }
              if (rowChanged) row.copy(cells = nextCells) else row
            }
          if (tableChanged) tempTable.copy(rows = nextRows) else table
        }

      return if (changed) {
        state.copy(defaultDataProfiles = nextProfiles, dataTables = nextTables) to true
      } else {
        state to false
      }
    }

    /**
     * Replaces every secret/password field value, table cell, and encrypted token in [payload]
     * with [SecretVault.EXPORT_PLACEHOLDER] so backups never expose secrets.
     */
    fun sanitizeBackupPayloadForExport(payload: MyDataBackupPayload): MyDataBackupPayload {
      val cleanProfiles =
        payload.defaultDataProfiles.map { profile ->
          profile.copy(
            fields =
              profile.fields.map { field ->
                if (SecretVault.isSecretField(field) && field.value.isNotBlank()) {
                  field.copy(value = SecretVault.EXPORT_PLACEHOLDER, isSecret = true)
                } else if (SecretVault.isEncrypted(field.value)) {
                  field.copy(value = SecretVault.EXPORT_PLACEHOLDER, isSecret = true)
                } else {
                  field
                }
              }
          )
        }
      val cleanTables =
        payload.dataTables.map { table ->
          table.copy(
            rows =
              table.rows.map { row ->
                row.copy(
                  cells =
                    row.cells.mapValues { (col, rawVal) ->
                      if (
                        rawVal.isNotBlank() &&
                          (SecretVault.isSecretColumn(table, col) ||
                            SecretVault.isEncrypted(rawVal))
                      ) {
                        SecretVault.EXPORT_PLACEHOLDER
                      } else {
                        rawVal
                      }
                    }
                )
              }
          )
        }
      return payload.copy(
        defaultDataProfiles = cleanProfiles,
        dataTables = cleanTables,
      )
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

  suspend fun createDefaultDataProfile(name: String): DefaultDataProfile {
    val profile = DefaultDataProfile(name = name.trim().ifBlank { "Generated Data" })
    updateState { state ->
      state.copy(defaultDataProfiles = listOf(profile) + state.defaultDataProfiles)
    }
    return profile
  }

  suspend fun createGeneratedDataProfileNow(name: String): DefaultDataProfile {
    val cleanName = name.trim().ifBlank { "Generated Data" }
    val profile =
      DefaultDataProfile(
        name = cleanName,
        fields = buildGeneratedDefaultFields(),
      )
    updateState { state ->
      state.copy(defaultDataProfiles = listOf(profile) + state.defaultDataProfiles)
    }
    return profile
  }

  suspend fun createUploadedFileGroup(
    fileName: String,
    items: List<Pair<String, String>>,
  ): Pair<String, String> {
    val cleanName = fileName.trim().ifBlank { "Uploaded File" }
    val normalized =
      items.mapNotNull { (rawVal, rawLabel) ->
        val cleanVal = rawVal.trim()
        if (cleanVal.isBlank()) null
        else GroupDataEntry(value = cleanVal, label = rawLabel.trim())
      }
    val newGroup = DataGroupItem(name = cleanName, entries = normalized)
    var resolvedWorkspaceId = ""
    updateState { state ->
      val existing =
        state.groupDataWorkspaces.firstOrNull {
          it.name.equals("Uploaded Files", ignoreCase = true)
        }
      if (existing != null) {
        resolvedWorkspaceId = existing.id
        state.copy(
          groupDataWorkspaces =
            state.groupDataWorkspaces.map { ws ->
              if (ws.id == existing.id) ws.copy(groups = listOf(newGroup) + ws.groups) else ws
            }
        )
      } else {
        val createdWs =
          GroupDataWorkspace(
            name = "Uploaded Files",
            groups = listOf(newGroup),
          )
        resolvedWorkspaceId = createdWs.id
        state.copy(groupDataWorkspaces = listOf(createdWs) + state.groupDataWorkspaces)
      }
    }
    return resolvedWorkspaceId to newGroup.id
  }

  suspend fun renameDefaultDataProfile(profileId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    updateState { state ->
      state.copy(
        defaultDataProfiles =
          state.defaultDataProfiles.map {
            if (it.id == profileId) it.copy(name = clean) else it
          }
      )
    }
  }

  suspend fun deleteDefaultDataProfile(profileId: String) {
    updateState { state ->
      state.copy(defaultDataProfiles = state.defaultDataProfiles.filterNot { it.id == profileId })
    }
  }

  suspend fun generateAllDefaultDataFields(profileId: String) {
    val generated = buildGeneratedDefaultFields()
    updateState { state ->
      state.copy(
        defaultDataProfiles =
          state.defaultDataProfiles.map { profile ->
            if (profile.id == profileId) profile.copy(fields = generated) else profile
          }
      )
    }
  }

  suspend fun upsertDefaultDataField(
    profileId: String,
    fieldId: String?,
    label: String,
    value: String,
    isSecret: Boolean? = null,
  ) {
    val cleanLabel = label.trim().ifBlank { "Custom Field" }
    val cleanValue = value.trim()
    updateState { state ->
      state.copy(
        defaultDataProfiles =
          state.defaultDataProfiles.map { profile ->
            if (profile.id != profileId) {
              profile
            } else if (fieldId == null) {
              val secretFlag = isSecret ?: SecretVault.isSecretLabel(cleanLabel)
              val storedVal =
                if (secretFlag) SecretVault.encryptIfNeeded(cleanValue) else cleanValue
              profile.copy(
                fields =
                  profile.fields +
                    DefaultDataField(
                      label = cleanLabel,
                      value = storedVal,
                      isSecret = secretFlag,
                    )
              )
            } else {
              profile.copy(
                fields =
                  profile.fields.map { f ->
                    if (f.id == fieldId) {
                      val secretFlag =
                        isSecret ?: (f.isSecret || SecretVault.isSecretLabel(cleanLabel))
                      val storedVal =
                        when {
                          secretFlag &&
                            (SecretVault.isExportPlaceholder(cleanValue) ||
                              cleanValue == f.value && SecretVault.isEncrypted(f.value)) ->
                            f.value
                          secretFlag -> SecretVault.encryptIfNeeded(cleanValue)
                          else -> cleanValue
                        }
                      f.copy(label = cleanLabel, value = storedVal, isSecret = secretFlag)
                    } else f
                  }
              )
            }
          }
      )
    }
  }

  suspend fun deleteDefaultDataField(profileId: String, fieldId: String) {
    updateState { state ->
      state.copy(
        defaultDataProfiles =
          state.defaultDataProfiles.map { profile ->
            if (profile.id == profileId) {
              profile.copy(fields = profile.fields.filterNot { it.id == fieldId })
            } else profile
          }
      )
    }
  }

  suspend fun createGroupWorkspace(name: String): GroupDataWorkspace {
    val workspace = GroupDataWorkspace(name = name.trim().ifBlank { "Group Data" })
    updateState { state ->
      state.copy(groupDataWorkspaces = listOf(workspace) + state.groupDataWorkspaces)
    }
    return workspace
  }

  suspend fun renameGroupWorkspace(workspaceId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map {
            if (it.id == workspaceId) it.copy(name = clean) else it
          }
      )
    }
  }

  suspend fun deleteGroupWorkspace(workspaceId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces = state.groupDataWorkspaces.filterNot { it.id == workspaceId }
      )
    }
  }

  suspend fun createDataGroup(workspaceId: String, groupName: String): DataGroupItem {
    val group = DataGroupItem(name = groupName.trim().ifBlank { "Phone Number" })
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id == workspaceId) ws.copy(groups = listOf(group) + ws.groups) else ws
          }
      )
    }
    return group
  }

  suspend fun renameDataGroup(workspaceId: String, groupId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g -> if (g.id == groupId) g.copy(name = clean) else g }
              )
          }
      )
    }
  }

  suspend fun deleteDataGroup(workspaceId: String, groupId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else ws.copy(groups = ws.groups.filterNot { it.id == groupId })
          }
      )
    }
  }

  suspend fun addGroupEntries(
    workspaceId: String,
    groupId: String,
    items: List<Pair<String, String>>,
  ) {
    val normalized =
      items
        .mapNotNull { (rawVal, rawLabel) ->
          val cleanVal = rawVal.trim()
          if (cleanVal.isBlank()) null
          else GroupDataEntry(value = cleanVal, label = rawLabel.trim())
        }
    if (normalized.isEmpty()) return
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id == groupId) g.copy(entries = g.entries + normalized) else g
                  }
              )
          }
      )
    }
  }

  suspend fun updateGroupEntry(
    workspaceId: String,
    groupId: String,
    entryId: String,
    value: String,
    label: String,
  ) {
    val cleanVal = value.trim()
    if (cleanVal.isBlank()) return
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id != groupId) g
                    else
                      g.copy(
                        entries =
                          g.entries.map { e ->
                            if (e.id == entryId) e.copy(value = cleanVal, label = label.trim())
                            else e
                          }
                      )
                  }
              )
          }
      )
    }
  }

  suspend fun toggleGroupEntryEnabled(workspaceId: String, groupId: String, entryId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id != groupId) g
                    else
                      g.copy(
                        entries =
                          g.entries.map { e ->
                            if (e.id == entryId) e.copy(isEnabled = !e.isEnabled) else e
                          }
                      )
                  }
              )
          }
      )
    }
  }

  suspend fun moveGroupEntry(workspaceId: String, groupId: String, entryId: String, delta: Int) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id != groupId) g
                    else {
                      val idx = g.entries.indexOfFirst { it.id == entryId }
                      val target = idx + delta
                      if (idx >= 0 && target in g.entries.indices) {
                        val mutable = g.entries.toMutableList()
                        val moved = mutable.removeAt(idx)
                        mutable.add(target, moved)
                        g.copy(entries = mutable)
                      } else g
                    }
                  }
              )
          }
      )
    }
  }

  suspend fun deleteGroupEntry(workspaceId: String, groupId: String, entryId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id == groupId) g.copy(entries = g.entries.filterNot { it.id == entryId })
                    else g
                  }
              )
          }
      )
    }
  }

  suspend fun deduplicateGroupEntries(workspaceId: String, groupId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id == groupId) g.copy(entries = g.entries.distinctBy { it.value.trim() })
                    else g
                  }
              )
          }
      )
    }
  }

  suspend fun sortGroupEntries(workspaceId: String, groupId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id == groupId) g.copy(entries = g.entries.sortedBy { it.value.lowercase() })
                    else g
                  }
              )
          }
      )
    }
  }

  suspend fun clearGroupEntries(workspaceId: String, groupId: String) {
    updateState { state ->
      state.copy(
        groupDataWorkspaces =
          state.groupDataWorkspaces.map { ws ->
            if (ws.id != workspaceId) ws
            else
              ws.copy(
                groups =
                  ws.groups.map { g ->
                    if (g.id == groupId) g.copy(entries = emptyList()) else g
                  }
              )
          }
      )
    }
  }

  suspend fun importMyDataPayload(payload: MyDataBackupPayload) {
    val importedProfiles =
      payload.defaultDataProfiles.map { profile ->
        profile.copy(
          id = UUID.randomUUID().toString(),
          fields =
            profile.fields.map { field ->
              val secret = field.isSecret || SecretVault.isSecretLabel(field.label)
              val storedVal =
                if (secret) SecretVault.encryptIfNeeded(field.value) else field.value
              field.copy(id = UUID.randomUUID().toString(), value = storedVal, isSecret = secret)
            },
        )
      }
    val importedWorkspaces =
      payload.groupDataWorkspaces.map { ws ->
        ws.copy(
          id = UUID.randomUUID().toString(),
          groups =
            ws.groups.map { grp ->
              grp.copy(
                id = UUID.randomUUID().toString(),
                entries = grp.entries.map { it.copy(id = UUID.randomUUID().toString()) },
              )
            },
        )
      }
    val importedTables =
      payload.dataTables.map { table ->
        val secretCols =
          table.secretColumns + table.columns.filter { SecretVault.isSecretLabel(it) }.toSet()
        val withSecretCols = table.copy(secretColumns = secretCols)
        withSecretCols.copy(
          id = UUID.randomUUID().toString(),
          rows =
            table.rows.map { row ->
              row.copy(
                id = UUID.randomUUID().toString(),
                cells =
                  row.cells.mapValues { (col, rawVal) ->
                    if (SecretVault.isSecretColumn(withSecretCols, col)) {
                      SecretVault.encryptIfNeeded(rawVal)
                    } else {
                      rawVal
                    }
                  },
              )
            },
        )
      }
    updateState { state ->
      state.copy(
        defaultDataProfiles = importedProfiles + state.defaultDataProfiles,
        groupDataWorkspaces = importedWorkspaces + state.groupDataWorkspaces,
        dataTables = importedTables + state.dataTables,
      )
    }
  }

  suspend fun createDataTable(name: String, columns: List<String>): DataTableItem {
    val cleanCols =
      columns.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        .ifEmpty { listOf("email", "password") }
    val secretCols = cleanCols.filter { SecretVault.isSecretLabel(it) }.toSet()
    val table =
      DataTableItem(
        name = name.trim().ifBlank { "Untitled Table" },
        columns = cleanCols,
        rows = emptyList(),
        secretColumns = secretCols,
      )
    updateState { state ->
      state.copy(dataTables = listOf(table) + state.dataTables)
    }
    return table
  }

  suspend fun importDataTable(table: DataTableItem): DataTableItem {
    val secretCols =
      table.secretColumns + table.columns.filter { SecretVault.isSecretLabel(it) }.toSet()
    val withSecretCols = table.copy(secretColumns = secretCols)
    val normalized =
      withSecretCols.copy(
        id = UUID.randomUUID().toString(),
        rows =
          table.rows.map { row ->
            row.copy(
              id = UUID.randomUUID().toString(),
              cells =
                row.cells.mapValues { (col, rawVal) ->
                  if (SecretVault.isSecretColumn(withSecretCols, col)) {
                    SecretVault.encryptIfNeeded(rawVal)
                  } else {
                    rawVal
                  }
                },
            )
          },
      )
    updateState { state ->
      state.copy(dataTables = listOf(normalized) + state.dataTables)
    }
    return normalized
  }

  suspend fun renameDataTable(tableId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { if (it.id == tableId) it.copy(name = clean) else it }
      )
    }
  }

  suspend fun deleteDataTable(tableId: String) {
    updateState { state ->
      state.copy(dataTables = state.dataTables.filterNot { it.id == tableId })
    }
  }

  suspend fun addDataTableColumn(tableId: String, columnName: String) {
    val clean = columnName.trim()
    if (clean.isBlank()) return
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else if (table.columns.any { it.equals(clean, ignoreCase = true) }) table
            else {
              val nextSecretCols =
                if (SecretVault.isSecretLabel(clean)) table.secretColumns + clean
                else table.secretColumns
              table.copy(
                columns = table.columns + clean,
                secretColumns = nextSecretCols,
                rows = table.rows.map { row -> row.copy(cells = row.cells + (clean to "")) },
              )
            }
          }
      )
    }
  }

  suspend fun removeDataTableColumn(tableId: String, columnName: String) {
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else {
              table.copy(
                columns = table.columns.filterNot { it == columnName },
                secretColumns = table.secretColumns.filterNot { it == columnName }.toSet(),
                rows = table.rows.map { row -> row.copy(cells = row.cells - columnName) },
              )
            }
          }
      )
    }
  }

  suspend fun upsertDataTableRow(
    tableId: String,
    rowId: String?,
    cells: Map<String, String>,
  ) {
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else {
              val existingRow = rowId?.let { id -> table.rows.firstOrNull { it.id == id } }
              val normalizedCells =
                buildMap {
                  table.columns.forEach { col ->
                    val incoming = cells[col]?.trim().orEmpty()
                    val existingVal = existingRow?.cells?.get(col).orEmpty()
                    val storedVal =
                      when {
                        SecretVault.isSecretColumn(table, col) &&
                          SecretVault.isExportPlaceholder(incoming) -> existingVal
                        SecretVault.isSecretColumn(table, col) &&
                          incoming == existingVal &&
                          SecretVault.isEncrypted(existingVal) -> existingVal
                        SecretVault.isSecretColumn(table, col) ->
                          SecretVault.encryptIfNeeded(incoming)
                        else -> incoming
                      }
                    put(col, storedVal)
                  }
                }
              if (rowId == null) {
                table.copy(rows = table.rows + DataTableRow(cells = normalizedCells))
              } else {
                table.copy(
                  rows =
                    table.rows.map { row ->
                      if (row.id == rowId) row.copy(cells = normalizedCells) else row
                    }
                )
              }
            }
          }
      )
    }
  }

  suspend fun deleteDataTableRow(tableId: String, rowId: String) {
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else table.copy(rows = table.rows.filterNot { it.id == rowId })
          }
      )
    }
  }

  suspend fun appendDataTableRows(
    tableId: String,
    newRows: List<DataTableRow>,
    replaceExisting: Boolean = false,
  ) {
    if (newRows.isEmpty() && !replaceExisting) return
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else {
              val encryptedRows =
                newRows.map { row ->
                  row.copy(
                    cells =
                      row.cells.mapValues { (col, rawVal) ->
                        if (SecretVault.isSecretColumn(table, col)) {
                          SecretVault.encryptIfNeeded(rawVal)
                        } else {
                          rawVal
                        }
                      }
                  )
                }
              val updatedRows = if (replaceExisting) encryptedRows else table.rows + encryptedRows
              table.copy(rows = updatedRows)
            }
          }
      )
    }
  }

  suspend fun appendGeneratedTableRows(tableId: String, count: Int) {
    val safeCount = count.coerceIn(1, 200)
    updateState { state ->
      state.copy(
        dataTables =
          state.dataTables.map { table ->
            if (table.id != tableId) table
            else {
              val generated =
                (0 until safeCount).map {
                  DataTableRow(cells = buildGeneratedRow(table.columns))
                }
              table.copy(rows = table.rows + generated)
            }
          }
      )
    }
  }

  fun buildGeneratedProfile(name: String = "Generated"): DefaultDataProfile {
    return DefaultDataProfile(name = name, fields = buildGeneratedDefaultFields())
  }

  fun buildGeneratedRow(columns: List<String>): Map<String, String> {
    val fields = buildGeneratedDefaultFields()
    return buildMap {
      columns.forEach { col ->
        val ft = com.example.engine.FieldTypeMapper.classifyColumnName(col)
        val exact = fields.firstOrNull { it.label.equals(col.trim(), ignoreCase = true) }?.value
        val byType =
          if (ft != com.example.engine.FieldType.UNKNOWN) {
            ft.profileLabels.firstNotNullOfOrNull { label ->
              fields.firstOrNull { it.label.equals(label, ignoreCase = true) }?.value
            }
          } else null
        val rawVal = exact ?: byType ?: "${col.trim()}_${Random.nextInt(100, 999)}"
        put(
          col,
          if (SecretVault.isSecretLabel(col)) SecretVault.encryptIfNeeded(rawVal) else rawVal,
        )
      }
    }
  }

  private fun buildGeneratedDefaultFields(): List<DefaultDataField> {
    val firstNames = listOf("Aarav", "Maya", "Liam", "Nadia", "Rohan", "Elena", "Noah", "Zara")
    val middleNames = listOf("Ray", "Grace", "Leo", "Iris", "Dev", "Claire", "Owen", "Noor")
    val lastNames = listOf("Sharma", "Lin", "Carter", "Patel", "Brooks", "Khan", "Rivera", "Kim")
    val genders = listOf("Female", "Male", "Non-binary", "Prefer not to say")
    val streets =
      listOf(
        "742 Evergreen Terrace",
        "218 Oakridge Ave",
        "905 Cedar Park Blvd",
        "1410 Sunset Ridge Dr",
      )
    val apartments = listOf("Apt 4B", "Suite 210", "Unit 12", "Floor 3, Apt 3C")
    val locations =
      listOf(
        Triple("Austin", "TX", "78701"),
        Triple("Seattle", "WA", "98101"),
        Triple("San Diego", "CA", "92101"),
        Triple("Chicago", "IL", "60601"),
      )
    val countryOptions =
      listOf(
        Triple("United States", "+1", "415"),
        Triple("India", "+91", "982"),
        Triple("United Kingdom", "+44", "770"),
        Triple("Canada", "+1", "647"),
      )
    val nationalities = listOf("American", "Indian", "British", "Canadian")
    val languages = listOf("English (US)", "English (UK)", "English & Hindi", "English & French")
    val timezones = listOf("America/Chicago", "America/Los_Angeles", "Asia/Kolkata", "Europe/London")
    val companies = listOf("Northstar Labs", "PulseWorks Co", "Brightline Systems", "Veridian Tech")
    val jobTitles =
      listOf("Product Analyst", "QA Automation Engineer", "Operations Lead", "Software Designer")
    val securityQuestions =
      listOf(
        "What was the name of your first school?" to "Oakwood Elementary",
        "What city were you born in?" to "Riverview",
        "What is your favorite childhood book?" to "Treasure Island",
      )
    val monthNames =
      listOf(
        "January",
        "February",
        "March",
        "April",
        "May",
        "June",
        "July",
        "August",
        "September",
        "October",
        "November",
        "December",
      )

    val first = firstNames[Random.nextInt(firstNames.size)]
    val middle = middleNames[Random.nextInt(middleNames.size)]
    val last = lastNames[Random.nextInt(lastNames.size)]
    val fullName = "$first $middle $last"
    val gender = genders[Random.nextInt(genders.size)]
    val tag = Random.nextInt(10, 99)
    val username = "${first.lowercase()}_${last.lowercase()}$tag"
    val email = "${first.lowercase()}.${last.lowercase()}$tag@example.com"
    val recoveryEmail = "${first.lowercase()}.backup$tag@mailtest.org"

    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val lower = "abcdefghijkmnopqrstuvwxyz"
    val digits = "23456789"
    val symbols = "!@#$%&*"
    val password =
      buildString {
        append(upper[Random.nextInt(upper.length)])
        append(lower[Random.nextInt(lower.length)])
        append(lower[Random.nextInt(lower.length)])
        append(symbols[Random.nextInt(symbols.length)])
        append(digits[Random.nextInt(digits.length)])
        append(digits[Random.nextInt(digits.length)])
        append(upper[Random.nextInt(upper.length)])
        append(lower[Random.nextInt(lower.length)])
        append(digits[Random.nextInt(digits.length)])
        append(symbols[Random.nextInt(symbols.length)])
      }

    val countryIdx = Random.nextInt(countryOptions.size)
    val (country, countryCode, areaPrefix) = countryOptions[countryIdx]
    val phoneNumber = "$areaPrefix${Random.nextInt(100, 999)}${Random.nextInt(1000, 9999)}"
    val altPhoneNumber = "$areaPrefix${Random.nextInt(100, 999)}${Random.nextInt(1000, 9999)}"
    val otp = Random.nextInt(100000, 999999).toString()
    val pin = Random.nextInt(1000, 9999).toString()
    val (city, stateCode, zip) = locations[Random.nextInt(locations.size)]
    val street = streets[Random.nextInt(streets.size)]
    val apt = apartments[Random.nextInt(apartments.size)]

    val birthYear = Random.nextInt(1988, 2002)
    val birthMonthIdx = Random.nextInt(1, 13)
    val birthDay = Random.nextInt(1, 29)
    val dob =
      "$birthYear-${birthMonthIdx.toString().padStart(2, '0')}-${birthDay.toString().padStart(2, '0')}"
    val age = (2026 - birthYear).toString()

    val company = companies[Random.nextInt(companies.size)]
    val jobTitle = jobTitles[Random.nextInt(jobTitles.size)]
    val website = "https://${company.lowercase().replace(" ", "")}.example.com"
    val (secQuestion, secAnswer) = securityQuestions[Random.nextInt(securityQuestions.size)]
    val socialHandle = "@${first.lowercase()}${last.lowercase()}$tag"

    return listOf(
      DefaultDataField(label = "Full Name", value = fullName),
      DefaultDataField(label = "First Name", value = first),
      DefaultDataField(label = "Middle Name", value = middle),
      DefaultDataField(label = "Last Name", value = last),
      DefaultDataField(label = "Gender", value = gender),
      DefaultDataField(label = "Date of Birth", value = dob),
      DefaultDataField(label = "Birth Day", value = birthDay.toString().padStart(2, '0')),
      DefaultDataField(label = "Birth Month", value = monthNames[birthMonthIdx - 1]),
      DefaultDataField(label = "Birth Year", value = birthYear.toString()),
      DefaultDataField(label = "Age", value = age),
      DefaultDataField(label = "Username", value = username),
      DefaultDataField(label = "Email", value = email),
      DefaultDataField(label = "Recovery Email", value = recoveryEmail),
      DefaultDataField(
        label = "Password",
        value = SecretVault.encryptIfNeeded(password),
        isSecret = true,
      ),
      DefaultDataField(
        label = "Confirm Password",
        value = SecretVault.encryptIfNeeded(password),
        isSecret = true,
      ),
      DefaultDataField(label = "Country Code", value = countryCode),
      DefaultDataField(label = "Phone Number", value = phoneNumber),
      DefaultDataField(label = "Full Phone", value = "$countryCode$phoneNumber"),
      DefaultDataField(label = "Alternate Phone", value = "$countryCode$altPhoneNumber"),
      DefaultDataField(
        label = "OTP Code",
        value = SecretVault.encryptIfNeeded(otp),
        isSecret = true,
      ),
      DefaultDataField(
        label = "PIN Code",
        value = SecretVault.encryptIfNeeded(pin),
        isSecret = true,
      ),
      DefaultDataField(label = "Address", value = street),
      DefaultDataField(label = "Apartment / Suite", value = apt),
      DefaultDataField(label = "City", value = city),
      DefaultDataField(label = "State / Province", value = stateCode),
      DefaultDataField(label = "Postal / ZIP Code", value = zip),
      DefaultDataField(label = "Country", value = country),
      DefaultDataField(label = "Nationality", value = nationalities[countryIdx]),
      DefaultDataField(label = "Language", value = languages[countryIdx]),
      DefaultDataField(label = "Timezone", value = timezones[countryIdx]),
      DefaultDataField(label = "Company", value = company),
      DefaultDataField(label = "Job Title", value = jobTitle),
      DefaultDataField(label = "Website", value = website),
      DefaultDataField(label = "Social Handle", value = socialHandle),
      DefaultDataField(label = "Security Question", value = secQuestion),
      DefaultDataField(
        label = "Security Answer",
        value = SecretVault.encryptIfNeeded(secAnswer),
        isSecret = true,
      ),
      DefaultDataField(label = "Notes", value = "Auto-generated test & macro profile"),
    )
  }

  suspend fun upsertSchedule(item: ScheduledRunItem): ScheduledRunItem {
    updateState { state ->
      val idx = state.schedules.indexOfFirst { it.id == item.id }
      val next =
        if (idx >= 0) {
          state.schedules.toMutableList().apply { this[idx] = item }
        } else {
          listOf(item) + state.schedules
        }
      state.copy(schedules = next)
    }
    return item
  }

  suspend fun toggleSchedule(scheduleId: String, enabled: Boolean, nextTriggerAtMs: Long?) {
    updateState { state ->
      state.copy(
        schedules =
          state.schedules.map { s ->
            if (s.id == scheduleId) s.copy(isEnabled = enabled, nextTriggerAtMs = nextTriggerAtMs)
            else s
          }
      )
    }
  }

  suspend fun updateScheduleOutcome(
    scheduleId: String,
    isEnabled: Boolean,
    nextTriggerAtMs: Long?,
    lastRunAtMs: Long,
    lastResult: String,
  ) {
    updateState { state ->
      state.copy(
        schedules =
          state.schedules.map { s ->
            if (s.id == scheduleId) {
              s.copy(
                isEnabled = isEnabled,
                nextTriggerAtMs = nextTriggerAtMs,
                lastRunAtMs = lastRunAtMs,
                lastResult = lastResult,
              )
            } else s
          }
      )
    }
  }

  suspend fun deleteSchedule(scheduleId: String) {
    updateState { state ->
      state.copy(schedules = state.schedules.filterNot { it.id == scheduleId })
    }
  }

  suspend fun setTableRowCursor(tableId: String, nextRowOneBased: Int) {
    if (tableId.isBlank()) return
    updateState { state ->
      val updated = state.tableRowCursors.toMutableMap()
      updated[tableId] = nextRowOneBased.coerceAtLeast(1)
      state.copy(tableRowCursors = updated)
    }
  }

  suspend fun resetTableRowCursor(tableId: String) {
    updateState { state ->
      val updated = state.tableRowCursors.toMutableMap()
      updated.remove(tableId)
      state.copy(tableRowCursors = updated)
    }
  }
}
