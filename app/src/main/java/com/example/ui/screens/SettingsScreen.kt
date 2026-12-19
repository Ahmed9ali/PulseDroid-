package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.domain.model.Macro
import com.example.engine.ClearDataBackend
import com.example.engine.MacroBackupCodec
import com.example.engine.PulseOtpNotificationListenerService
import com.example.engine.ScheduleAlarmScheduler
import com.example.engine.ShizukuStatus
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AccountProfile
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.engine.SystemDiagnostics
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.PhysicsSwitch
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  account: AccountProfile,
  nowMs: Long,
  diagnostics: SystemDiagnostics,
  isServiceRunning: Boolean,
  isAccessibilityConnected: Boolean,
  onOpenAccountSheet: () -> Unit,
  onToggleBackgroundEngine: (Boolean) -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetDynamicColor: (Boolean) -> Unit,
  onSetHapticsEnabled: (Boolean) -> Unit,
  onSetShakeSensitivity: (Float) -> Unit,
  onRefreshDiagnostics: () -> Unit,
  shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
  clearDataBackend: ClearDataBackend = ClearDataBackend.UNAVAILABLE,
  otpListenerEnabled: Boolean = false,
  onRequestShizukuPermission: () -> Unit = {},
  onOpenSchedules: () -> Unit = {},
  allMacros: List<Macro> = emptyList(),
  onImportMacros: (List<Macro>) -> Unit = {},
  onNotifyMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }

  val exportAllLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        val jsonText = MacroBackupCodec.exportMacrosJson(allMacros)
        val written =
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(jsonText.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")
          }
        onNotifyMessage(
          if (written.isSuccess) "Exported ${allMacros.size} macro(s) (secrets redacted)"
          else "Export failed: ${written.exceptionOrNull()?.message ?: "unknown error"}"
        )
      }
    }

  val importAllLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        runCatching {
          val raw =
            context.contentResolver.openInputStream(uri)?.use { input ->
              input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected file")
          MacroBackupCodec.importMacrosJson(raw).getOrThrow()
        }
          .onSuccess { imported ->
            if (imported.isEmpty()) {
              onNotifyMessage("No macros found in backup file")
            } else {
              haptics.confirm()
              onImportMacros(imported)
            }
          }
          .onFailure { err ->
            onNotifyMessage("Import failed: ${err.message ?: "invalid JSON"}")
          }
      }
    }

  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshDiagnostics()
    }

  val accessibilityActive = isAccessibilityConnected || diagnostics.isAccessibilityActive
  val exactAlarmsOk = ScheduleAlarmScheduler.canScheduleExactAlarms(context)
  val batteryExemptOk = ScheduleAlarmScheduler.isIgnoringBatteryOptimizations(context)
  val engineGroupCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 8 else 7
  val hapticsGroupCount = 2

  val itemColors =
    ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Settings",
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Account")
        SegmentedListItem(
          onClick = {
            haptics.click()
            onOpenAccountSheet()
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
          colors = itemColors,
          modifier = Modifier.testTag("settings_account_item"),
          leadingContent = {
            SettingsLeadingIcon(
              icon = Icons.Filled.AccountCircle,
              active = account.hasAccount || account.isPremium,
            )
          },
          supportingContent = {
            val statusSummary =
              if (account.hasAccount) {
                "${account.fullName} • ${account.status(nowMs).badgeText}"
              } else {
                "Create account • ${account.formattedTrialCountdown(nowMs)}"
              }
            Text(
              text = statusSummary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          },
          trailingContent = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              StatusBadge(
                isGranted = account.isPremium || !account.isTrialExpired(nowMs),
                activeText = if (account.isPremium) "Pro" else "2-Day Free",
                pendingText = "Expired",
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Manage Account",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
        ) {
          Text("Manage Account")
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Appearance")
        SegmentedListItem(
          onClick = {
            haptics.click()
            showAppearanceSheet = true
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
          colors = itemColors,
          modifier = Modifier.testTag("settings_appearance_item"),
          leadingContent = {
            SettingsLeadingIcon(icon = Icons.Filled.Palette, active = true)
          },
          supportingContent = {
            val appearanceSummary =
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "Theme: ${preferences.themeMode.label} • " +
                  if (preferences.dynamicColor) "Dynamic color on" else "System blue"
              } else {
                "Theme: ${preferences.themeMode.label}"
              }
            Text(
              text = appearanceSummary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          },
          trailingContent = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              StatusBadge(
                isGranted = true,
                activeText = preferences.themeMode.label,
                pendingText = preferences.themeMode.label,
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Appearance Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
        ) {
          Text("Appearance")
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Automation & Permissions")
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
          SegmentedListItem(
            onClick = { onToggleBackgroundEngine(!preferences.backgroundEngineEnabled) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = engineGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.SettingsSuggest,
                active = preferences.backgroundEngineEnabled,
              )
            },
            supportingContent = {
              Text(
                if (isServiceRunning) "Running foreground listener & periodic ticks"
                else "Paused — enable for automatic background triggers"
              )
            },
            trailingContent = {
              PhysicsSwitch(
                checked = preferences.backgroundEngineEnabled,
                onCheckedChange = onToggleBackgroundEngine,
                modifier = Modifier.testTag("settings_engine_switch"),
              )
            },
          ) {
            Text("Persistent Background Service")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              runCatching {
                context.startActivity(
                  Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
              }
            },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = engineGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.AccessibilityNew,
                active = accessibilityActive,
              )
            },
            supportingContent = {
              Text(
                if (accessibilityActive) "Active — taps, swipes & app triggers ready"
                else "Required for screen taps, swipes & action capture"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = accessibilityActive, pendingText = "Set up")
            },
          ) {
            Text("Accessibility UI & Gesture Engine")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              runCatching {
                val intent =
                  Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                context.startActivity(intent)
              }
            },
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = engineGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.Brightness6,
                active = diagnostics.canWriteSettings,
              )
            },
            supportingContent = {
              Text(
                if (diagnostics.canWriteSettings) "Granted — brightness & auto-rotate automated"
                else "Needed for brightness & auto-rotate actions"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = diagnostics.canWriteSettings, pendingText = "Grant")
            },
          ) {
            Text("Modify System Settings")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              runCatching {
                context.startActivity(
                  Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
              }
            },
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = engineGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.DoNotDisturbOn,
                active = diagnostics.hasDndPolicyAccess,
              )
            },
            supportingContent = {
              Text(
                if (diagnostics.hasDndPolicyAccess) "Granted — Do Not Disturb automation ready"
                else "Needed to toggle Do Not Disturb mode"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = diagnostics.hasDndPolicyAccess, pendingText = "Grant")
            },
          ) {
            Text("Do Not Disturb Policy Access")
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SegmentedListItem(
              onClick = {
                haptics.click()
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              },
              shapes = ListItemDefaults.segmentedShapes(index = 4, count = engineGroupCount),
              colors = itemColors,
              leadingContent = {
                SettingsLeadingIcon(
                  icon = Icons.Filled.NotificationsActive,
                  active = diagnostics.hasPostNotifications,
                )
              },
              supportingContent = {
                Text(
                  if (diagnostics.hasPostNotifications)
                    "Granted — macro alerts & engine status active"
                  else "Required for macro alert notifications on Android 13+"
                )
              },
              trailingContent = {
                StatusBadge(isGranted = diagnostics.hasPostNotifications, pendingText = "Allow")
              },
            ) {
              Text("Post Notifications")
            }
          }

          val otpIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 5 else 4
          SegmentedListItem(
            onClick = {
              haptics.click()
              PulseOtpNotificationListenerService.openSettings(context)
            },
            shapes = ListItemDefaults.segmentedShapes(index = otpIdx, count = engineGroupCount),
            colors = itemColors,
            modifier = Modifier.testTag("settings_otp_listener_item"),
            leadingContent = {
              SettingsLeadingIcon(icon = Icons.Filled.Sms, active = otpListenerEnabled)
            },
            supportingContent = {
              Text(
                if (otpListenerEnabled)
                  "Active — Wait for OTP reads verification codes securely (masked)"
                else "Enable Notification Access for automatic OTP capture"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = otpListenerEnabled, pendingText = "Enable")
            },
          ) {
            Text("OTP Notification Listener")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              ScheduleAlarmScheduler.openExactAlarmSettings(context)
            },
            shapes = ListItemDefaults.segmentedShapes(index = otpIdx + 1, count = engineGroupCount),
            colors = itemColors,
            modifier = Modifier.testTag("settings_exact_alarms_item"),
            leadingContent = {
              SettingsLeadingIcon(icon = Icons.Filled.Alarm, active = exactAlarmsOk)
            },
            supportingContent = {
              Text(
                if (exactAlarmsOk) "Allowed — scheduled runs trigger on time"
                else "Grant exact alarm access on Android 12+ for schedules"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = exactAlarmsOk, pendingText = "Allow")
            },
          ) {
            Text("Exact Alarms (Schedules)")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              ScheduleAlarmScheduler.openBatteryOptimizationSettings(context)
            },
            shapes = ListItemDefaults.segmentedShapes(index = otpIdx + 2, count = engineGroupCount),
            colors = itemColors,
            modifier = Modifier.testTag("settings_battery_opt_item"),
            leadingContent = {
              SettingsLeadingIcon(icon = Icons.Filled.BatteryAlert, active = batteryExemptOk)
            },
            supportingContent = {
              Text(
                if (batteryExemptOk) "Exempt — background & scheduled runs stay reliable"
                else "Disable battery optimization for reliable unattended runs"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = batteryExemptOk, pendingText = "Exempt")
            },
          ) {
            Text("Battery Optimization Exemption")
          }
        }
      }

      // Clear App Data Backend & Shizuku status card
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Clear App Data & Shizuku")
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("settings_shizuku_card"),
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
              SettingsLeadingIcon(
                icon = Icons.Filled.CleaningServices,
                active = clearDataBackend != ClearDataBackend.UNAVAILABLE,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Active Backend: ${clearDataBackend.label}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                  text = clearDataBackend.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Filled.Terminal,
                  contentDescription = null,
                  tint =
                    if (shizukuStatus == ShizukuStatus.READY) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Shizuku Status",
                  style = MaterialTheme.typography.labelLarge,
                )
              }
              StatusBadge(
                isGranted = shizukuStatus == ShizukuStatus.READY,
                activeText = shizukuStatus.label,
                pendingText = shizukuStatus.label,
              )
            }

            if (shizukuStatus == ShizukuStatus.PERMISSION_NEEDED) {
              FilledTonalButton(
                onClick = {
                  haptics.confirm()
                  onRequestShizukuPermission()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("request_shizuku_permission_button"),
              ) {
                Text("Grant Shizuku Permission")
              }
            } else if (shizukuStatus != ShizukuStatus.READY) {
              Text(
                text = stringResource(R.string.shizuku_setup_steps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        SegmentedListItem(
          onClick = {
            haptics.click()
            onOpenSchedules()
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
          colors = itemColors,
          modifier = Modifier.testTag("settings_schedules_item"),
          leadingContent = {
            SettingsLeadingIcon(icon = Icons.Filled.Schedule, active = true)
          },
          supportingContent = {
            Text("Manage one-time, daily, and weekday automated runs")
          },
          trailingContent = {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = "Open Schedules",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
        ) {
          Text("Schedules")
        }

        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("settings_backup_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Macro Library Backup",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = "Export all ${allMacros.size} macro(s) to JSON (secrets redacted) or import a backup file.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  haptics.click()
                  exportAllLauncher.launch("pulsedroid_macros_backup.json")
                },
                enabled = allMacros.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_export_all_button"),
              ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Export All", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = {
                  haptics.click()
                  importAllLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_import_all_button"),
              ) {
                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Import JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Haptics & Sensors")
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
          SegmentedListItem(
            onClick = { onSetHapticsEnabled(!preferences.hapticsEnabled) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = hapticsGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.Vibration,
                active = preferences.hapticsEnabled,
              )
            },
            supportingContent = {
              Text("Spring ticks, toggle snaps & execution confirmation pulses")
            },
            trailingContent = {
              PhysicsSwitch(
                checked = preferences.hapticsEnabled,
                onCheckedChange = onSetHapticsEnabled,
                modifier = Modifier.testTag("haptics_switch"),
              )
            },
          ) {
            Text("Tactile Haptic Feedback")
          }

          SegmentedListItem(
            onClick = { haptics.tick() },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = hapticsGroupCount),
            colors = itemColors,
            leadingContent = {
              SettingsLeadingIcon(icon = Icons.Filled.Sensors, active = true)
            },
            supportingContent = {
              Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(
                  text =
                    "${String.format(Locale.US, "%.1f", preferences.shakeSensitivity)} m/s² sensitivity",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                  value = preferences.shakeSensitivity,
                  onValueChange = {
                    haptics.tick()
                    onSetShakeSensitivity(it)
                  },
                  valueRange = 11f..22f,
                  colors =
                    SliderDefaults.colors(
                      thumbColor = MaterialTheme.colorScheme.primary,
                      activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
              }
            },
          ) {
            Text("Shake Trigger Threshold")
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("settings_terms_notice"),
      ) {
        Text(
          text = stringResource(R.string.automation_terms_notice),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(14.dp),
        )
      }
    }
  }

  if (showAppearanceSheet) {
    AppearanceSheet(
      themeMode = preferences.themeMode,
      dynamicColor = preferences.dynamicColor,
      onSetThemeMode = onSetThemeMode,
      onSetDynamicColor = onSetDynamicColor,
      onDismiss = { showAppearanceSheet = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSheet(
  themeMode: ThemeMode,
  dynamicColor: Boolean,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetDynamicColor: (Boolean) -> Unit,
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
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Appearance",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Theme mode & color palette",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close Appearance")
        }
      }

      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Current: ${themeMode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          ExpressiveConnectedFilterGroup(
            items = ThemeMode.entries,
            selectedItem = themeMode,
            labelProvider = { it.label },
            onSelect = onSetThemeMode,
            modifier = Modifier.testTag("theme_mode_group"),
          )
        }
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Surface(
          onClick = { onSetDynamicColor(!dynamicColor) },
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.ColorLens,
              contentDescription = null,
              tint =
                if (dynamicColor) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Material You Dynamic Color", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Match wallpaper colors instead of System Blue",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            PhysicsSwitch(
              checked = dynamicColor,
              onCheckedChange = onSetDynamicColor,
              modifier = Modifier.testTag("dynamic_color_switch"),
            )
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
private fun SettingsGroupLabel(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 8.dp),
  )
}

@Composable
private fun SettingsLeadingIcon(icon: ImageVector, active: Boolean) {
  Icon(
    imageVector = icon,
    contentDescription = null,
    tint =
      if (active) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.size(22.dp),
  )
}

@Composable
private fun StatusBadge(
  isGranted: Boolean,
  pendingText: String,
  activeText: String = "Active",
) {
  Surface(
    shape = RoundedCornerShape(15.dp),
    color =
      if (isGranted) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Text(
      text = if (isGranted) activeText else pendingText,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      color =
        if (isGranted) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}
