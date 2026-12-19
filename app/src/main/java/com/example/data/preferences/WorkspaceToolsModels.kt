package com.example.data.preferences

import com.example.domain.model.ActionType
import com.example.domain.model.ConstraintType
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroConstraint
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.engine.ScheduledRunItem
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
  LOGS("Logs", "tool_card_logs"),
  MY_DATA("My data", "home_my_data_card"),
  MY_SCRIPTS("My scripts", "home_my_scripts_card"),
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
data class MacroTemplateItem(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val description: String,
  val author: String,
  val authorBadge: String = "Community",
  val authorScore: Int = 100,
  val category: MacroCategory = MacroCategory.SYSTEM,
  val rating: Float = 4.7f,
  val ratingCount: Int = 24,
  val userRated: Int = 0,
  val downloads: Int = 180,
  val createdAtMs: Long = System.currentTimeMillis(),
  val triggers: List<MacroTrigger> = emptyList(),
  val constraints: List<MacroConstraint> = emptyList(),
  val actions: List<MacroAction> = emptyList(),
  val isUsed: Boolean = false,
  val isUserUploaded: Boolean = false,
)

@Serializable
data class DefaultDataField(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val value: String,
  val isSecret: Boolean = false,
)

@Serializable
data class DefaultDataProfile(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val fields: List<DefaultDataField> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class GroupDataEntry(
  val id: String = UUID.randomUUID().toString(),
  val value: String,
  val label: String = "",
  val isEnabled: Boolean = true,
)

@Serializable
data class DataGroupItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val entries: List<GroupDataEntry> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class GroupDataWorkspace(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val groups: List<DataGroupItem> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class DataTableRow(
  val id: String = UUID.randomUUID().toString(),
  val cells: Map<String, String> = emptyMap(),
)

@Serializable
data class DataTableItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val columns: List<String> = emptyList(),
  val rows: List<DataTableRow> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
  val secretColumns: Set<String> = emptySet(),
)

@Serializable
data class MyDataBackupPayload(
  val version: Int = 1,
  val exportedAtMs: Long = System.currentTimeMillis(),
  val defaultDataProfiles: List<DefaultDataProfile> = emptyList(),
  val groupDataWorkspaces: List<GroupDataWorkspace> = emptyList(),
  val dataTables: List<DataTableItem> = emptyList(),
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
  val templates: List<MacroTemplateItem> = defaultMacroTemplates(),
  val defaultDataProfiles: List<DefaultDataProfile> = emptyList(),
  val groupDataWorkspaces: List<GroupDataWorkspace> = emptyList(),
  val dataTables: List<DataTableItem> = emptyList(),
  val schedules: List<ScheduledRunItem> = emptyList(),
  val tableRowCursors: Map<String, Int> = emptyMap(),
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
    templates = defaultMacroTemplates(),
  )

internal fun defaultMacroTemplates(): List<MacroTemplateItem> {
  val baseTime = 1_765_000_000_000L
  return listOf(
    MacroTemplateItem(
      id = "tpl_battery_guardian",
      title = "Smart Battery Guardian",
      description = "Dims display to 25% and notifies you when battery drops below 20% while unplugged.",
      author = "@battery_lab",
      authorBadge = "Top Creator",
      authorScore = 980,
      category = MacroCategory.BATTERY,
      rating = 4.9f,
      ratingCount = 312,
      downloads = 4280,
      createdAtMs = baseTime - 3_600_000L * 18,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_1",
            type = TriggerType.BATTERY_LEVEL,
            label = "Battery ≤ 20%",
            summary = "Below 20%",
            params = mapOf("threshold" to "20", "direction" to "below"),
          )
        ),
      constraints =
        listOf(
          MacroConstraint(
            id = "tpl_cn_1",
            type = ConstraintType.SCREEN_IS_ON,
            label = "Screen Is On",
            summary = "Awake only",
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_1",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 25%",
            summary = "25%",
            params = mapOf("percent" to "25"),
          ),
          MacroAction(
            id = "tpl_ac_2",
            type = ActionType.SHOW_NOTIFICATION,
            label = "Low Power Alert",
            summary = "Eco profile applied",
            params = mapOf("title" to "Smart Battery Guardian", "message" to "Brightness lowered to 25% to save power."),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_deep_focus",
      title = "Deep Focus Desk",
      description = "Enables Do Not Disturb, dims display to 35%, and vibrates gently for uninterrupted focus.",
      author = "@studio_ops",
      authorBadge = "Top Creator",
      authorScore = 940,
      category = MacroCategory.PRODUCTIVITY,
      rating = 4.8f,
      ratingCount = 245,
      downloads = 3650,
      createdAtMs = baseTime - 3_600_000L * 4,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_2",
            type = TriggerType.MANUAL_QUICK,
            label = "Quick Focus Toggle",
            summary = "Manual / Tile",
          )
        ),
      constraints =
        listOf(
          MacroConstraint(
            id = "tpl_cn_2",
            type = ConstraintType.WEEKDAY_ONLY,
            label = "Weekdays Only",
            summary = "Mon–Fri",
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_3",
            type = ActionType.SET_DND_MODE,
            label = "Do Not Disturb On",
            summary = "Priority only",
            params = mapOf("enabled" to "true"),
          ),
          MacroAction(
            id = "tpl_ac_4",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 35%",
            summary = "35%",
            params = mapOf("percent" to "35"),
          ),
          MacroAction(
            id = "tpl_ac_5",
            type = ActionType.HAPTIC_VIBRATE,
            label = "Pulse 60ms",
            summary = "60ms",
            params = mapOf("durationMs" to "60"),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_shake_torch",
      title = "Shake to Toggle Torch",
      description = "Quickly shake your device to toggle the flashlight with crisp tactile feedback.",
      author = "@alex_automates",
      authorBadge = "Top Creator",
      authorScore = 1050,
      category = MacroCategory.SYSTEM,
      rating = 4.9f,
      ratingCount = 418,
      downloads = 5920,
      createdAtMs = baseTime - 3_600_000L * 48,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_3",
            type = TriggerType.SHAKE_DEVICE,
            label = "Shake Device",
            summary = "Accelerometer gesture",
          )
        ),
      constraints =
        listOf(
          MacroConstraint(
            id = "tpl_cn_3",
            type = ConstraintType.BATTERY_ABOVE,
            label = "Battery > 10%",
            summary = "Above 10%",
            params = mapOf("percent" to "10"),
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_6",
            type = ActionType.TOGGLE_FLASHLIGHT,
            label = "Toggle Flashlight",
            summary = "Toggle torch",
            params = mapOf("mode" to "toggle"),
          ),
          MacroAction(
            id = "tpl_ac_7",
            type = ActionType.HAPTIC_VIBRATE,
            label = "Confirm Pulse",
            summary = "75ms",
            params = mapOf("durationMs" to "75"),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_bedtime_guard",
      title = "Night Bedtime Guard",
      description = "Automatically dims brightness to 12%, silences interruptions, and lowers ring volume at night.",
      author = "@sleep_lab",
      authorBadge = "Verified",
      authorScore = 820,
      category = MacroCategory.SYSTEM,
      rating = 4.7f,
      ratingCount = 164,
      downloads = 2190,
      createdAtMs = baseTime - 3_600_000L * 2,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_4",
            type = TriggerType.TIME_INTERVAL,
            label = "Every 60 min",
            summary = "Night check",
            params = mapOf("minutes" to "60"),
          )
        ),
      constraints =
        listOf(
          MacroConstraint(
            id = "tpl_cn_4",
            type = ConstraintType.TIME_WINDOW,
            label = "22:00 – 06:30",
            summary = "Night hours",
            params = mapOf("startHour" to "22", "endHour" to "6"),
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_8",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 12%",
            summary = "12%",
            params = mapOf("percent" to "12"),
          ),
          MacroAction(
            id = "tpl_ac_9",
            type = ActionType.SET_DND_MODE,
            label = "Do Not Disturb On",
            summary = "Silent",
            params = mapOf("enabled" to "true"),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_charger_boost",
      title = "Desk Charger Boost",
      description = "Raises brightness to 80% and enables auto-rotate whenever fast charging starts.",
      author = "@pulse_community",
      authorBadge = "Verified",
      authorScore = 870,
      category = MacroCategory.BATTERY,
      rating = 4.6f,
      ratingCount = 129,
      downloads = 1780,
      createdAtMs = baseTime - 3_600_000L * 9,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_5",
            type = TriggerType.CHARGING_STATE,
            label = "Charger Connected",
            summary = "On plug-in",
            params = mapOf("state" to "connected"),
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_10",
            type = ActionType.SET_BRIGHTNESS,
            label = "Brightness 80%",
            summary = "80%",
            params = mapOf("percent" to "80"),
          ),
          MacroAction(
            id = "tpl_ac_11",
            type = ActionType.SET_AUTO_ROTATE,
            label = "Auto-Rotate On",
            summary = "Enabled",
            params = mapOf("enabled" to "true"),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_headset_commute",
      title = "Headset Commute Audio",
      description = "Sets media volume to 70% and posts a travel status notification when headphones connect.",
      author = "@audio_flow",
      authorBadge = "Community",
      authorScore = 690,
      category = MacroCategory.PRODUCTIVITY,
      rating = 4.5f,
      ratingCount = 98,
      downloads = 1410,
      createdAtMs = baseTime - 3_600_000L * 1,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_6",
            type = TriggerType.HEADSET_PLUG,
            label = "Headset Connected",
            summary = "Wired / BT audio",
            params = mapOf("state" to "connected"),
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_12",
            type = ActionType.SET_VOLUME,
            label = "Media Volume 70%",
            summary = "Media 70%",
            params = mapOf("stream" to "media", "percent" to "70"),
          ),
          MacroAction(
            id = "tpl_ac_13",
            type = ActionType.SHOW_NOTIFICATION,
            label = "Audio Ready",
            summary = "Volume 70%",
            params = mapOf("title" to "Commute Audio", "message" to "Headset volume balanced at 70%."),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_ui_autoscroll",
      title = "Hands-Free Gesture Tapper",
      description = "Accessibility gesture macro that performs a gentle tap and swipe with haptic pulse.",
      author = "@alex_automates",
      authorBadge = "Top Creator",
      authorScore = 1050,
      category = MacroCategory.UI_GESTURE,
      rating = 4.7f,
      ratingCount = 142,
      downloads = 2050,
      createdAtMs = baseTime - 3_600_000L * 6,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_7",
            type = TriggerType.MANUAL_QUICK,
            label = "Quick Gesture Run",
            summary = "One-tap gesture",
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_14",
            type = ActionType.SCREEN_SWIPE,
            label = "Smooth Scroll Swipe",
            summary = "(540,1450) → (540,650)",
            params = mapOf("startX" to "540", "startY" to "1450", "endX" to "540", "endY" to "650", "durationMs" to "320"),
          ),
          MacroAction(
            id = "tpl_ac_15",
            type = ActionType.HAPTIC_VIBRATE,
            label = "Haptic Tick",
            summary = "45ms",
            params = mapOf("durationMs" to "45"),
          ),
        ),
    ),
    MacroTemplateItem(
      id = "tpl_script_telemetry",
      title = "Battery Telemetry Script",
      description = "Runs a PulseScript snippet to read live battery % and log a formatted health alert.",
      author = "@script_smith",
      authorBadge = "Top Creator",
      authorScore = 910,
      category = MacroCategory.SCRIPTS,
      rating = 4.8f,
      ratingCount = 176,
      downloads = 2540,
      createdAtMs = baseTime - 3_600_000L * 12,
      triggers =
        listOf(
          MacroTrigger(
            id = "tpl_tr_8",
            type = TriggerType.WIFI_STATE,
            label = "Wi-Fi Connected",
            summary = "Network online",
            params = mapOf("state" to "connected"),
          )
        ),
      actions =
        listOf(
          MacroAction(
            id = "tpl_ac_16",
            type = ActionType.RUN_CUSTOM_SCRIPT,
            label = "Log Battery Health",
            summary = "PulseScript check",
            params =
              mapOf(
                "code" to "let level = battery()\nlog(\"Battery status: \" + level + \"%\")\nvibrate(50)"
              ),
          )
        ),
    ),
  )
}

