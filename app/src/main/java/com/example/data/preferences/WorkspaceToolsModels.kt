package com.example.data.preferences

import com.example.domain.model.ActionType
import com.example.domain.model.MacroAction
import java.util.UUID
import kotlinx.serialization.Serializable

enum class DashboardTool(val label: String, val testTag: String) {
  ADD_MACRO("Add macro", "tool_card_add_macro"),
  ACTION_RECORDER("Record", "tool_card_action_recorder"),
  ACTION_BLOCK("Action block", "tool_card_action_block"),
  IMPORT_EXPORT("Import & export", "tool_card_import_export"),
  GLOBAL_VARIABLES("Global variables", "tool_card_global_variables"),
  STOP_WATCHES("Stop watches", "tool_card_stop_watches"),
  PLUGINS("Plugins", "tool_card_plugins"),
  CELL_TOWERS("Cell towers", "tool_card_cell_towers"),
  GEO_FENCES("Geo fences", "tool_card_geo_fences"),
  NOTIFICATION_BAR("Notification bar options", "tool_card_notification_bar"),
  REMOTE_CONTROL("Remote control", "tool_card_remote_control"),
  WIDGETS("Widgets", "tool_card_widgets"),
  SHARED_SCENES("Shared scenes", "tool_card_shared_scenes"),
}

@Serializable
enum class GlobalVarType(val label: String) {
  STRING("Text"),
  NUMBER("Number"),
  BOOLEAN("Boolean"),
}

@Serializable
data class ActionBlockItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String,
  val actions: List<MacroAction> = emptyList(),
)

@Serializable
data class GlobalVariableItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val type: GlobalVarType = GlobalVarType.STRING,
  val value: String = "",
)

@Serializable
data class StopwatchItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val accumulatedMs: Long = 0L,
  val startedAtMs: Long? = null,
) {
  val isRunning: Boolean
    get() = startedAtMs != null

  fun elapsedAt(nowMs: Long): Long {
    val active = startedAtMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
    return accumulatedMs + active
  }
}

@Serializable
data class PluginModuleItem(
  val id: String,
  val name: String,
  val description: String,
  val category: String,
  val isEnabled: Boolean = true,
)

@Serializable
data class CellTowerGroupItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val cellIdsCsv: String,
  val isInsideZone: Boolean = false,
  val isEnabled: Boolean = true,
)

@Serializable
data class GeoFenceZoneItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val radiusMeters: Int = 250,
  val isInsideZone: Boolean = false,
  val isEnabled: Boolean = true,
)

@Serializable
data class NotificationBarSlotItem(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val macroName: String,
  val isEnabled: Boolean = true,
)

@Serializable
data class NotificationBarConfig(
  val showOngoingBanner: Boolean = true,
  val compactStyle: Boolean = false,
  val showQuickButtons: Boolean = true,
  val slots: List<NotificationBarSlotItem> = emptyList(),
)

@Serializable
data class RemoteCommandItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val commandKey: String,
  val targetMacroName: String,
  val triggerCount: Int = 0,
)

@Serializable
data class RemoteControlConfig(
  val isEnabled: Boolean = false,
  val deviceToken: String = "PD-7482-SYNC",
  val requirePin: Boolean = true,
  val endpointUrl: String = "https://remote.pulsedroid.local/v1/trigger",
  val commands: List<RemoteCommandItem> = emptyList(),
)

@Serializable
data class HomeWidgetTileItem(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val macroName: String,
  val styleLabel: String = "Tile Button",
  val isEnabled: Boolean = true,
)

@Serializable
data class SharedSceneItem(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val author: String,
  val category: String,
  val summary: String,
  val actions: List<MacroAction> = emptyList(),
  val isInstalled: Boolean = false,
)

@Serializable
data class WorkspaceToolsState(
  val initialized: Boolean = false,
  val actionBlocks: List<ActionBlockItem> = emptyList(),
  val globalVariables: List<GlobalVariableItem> = emptyList(),
  val stopwatches: List<StopwatchItem> = emptyList(),
  val plugins: List<PluginModuleItem> = emptyList(),
  val cellTowers: List<CellTowerGroupItem> = emptyList(),
  val geoFences: List<GeoFenceZoneItem> = emptyList(),
  val notificationBar: NotificationBarConfig = defaultNotificationBarConfig(),
  val remoteControl: RemoteControlConfig = defaultRemoteControlConfig(),
  val widgetTiles: List<HomeWidgetTileItem> = defaultWidgetTiles(),
  val sharedScenes: List<SharedSceneItem> = defaultSharedScenes(),
)

