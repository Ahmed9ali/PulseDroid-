package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.DashboardTool
import com.example.data.preferences.WorkspaceToolsState
import com.example.domain.model.Macro
import com.example.engine.RunningMacroBanner
import com.example.ui.components.ExpressiveBlockPill
import com.example.ui.components.MacroSplitRunButton
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PhysicsSwitch
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.PulsingEngineOrb
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.LocalPulseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MacrosScreen(
  macros: List<Macro>,
  isServiceRunning: Boolean,
  isAccessibilityActive: Boolean,
  runningMacro: RunningMacroBanner?,
  workspaceTools: WorkspaceToolsState,
  stopwatchNowMs: Long,
  isRecordingActions: Boolean,
  recordedStepsCount: Int,
  onToggleMacro: (Macro, Boolean) -> Unit,
  onRunMacro: (Macro) -> Unit,
  onEditMacro: (Long) -> Unit,
  onCreateMacro: () -> Unit,
  onDuplicateMacro: (Macro) -> Unit,
  onDeleteMacro: (Long) -> Unit,
  onToggleEngineService: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenTool: (DashboardTool) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "PulseDroid",
        scrollBehavior = scrollBehavior,
        actions = {
          FilledTonalButton(
            onClick = {
              haptics.click()
              onOpenAccessibilitySettings()
            },
            shape = RoundedCornerShape(999.dp),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor =
                  if (isAccessibilityActive) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.errorContainer,
                contentColor =
                  if (isAccessibilityActive) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onErrorContainer,
              ),
            border =
              BorderStroke(
                1.dp,
                if (isAccessibilityActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
              ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.padding(end = 8.dp).testTag("appbar_accessibility_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AccessibilityNew,
              contentDescription =
                if (isAccessibilityActive) "Accessibility On" else "Accessibility Off",
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = if (isAccessibilityActive) "Accessibility On" else "Accessibility Off",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = {
          haptics.confirm()
          onCreateMacro()
        },
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text("New Macro") },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("new_macro_fab"),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

      item(key = "engine_hero_card") {
        AnimatedVisibility(
          visible = !isServiceRunning,
          enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
          exit = shrinkVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeOut(),
        ) {
          EngineTelemetryHeroCard(
            isServiceRunning = isServiceRunning,
            isRunningMacro = runningMacro != null,
            onToggleEngineService = onToggleEngineService,
          )
        }
      }

      item(key = "feature_cards_grid") {
        FeatureDashboardGrid(
          macroCount = macros.size,
          workspaceTools = workspaceTools,
          stopwatchNowMs = stopwatchNowMs,
          isRecordingActions = isRecordingActions,
          recordedStepsCount = recordedStepsCount,
          onOpenTool = onOpenTool,
        )
      }

      item(key = "running_banner") {
        AnimatedVisibility(
          visible = runningMacro != null,
          enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          runningMacro?.let { banner ->
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.secondaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                ContainedLoadingIndicator(modifier = Modifier.size(42.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Executing: ${banner.macroName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Text(
                    text = "Step ${banner.currentStep}/${banner.totalSteps} • ${banner.stepLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      if (macros.isNotEmpty()) {
        item(key = "macros_section_header") {
          Text(
            text = "Macros (${macros.size})",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
        items(items = macros, key = { it.id }) { macro ->
          MacroDashboardCard(
            macro = macro,
            isRunning = runningMacro?.macroId == macro.id,
            onToggle = { enabled -> onToggleMacro(macro, enabled) },
            onRunNow = { onRunMacro(macro) },
            onEdit = { onEditMacro(macro.id) },
            onDuplicate = { onDuplicateMacro(macro) },
            onDelete = { onDeleteMacro(macro.id) },
            modifier =
              Modifier.animateItem(
                placementSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                  )
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun EngineTelemetryHeroCard(
  isServiceRunning: Boolean,
  isRunningMacro: Boolean,
  onToggleEngineService: (Boolean) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  Surface(
    onClick = {
      haptics.toggle(true)
      onToggleEngineService(true)
    },
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 2.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      PulsingEngineOrb(
        isEngineActive = isServiceRunning,
        isRunningMacro = isRunningMacro,
        alwaysPulse = true,
      )
      Text(
        text = "PulseDroid is currently disabled",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      PhysicsSwitch(
        checked = isServiceRunning,
        onCheckedChange = onToggleEngineService,
        modifier = Modifier.testTag("hero_engine_switch"),
      )
    }
  }
}

private data class FeatureCardSpec(
  val tool: DashboardTool,
  val icon: ImageVector,
  val subtitle: String,
)

@Composable
private fun FeatureDashboardGrid(
  macroCount: Int,
  workspaceTools: WorkspaceToolsState,
  stopwatchNowMs: Long,
  isRecordingActions: Boolean,
  recordedStepsCount: Int,
  onOpenTool: (DashboardTool) -> Unit,
) {
  val runningWatch = workspaceTools.stopwatches.firstOrNull { it.isRunning }
  val stopwatchSub =
    if (runningWatch != null) {
      val secs = (runningWatch.elapsedAt(stopwatchNowMs) / 1000L)
      String.format(Locale.US, "%02d:%02d running", secs / 60L, secs % 60L)
    } else {
      "${workspaceTools.stopwatches.size} timers"
    }
  val recordSub =
    when {
      isRecordingActions -> "Recording..."
      recordedStepsCount > 0 -> "$recordedStepsCount steps"
      else -> "Capture actions"
    }

  val cards =
    listOf(
      FeatureCardSpec(
        tool = DashboardTool.ADD_MACRO,
        icon = Icons.Filled.AddCircleOutline,
        subtitle = "$macroCount saved",
      ),
      FeatureCardSpec(
        tool = DashboardTool.ACTION_RECORDER,
        icon = Icons.Filled.FiberManualRecord,
        subtitle = recordSub,
      ),
      FeatureCardSpec(
        tool = DashboardTool.ACTION_BLOCK,
        icon = Icons.Filled.ViewModule,
        subtitle = "${workspaceTools.actionBlocks.size} blocks",
      ),
      FeatureCardSpec(
        tool = DashboardTool.IMPORT_EXPORT,
        icon = Icons.Filled.ImportExport,
        subtitle = "JSON backup",
      ),
      FeatureCardSpec(
        tool = DashboardTool.GLOBAL_VARIABLES,
        icon = Icons.Filled.DataObject,
        subtitle = "${workspaceTools.globalVariables.size} vars",
      ),
      FeatureCardSpec(
        tool = DashboardTool.STOP_WATCHES,
        icon = Icons.Filled.Timer,
        subtitle = stopwatchSub,
      ),
      FeatureCardSpec(
        tool = DashboardTool.PLUGINS,
        icon = Icons.Filled.Extension,
        subtitle = "${workspaceTools.plugins.count { it.isEnabled }}/${workspaceTools.plugins.size} on",
      ),
      FeatureCardSpec(
        tool = DashboardTool.CELL_TOWERS,
        icon = Icons.Filled.CellTower,
        subtitle = "${workspaceTools.cellTowers.count { it.isEnabled }} active",
      ),
      FeatureCardSpec(
        tool = DashboardTool.GEO_FENCES,
        icon = Icons.Filled.LocationOn,
        subtitle = "${workspaceTools.geoFences.count { it.isEnabled }} zones",
      ),
      FeatureCardSpec(
        tool = DashboardTool.NOTIFICATION_BAR,
        icon = Icons.Filled.NotificationsActive,
        subtitle = "${workspaceTools.notificationBar.slots.count { it.isEnabled }} pinned",
      ),
      FeatureCardSpec(
        tool = DashboardTool.REMOTE_CONTROL,
        icon = Icons.Filled.SettingsRemote,
        subtitle = if (workspaceTools.remoteControl.isEnabled) "Ready" else "Paused",
      ),
      FeatureCardSpec(
        tool = DashboardTool.WIDGETS,
        icon = Icons.Filled.Widgets,
        subtitle = "${workspaceTools.widgetTiles.count { it.isEnabled }} tiles",
      ),
      FeatureCardSpec(
        tool = DashboardTool.SHARED_SCENES,
        icon = Icons.Filled.Public,
        subtitle = "${workspaceTools.sharedScenes.size} scenes",
      ),
    )

  Column(
    modifier = Modifier.fillMaxWidth().testTag("feature_cards_grid"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    cards.chunked(3).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { spec ->
          FeatureDashboardCard(
            spec = spec,
            onClick = { onOpenTool(spec.tool) },
            modifier = Modifier.weight(1f),
          )
        }
        repeat(3 - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun FeatureDashboardCard(
  spec: FeatureCardSpec,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  Surface(
    onClick = {
      haptics.click()
      onClick()
    },
    modifier = modifier.aspectRatio(1f).testTag(spec.tool.testTag),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(30.dp),
      ) {
        Icon(
          imageVector = spec.icon,
          contentDescription = spec.tool.label,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(6.dp),
        )
      }
      Spacer(Modifier.height(5.dp))
      Text(
        text = spec.tool.label,
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            lineHeight = 13.sp,
          ),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = spec.subtitle,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MacroDashboardCard(
  macro: Macro,
  isRunning: Boolean,
  onToggle: (Boolean) -> Unit,
  onRunNow: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pulseColors = LocalPulseColors.current
  val haptics = LocalHapticEngine.current
  var expanded by rememberSaveable(macro.id) { mutableStateOf(false) }

  PhysicsPressableCard(
    onClick = { expanded = !expanded },
    modifier = modifier.testTag("macro_card_${macro.id}"),
    containerColor =
      if (macro.isEnabled) MaterialTheme.colorScheme.surfaceContainer
      else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f),
    contentPadding = PaddingValues(22.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
          ) {
            Text(
              text = macro.category.label.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
          if (macro.runCount > 0) {
            Text(
              text = "${macro.runCount} runs",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = macro.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = macro.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = if (expanded) 4 else 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      PhysicsSwitch(
        checked = macro.isEnabled,
        onCheckedChange = onToggle,
        modifier = Modifier.testTag("macro_switch_${macro.id}"),
      )
    }

    Spacer(Modifier.height(14.dp))

    // Uncrowded 1-Trigger -> 1-Action summary strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      macro.triggers.firstOrNull()?.let { trigger ->
        ExpressiveBlockPill(
          icon = Icons.Filled.Bolt,
          label = trigger.label,
          accentColor = pulseColors.triggerAccent,
          containerColor = pulseColors.triggerContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      if (macro.triggers.isNotEmpty() && macro.actions.isNotEmpty()) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
      macro.actions.firstOrNull()?.let { action ->
        ExpressiveBlockPill(
          icon = Icons.Filled.PlayArrow,
          label = action.label,
          accentColor = pulseColors.actionAccent,
          containerColor = pulseColors.actionContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      val extraSteps = (macro.actions.size - 1).coerceAtLeast(0) + macro.constraints.size
      if (extraSteps > 0 && !expanded) {
        Surface(
          shape = RoundedCornerShape(15.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = "+$extraSteps",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
          )
        }
      }
    }

    AnimatedVisibility(
      visible = expanded,
      enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Column(modifier = Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        macro.lastRunAt?.let { ts ->
          val formatted =
            remember(ts) { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts)) }
          Text(
            text = "Last executed: $formatted",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        macro.actions.forEachIndexed { idx, action ->
          Text(
            text = "${idx + 1}. ${action.label} (${action.summary})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        macro.constraints.forEach { constraint ->
          ExpressiveBlockPill(
            icon = Icons.Filled.Shield,
            label = "Guard: ${constraint.label}",
            accentColor = pulseColors.constraintAccent,
            containerColor = pulseColors.constraintContainer,
          )
        }
      }
    }

    Spacer(Modifier.height(16.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      MacroSplitRunButton(
        isRunning = isRunning,
        onRunNow = onRunNow,
        onEdit = onEdit,
        onDuplicate = onDuplicate,
        onDelete = onDelete,
        modifier = Modifier.testTag("macro_split_run_${macro.id}"),
      )
      IconButton(
        onClick = {
          haptics.tick()
          expanded = !expanded
        }
      ) {
        AnimatedContent(targetState = expanded, label = "expand_chevron") { isExp ->
          Icon(
            imageVector = if (isExp) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (isExp) "Collapse details" else "Expand details",
          )
        }
      }
    }
  }
}
