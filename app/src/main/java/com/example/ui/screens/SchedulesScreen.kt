package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.engine.OemPowerHelper
import com.example.engine.RecordedStep
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.RepeatFailPolicy
import com.example.engine.RepeatRunMode
import com.example.engine.ScheduleAlarmScheduler
import com.example.engine.ScheduleCalculator
import com.example.engine.ScheduleFrequency
import com.example.engine.SchedulePreflightChecker
import com.example.engine.ScheduledRunItem
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val WEEKDAY_OPTIONS =
  listOf(
    Calendar.MONDAY to "Mon",
    Calendar.TUESDAY to "Tue",
    Calendar.WEDNESDAY to "Wed",
    Calendar.THURSDAY to "Thu",
    Calendar.FRIDAY to "Fri",
    Calendar.SATURDAY to "Sat",
    Calendar.SUNDAY to "Sun",
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen(
  schedules: List<ScheduledRunItem>,
  currentSteps: List<RecordedStep>,
  profiles: List<DefaultDataProfile>,
  tables: List<DataTableItem>,
  onSaveSchedule: (ScheduledRunItem) -> Unit,
  onToggleSchedule: (String, Boolean) -> Unit,
  onDeleteSchedule: (String) -> Unit,
  onRunNow: (ScheduledRunItem) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  var editingSchedule by remember { mutableStateOf<ScheduledRunItem?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  val lifecycleOwner = LocalLifecycleOwner.current
  var resumeTick by remember { mutableIntStateOf(0) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        resumeTick++
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val preflight = remember(schedules.size, resumeTick) { SchedulePreflightChecker.evaluate(context) }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Schedules",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("schedules_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          haptics.confirm()
          editingSchedule = null
          showCreateDialog = true
        },
        modifier = Modifier.testTag("add_schedule_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Create Schedule")
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (!preflight.exactAlarmsAllowed) {
        item(key = "inexact_alarm_banner") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("inexact_alarm_banner"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Only inexact alarms are allowed — schedules may run late",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
              Text(
                text = "Allow exact alarms so scheduled runs trigger precisely at the chosen time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
              FilledTonalButton(
                onClick = {
                  haptics.click()
                  ScheduleAlarmScheduler.openExactAlarmSettings(context)
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("open_exact_alarm_settings_button"),
              ) {
                Text("Open Exact Alarm Settings")
              }
            }
          }
        }
      }

      item(key = "oem_unattended_card") {
        val mfgLabel = remember { OemPowerHelper.manufacturerLabel() }
        val mfgHint = remember { OemPowerHelper.manufacturerGuidanceHint() }
        val needsAttention =
          !preflight.batteryOptimizationIgnored || preflight.deviceLockedWithPinOrKeyguard
        Surface(
          shape = MaterialTheme.shapes.large,
          color =
            if (needsAttention) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
          border =
            BorderStroke(
              1.dp,
              if (needsAttention) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
              else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("oem_unattended_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PowerSettingsNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Unattended Setup & Autostart ($mfgLabel)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = mfgHint,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (preflight.deviceLockedWithPinOrKeyguard) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Screen lock is active — temporary wake-lock can wake the display, but UI actions require unlocking.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = {
                  haptics.click()
                  OemPowerHelper.openAutostartOrBatterySettings(context)
                },
                modifier =
                  Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_oem_autostart_button"),
              ) {
                Text("Autostart Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              if (!preflight.batteryOptimizationIgnored) {
                OutlinedButton(
                  onClick = {
                    haptics.click()
                    ScheduleAlarmScheduler.openBatteryOptimizationSettings(context)
                  },
                  modifier =
                    Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_battery_opt_button"),
                ) {
                  Text("Battery Exempt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      item(key = "preflight_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border =
            BorderStroke(
              1.dp,
              if (preflight.canRunUnattended) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
              else MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Pre-Flight Readiness",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            PreflightRow(
              label = "Accessibility Service",
              ok = preflight.accessibilityEnabled,
              actionLabel = "Enable",
              onAction = onOpenAccessibilitySettings,
            )
            PreflightRow(
              label = "Exact Alarms (Android 12+)",
              ok = preflight.exactAlarmsAllowed,
              actionLabel = "Allow",
              onAction = { ScheduleAlarmScheduler.openExactAlarmSettings(context) },
            )
            PreflightRow(
              label = "Battery Optimization Exemption",
              ok = preflight.batteryOptimizationIgnored,
              actionLabel = "Exempt",
              onAction = { ScheduleAlarmScheduler.openBatteryOptimizationSettings(context) },
            )
            if (preflight.deviceLockedWithPinOrKeyguard) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Device currently has a PIN/keyguard lock — scheduled UI steps may fail while locked.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
            Text(
              text = stringResource(R.string.automation_terms_notice),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (schedules.isEmpty()) {
        item(key = "empty_schedules") {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "No schedules yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = "Tap + to schedule your current recorded steps once, daily, or on chosen weekdays.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(items = schedules, key = { it.id }) { item ->
          ScheduleCard(
            item = item,
            tableName = tables.firstOrNull { it.id == item.tableId }?.name,
            mayRunLate = item.isEnabled && (item.isInexactAlarm || !preflight.exactAlarmsAllowed),
            onToggle = { enabled -> onToggleSchedule(item.id, enabled) },
            onRunNow = { onRunNow(item) },
            onEdit = {
              editingSchedule = item
              showCreateDialog = true
            },
            onDelete = { onDeleteSchedule(item.id) },
          )
        }
      }
    }
  }

  if (showCreateDialog) {
    ScheduleEditorDialog(
      existing = editingSchedule,
      currentSteps = currentSteps,
      profiles = profiles,
      tables = tables,
      onSave = { saved ->
        onSaveSchedule(saved)
        showCreateDialog = false
        editingSchedule = null
      },
      onDismiss = {
        showCreateDialog = false
        editingSchedule = null
      },
    )
  }
}

@Composable
private fun PreflightRow(
  label: String,
  ok: Boolean,
  actionLabel: String,
  onAction: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.weight(1f),
    ) {
      Icon(
        imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
        contentDescription = null,
        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (!ok) {
      TextButton(
        onClick = onAction,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(actionLabel, style = MaterialTheme.typography.labelSmall)
      }
    }
  }
}

@Composable
private fun ScheduleCard(
  item: ScheduledRunItem,
  tableName: String?,
  mayRunLate: Boolean,
  onToggle: (Boolean) -> Unit,
  onRunNow: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
  val timeStr = ScheduleCalculator.formatTime(item.hour, item.minute)
  val freqStr =
    when (item.frequency) {
      ScheduleFrequency.ONCE -> "Once"
      ScheduleFrequency.DAILY -> "Daily"
      ScheduleFrequency.WEEKDAYS -> ScheduleCalculator.formatWeekdaysSummary(item)
    }
  val resolvedMode =
    RepeatRunMode.entries.firstOrNull { it.name.equals(item.runMode, ignoreCase = true) }
      ?: if (item.tableId != null) RepeatRunMode.TABLE_ROWS else RepeatRunMode.ONCE_PROFILE
  val sourceStr =
    when (resolvedMode) {
      RepeatRunMode.TABLE_ROWS ->
        "Table: ${tableName ?: "Unknown"} (rows ${item.startRow}–${if (item.endRow > 10_000) "end" else item.endRow})"
      RepeatRunMode.GENERATED_COUNT -> "${item.generatedCount} generated run(s)"
      RepeatRunMode.UNTIL_TEXT -> "Until '${item.untilText}'"
      RepeatRunMode.ONCE_PROFILE -> "Single profile run"
    }

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    modifier = Modifier.fillMaxWidth().testTag("schedule_card_${item.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$timeStr · $freqStr",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
          if (mayRunLate) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer,
              modifier = Modifier.padding(top = 4.dp).testTag("schedule_may_run_late_${item.id}"),
            ) {
              Text(
                text = "May run late",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
        Switch(checked = item.isEnabled, onCheckedChange = onToggle)
      }
      Text(
        text = sourceStr,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (item.lastResult.isNotBlank()) {
        val whenStr = item.lastRunAtMs?.let { fmt.format(Date(it)) }
        Text(
          text = "Last: ${item.lastResult}${if (whenStr != null) " ($whenStr)" else ""}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onRunNow,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Run Now")
        }
        Row {
          IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit schedule")
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = "Delete schedule",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
  existing: ScheduledRunItem?,
  currentSteps: List<RecordedStep>,
  profiles: List<DefaultDataProfile>,
  tables: List<DataTableItem>,
  onSave: (ScheduledRunItem) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf(existing?.name ?: "Scheduled Flow") }
  var frequency by remember { mutableStateOf(existing?.frequency ?: ScheduleFrequency.DAILY) }
  var weekdays by remember {
    mutableStateOf(
      existing?.weekdays?.ifEmpty { setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY) }
        ?: setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)
    )
  }
  var hourText by remember { mutableStateOf((existing?.hour ?: 9).toString()) }
  var minuteText by remember { mutableStateOf((existing?.minute ?: 0).toString()) }
  var runMode by remember {
    mutableStateOf(
      RepeatRunMode.entries.firstOrNull { it.name.equals(existing?.runMode, ignoreCase = true) }
        ?: RepeatRunMode.ONCE_PROFILE
    )
  }
  var selectedProfileId by remember { mutableStateOf(existing?.profileId ?: profiles.firstOrNull()?.id) }
  var selectedTableId by remember { mutableStateOf(existing?.tableId ?: tables.firstOrNull()?.id) }
  var startRowText by remember { mutableStateOf((existing?.startRow ?: 1).toString()) }
  var endRowText by remember {
    mutableStateOf(if (existing != null && existing.endRow < 10_000) existing.endRow.toString() else "10")
  }
  var generatedCountText by remember { mutableStateOf((existing?.generatedCount ?: 1).toString()) }
  var untilText by remember { mutableStateOf(existing?.untilText.orEmpty()) }
  var failPolicy by remember {
    mutableStateOf(
      RepeatFailPolicy.entries.firstOrNull { it.name.equals(existing?.failPolicy, ignoreCase = true) }
        ?: RepeatFailPolicy.SKIP
    )
  }
  var clearBeforeRow by remember { mutableStateOf(existing?.clearAppDataBeforeRow ?: false) }
  var clearPkg by remember {
    mutableStateOf(
      existing?.clearAppDataPackage?.ifBlank {
        currentSteps.firstOrNull { it.packageName.isNotBlank() }?.packageName.orEmpty()
      } ?: currentSteps.firstOrNull { it.packageName.isNotBlank() }?.packageName.orEmpty()
    )
  }
  var showTableMenu by remember { mutableStateOf(false) }

  val scriptText =
    remember(existing, currentSteps) {
      existing?.scriptPulseText?.takeIf { it.isNotBlank() }
        ?: RecorderPulseScriptCodec.serializeToPulseScript(currentSteps)
    }

  PulseDialog(
    onDismissRequest = onDismiss,
    overline = "Schedule",
    icon = Icons.Filled.Schedule,
    title = { Text(if (existing == null) "New Schedule" else "Edit Schedule") },
    maxHeightFraction = 0.85f,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Schedule Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = hourText,
            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
            label = { Text("Hour (0–23)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = minuteText,
            onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
            label = { Text("Minute (0–59)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ScheduleFrequency.entries.forEach { freq ->
            FilterChip(
              selected = frequency == freq,
              onClick = { frequency = freq },
              label = { Text(freq.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        if (frequency == ScheduleFrequency.WEEKDAYS) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WEEKDAY_OPTIONS.forEach { (dayConst, label) ->
              val selected = dayConst in weekdays
              FilterChip(
                selected = selected,
                onClick = {
                  weekdays =
                    if (selected && weekdays.size > 1) weekdays - dayConst else weekdays + dayConst
                },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }

        HorizontalDivider()
        Text("Data Source", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          RepeatRunMode.entries.forEach { mode ->
            FilterChip(
              selected = runMode == mode,
              onClick = { runMode = mode },
              label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        when (runMode) {
          RepeatRunMode.TABLE_ROWS -> {
            val activeTable = tables.firstOrNull { it.id == selectedTableId }
            Box(modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { if (tables.isNotEmpty()) showTableMenu = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Text(activeTable?.let { "${it.name} (${it.rows.size} rows)" } ?: "No Tables Available")
              }
              DropdownMenu(expanded = showTableMenu, onDismissRequest = { showTableMenu = false }) {
                tables.forEach { t ->
                  DropdownMenuItem(
                    text = { Text("${t.name} (${t.rows.size} rows)") },
                    onClick = {
                      selectedTableId = t.id
                      showTableMenu = false
                    },
                  )
                }
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = startRowText,
                onValueChange = { startRowText = it.filter(Char::isDigit) },
                label = { Text("From Row") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = endRowText,
                onValueChange = { endRowText = it.filter(Char::isDigit) },
                label = { Text("To Row") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }
          }
          RepeatRunMode.GENERATED_COUNT -> {
            OutlinedTextField(
              value = generatedCountText,
              onValueChange = { generatedCountText = it.filter(Char::isDigit) },
              label = { Text("Generated Runs") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RepeatRunMode.UNTIL_TEXT -> {
            OutlinedTextField(
              value = untilText,
              onValueChange = { untilText = it },
              label = { Text("Stop When Text Appears") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          RepeatRunMode.ONCE_PROFILE -> Unit
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Clear app data before each row", style = MaterialTheme.typography.bodySmall)
          Switch(checked = clearBeforeRow, onCheckedChange = { clearBeforeRow = it })
        }
        if (clearBeforeRow) {
          OutlinedTextField(
            value = clearPkg,
            onValueChange = { clearPkg = it },
            label = { Text("Package Name to Clear") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (currentSteps.isEmpty() && existing == null) {
          Text(
            text = "Tip: Record steps in Action Recorder first so this schedule saves a script snapshot.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = existing != null || currentSteps.isNotEmpty(),
        onClick = {
          val item =
            ScheduledRunItem(
              id = existing?.id ?: UUID.randomUUID().toString(),
              name = name.trim().ifBlank { "Scheduled Flow" },
              scriptPulseText = scriptText,
              frequency = frequency,
              hour = (hourText.toIntOrNull() ?: 9).coerceIn(0, 23),
              minute = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59),
              weekdays = weekdays,
              isEnabled = existing?.isEnabled ?: true,
              runMode = runMode.name,
              profileId = selectedProfileId,
              tableId = selectedTableId,
              useAllRows = runMode == RepeatRunMode.TABLE_ROWS && (endRowText.toIntOrNull() ?: 0) <= 0,
              startRow = (startRowText.toIntOrNull() ?: 1).coerceAtLeast(1),
              endRow = (endRowText.toIntOrNull() ?: Int.MAX_VALUE).coerceAtLeast(1),
              generatedCount = (generatedCountText.toIntOrNull() ?: 1).coerceIn(1, 200),
              untilText = untilText.trim(),
              failPolicy = failPolicy.name,
              clearAppDataBeforeRow = clearBeforeRow,
              clearAppDataPackage = clearPkg.trim(),
              lastResult = existing?.lastResult.orEmpty(),
              lastRunAtMs = existing?.lastRunAtMs,
            )
          onSave(item)
        },
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