internal fun defaultNotificationBarConfig(): NotificationBarConfig =
  NotificationBarConfig(
    showOngoingBanner = true,
    compactStyle = false,
    showQuickButtons = true,
    slots =
      listOf(
        NotificationBarSlotItem(id = "nb_mute", label = "Focus Mute", macroName = "Focus Mode", isEnabled = true),
        NotificationBarSlotItem(id = "nb_boost", label = "Bright 80%", macroName = "Morning Boost", isEnabled = true),
        NotificationBarSlotItem(id = "nb_night", label = "Night Quiet", macroName = "Night Sleep", isEnabled = true),
      ),
  )

internal fun defaultRemoteControlConfig(): RemoteControlConfig =
  RemoteControlConfig(
    isEnabled = true,
    deviceToken = "PD-7482-SYNC",
    requirePin = true,
    endpointUrl = "https://remote.pulsedroid.local/v1/trigger",
    commands =
      listOf(
        RemoteCommandItem(
          id = "rc_lock",
          name = "Remote Focus Mode",
          commandKey = "focus_on",
          targetMacroName = "Quiet Focus",
          triggerCount = 2,
        ),
        RemoteCommandItem(
          id = "rc_ping",
          name = "Device Beep & Flash",
          commandKey = "ping_alert",
          targetMacroName = "Finder Alert",
          triggerCount = 1,
        ),
      ),
  )

internal fun defaultWidgetTiles(): List<HomeWidgetTileItem> =
  listOf(
    HomeWidgetTileItem(
      id = "wg_focus",
      title = "Focus Toggle",
      macroName = "Focus Mode",
      styleLabel = "Square Tile",
      isEnabled = true,
    ),
    HomeWidgetTileItem(
      id = "wg_battery",
      title = "Eco Saver",
      macroName = "Battery Saver",
      styleLabel = "Compact Pill",
      isEnabled = true,
    ),
    HomeWidgetTileItem(
      id = "wg_vibrate",
      title = "Silent Desk",
      macroName = "Quiet Desk",
      styleLabel = "Square Tile",
      isEnabled = false,
    ),
  )

internal fun defaultSharedScenes(): List<SharedSceneItem> =
  listOf(
    SharedSceneItem(
      id = "sc_commute",
      title = "Commute Ready",
      author = "@pulse_community",
      category = "Travel",
      summary = "Media volume 75% + Brightness 70% + Ready notification",
      actions =
        listOf(
          MacroAction(
            id = "sc_a1",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 70%",
            summary = "70%",
            params = mapOf("percent" to "70"),
          ),
          MacroAction(
            id = "sc_a2",
            type = ActionType.SHOW_NOTIFICATION,
            label = "Commute Active",
            summary = "Navigation Ready",
            params = mapOf("title" to "Commute Scene", "message" to "Display and audio ready for travel"),
          ),
        ),
    ),
    SharedSceneItem(
      id = "sc_deepwork",
      title = "Deep Focus Desk",
      author = "@studio_ops",
      category = "Productivity",
      summary = "Enable DND, dim screen to 30%, and send gentle haptic pulse",
      actions =
        listOf(
          MacroAction(
            id = "sc_b1",
            type = ActionType.SET_DND_MODE,
            label = "Do Not Disturb On",
            summary = "Priority",
            params = mapOf("enabled" to "true"),
          ),
          MacroAction(
            id = "sc_b2",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 30%",
            summary = "30%",
            params = mapOf("percent" to "30"),
          ),
          MacroAction(
            id = "sc_b3",
            type = ActionType.HAPTIC_VIBRATE,
            label = "Haptic Cue",
            summary = "60ms",
            params = mapOf("durationMs" to "60"),
          ),
        ),
    ),
    SharedSceneItem(
      id = "sc_night",
      title = "Night Bedtime Guard",
      author = "@sleep_lab",
      category = "Wellness",
      summary = "Ultra-dim 12% brightness + DND active until morning",
      actions =
        listOf(
          MacroAction(
            id = "sc_c1",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 12%",
            summary = "12%",
            params = mapOf("percent" to "12"),
          ),
          MacroAction(
            id = "sc_c2",
            type = ActionType.SET_DND_MODE,
            label = "Do Not Disturb On",
            summary = "Silent",
            params = mapOf("enabled" to "true"),
          ),
        ),
    ),
  )

