package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.example.ui.haptics.LocalHapticEngine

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
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshDiagnostics()
    }

  val accessibilityActive = isAccessibilityConnected || diagnostics.isAccessibilityActive
  val engineGroupCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 5 else 4
  val appearanceGroupCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1
  val hapticsGroupCount = 2

  val itemColors =
    ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text("Engine & Settings", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        subtitle = { Text("System permissions, theme & tactile physics") },
        scrollBehavior = scrollBehavior,
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupLabel("Account & Premium Plan")
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
          SegmentedListItem(
            onClick = {
              haptics.click()
              onOpenAccountSheet()
            },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            colors = itemColors,
            modifier = Modifier.testTag("settings_account_item"),
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.AccountCircle,
                active = account.hasAccount,
              )
            },
            supportingContent = {
              Text(
                if (account.hasAccount)
                  "${account.email.ifBlank { account.roleType.label }} • ${account.roleType.label}"
                else "Tap to create your account & manage 2-day trial"
              )
            },
            trailingContent = {
              StatusBadge(isGranted = account.hasAccount, pendingText = "Create")
            },
          ) {
            Text(if (account.hasAccount) account.fullName else "Create Account (2 Days Free)")
          }

          SegmentedListItem(
            onClick = {
              haptics.click()
              onOpenAccountSheet()
            },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            colors = itemColors,
            modifier = Modifier.testTag("settings_plan_item"),
            leadingContent = {
              SettingsLeadingIcon(
                icon = Icons.Filled.WorkspacePremium,
                active = !account.isTrialExpired(nowMs),
              )
            },
            supportingContent = { Text(account.formattedTrialCountdown(nowMs)) },
            trailingContent = {
              StatusBadge(isGranted = account.isPremium, pendingText = "Upgrade")
            },
          ) {
            Text(account.status(nowMs).badgeText)
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SettingsGroupLabel("Automation Engine & Access")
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
          }
        }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SettingsGroupLabel("Appearance")
          Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            SegmentedListItem(
              onClick = {
                haptics.tick()
                val modes = ThemeMode.entries
                onSetThemeMode(modes[(preferences.themeMode.ordinal + 1) % modes.size])
              },
              shapes = ListItemDefaults.segmentedShapes(index = 0, count = appearanceGroupCount),
              colors = itemColors,
              leadingContent = {
                SettingsLeadingIcon(icon = Icons.Filled.Palette, active = true)
              },
              supportingContent = {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text("System Blue Day theme is active by default")
                  ExpressiveConnectedFilterGroup(
                    items = ThemeMode.entries,
                    selectedItem = preferences.themeMode,
                    labelProvider = { it.label },
                    onSelect = onSetThemeMode,
                    modifier = Modifier.testTag("theme_mode_group"),
                  )
                }
              },
            ) {
              Text("Theme Mode")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              SegmentedListItem(
                onClick = { onSetDynamicColor(!preferences.dynamicColor) },
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = appearanceGroupCount),
                colors = itemColors,
                leadingContent = {
                  SettingsLeadingIcon(
                    icon = Icons.Filled.ColorLens,
                    active = preferences.dynamicColor,
                  )
                },
                supportingContent = {
                  Text("Match wallpaper colors instead of System Blue")
                },
                trailingContent = {
                  PhysicsSwitch(
                    checked = preferences.dynamicColor,
                    onCheckedChange = onSetDynamicColor,
                    modifier = Modifier.testTag("dynamic_color_switch"),
                  )
                },
              ) {
                Text("Material You Dynamic Color")
              }
            }
          }
        }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SettingsGroupLabel("Haptics & Sensor Physics")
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
                    text = "${String.format("%.1f", preferences.shakeSensitivity)} m/s² sensitivity",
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
private fun StatusBadge(isGranted: Boolean, pendingText: String) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color =
      if (isGranted) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Text(
      text = if (isGranted) "Active" else pendingText,
      style = MaterialTheme.typography.labelMedium,
      color =
        if (isGranted) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}