internal fun defaultSeedWorkspaceState(): WorkspaceToolsState =
  WorkspaceToolsState(
    initialized = true,
    actionBlocks =
      listOf(
        ActionBlockItem(
          id = "ab_focus",
          name = "Focus Dim & Mute",
          description = "Dim screen to 25%, enable DND, and give haptic pulse",
          actions =
            listOf(
              MacroAction(
                id = "ab_act_1",
                type = ActionType.SET_BRIGHTNESS,
                label = "Brightness 25%",
                summary = "25%",
                params = mapOf("percent" to "25"),
              ),
              MacroAction(
                id = "ab_act_2",
                type = ActionType.SET_DND_MODE,
                label = "Do Not Disturb On",
                summary = "Priority",
                params = mapOf("enabled" to "true"),
              ),
              MacroAction(
                id = "ab_act_3",
                type = ActionType.HAPTIC_VIBRATE,
                label = "Pulse 70ms",
                summary = "70ms",
                params = mapOf("durationMs" to "70"),
              ),
            ),
        ),
        ActionBlockItem(
          id = "ab_wake",
          name = "Bright Quick Boost",
          description = "Raise screen brightness to 85% and post ready alert",
          actions =
            listOf(
              MacroAction(
                id = "ab_act_4",
                type = ActionType.SET_BRIGHTNESS,
                label = "Brightness 85%",
                summary = "85%",
                params = mapOf("percent" to "85"),
              ),
              MacroAction(
                id = "ab_act_5",
                type = ActionType.SHOW_NOTIFICATION,
                label = "Ready Notification",
                summary = "Display Boosted",
                params = mapOf("title" to "Action Block", "message" to "Display boosted cleanly"),
              ),
            ),
        ),
      ),
    globalVariables =
      listOf(
        GlobalVariableItem(id = "gv_work", name = "work_mode", type = GlobalVarType.BOOLEAN, value = "false"),
        GlobalVariableItem(id = "gv_runs", name = "daily_runs", type = GlobalVarType.NUMBER, value = "0"),
        GlobalVariableItem(id = "gv_profile", name = "active_profile", type = GlobalVarType.STRING, value = "Default"),
      ),
    stopwatches =
      listOf(
        StopwatchItem(id = "sw_session", name = "Automation Session"),
        StopwatchItem(id = "sw_focus", name = "Focus Timer"),
      ),
    plugins =
      listOf(
        PluginModuleItem(
          id = "pl_accessibility",
          name = "Accessibility UI & Gesture Plugin",
          description = "Cross-app screen taps, swipes & node click actions",
          category = "UI Control",
          isEnabled = true,
        ),
        PluginModuleItem(
          id = "pl_system_settings",
          name = "System Settings Bridge",
          description = "Brightness, Do Not Disturb, Auto-Rotate & Audio streams",
          category = "System",
          isEnabled = true,
        ),
        PluginModuleItem(
          id = "pl_sensors",
          name = "Sensor & Shake Listener",
          description = "Accelerometer shake gesture & battery state triggers",
          category = "Sensors",
          isEnabled = true,
        ),
        PluginModuleItem(
          id = "pl_script",
          name = "PulseScript Interpreter",
          description = "Execute custom automation scripts and loops",
          category = "Scripting",
          isEnabled = true,
        ),
        PluginModuleItem(
          id = "pl_webhook",
          name = "Webhook & Intent Bridge",
          description = "Trigger external REST webhooks and broadcast events",
          category = "Network",
          isEnabled = false,
        ),
      ),
    cellTowers =
      listOf(
        CellTowerGroupItem(
          id = "ct_home",
          name = "Home Neighborhood",
          cellIdsCsv = "310-410-18421, 310-410-18422",
          isInsideZone = true,
          isEnabled = true,
        ),
        CellTowerGroupItem(
          id = "ct_office",
          name = "Office District",
          cellIdsCsv = "310-410-55019, 310-410-55020",
          isInsideZone = false,
          isEnabled = false,
        ),
      ),
    geoFences =
      listOf(
        GeoFenceZoneItem(
          id = "gf_home",
          name = "Home Zone",
          latitude = 37.4220,
          longitude = -122.0841,
          radiusMeters = 200,
          isInsideZone = true,
          isEnabled = true,
        ),
        GeoFenceZoneItem(
          id = "gf_office",
          name = "Workplace",
          latitude = 37.3861,
          longitude = -122.0839,
          radiusMeters = 350,
          isInsideZone = false,
          isEnabled = true,
        ),
      ),
    notificationBar = defaultNotificationBarConfig(),
    remoteControl = defaultRemoteControlConfig(),
    widgetTiles = defaultWidgetTiles(),
    sharedScenes = defaultSharedScenes(),
  )
