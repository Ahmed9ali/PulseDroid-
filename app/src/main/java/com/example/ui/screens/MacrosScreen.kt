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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AccountProfile
import com.example.domain.model.Macro
import com.example.domain.model.MacroCategory
import com.example.engine.RunningMacroBanner
import com.example.engine.SystemDiagnostics
import com.example.ui.components.AccountStatusCard
import com.example.ui.components.ExpressiveBlockPill
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.MacroSplitRunButton
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PhysicsSwitch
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
  allMacrosCount: Int,
  enabledCount: Int,
  selectedCategory: MacroCategory,
  searchQuery: String,
  isServiceRunning: Boolean,
  isAccessibilityConnected: Boolean,
  diagnostics: SystemDiagnostics,
  runningMacro: RunningMacroBanner?,
  account: AccountProfile,
  nowMs: Long,
  onOpenAccountSheet: () -> Unit,
  onSelectCategory: (MacroCategory) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onToggleMacro: (Macro, Boolean) -> Unit,
  onRunMacro: (Macro) -> Unit,
  onEditMacro: (Long) -> Unit,
  onCreateMacro: () -> Unit,
  onDuplicateMacro: (Macro) -> Unit,
  onDeleteMacro: (Long) -> Unit,
  onToggleEngineService: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenRecorderTab: () -> Unit,
  onOpenGestureStudio: () -> Unit,
  onOpenScriptsTab: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  var showSearch by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text("PulseMacro", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        subtitle = {
          Text(
            text =
              if (isServiceRunning) "Engine Armed • $enabledCount of $allMacrosCount Active"
              else "Engine Standby • $enabledCount Armed",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        actions = {
          IconButton(
            onClick = {
              haptics.click()
              showSearch = !showSearch
              if (!showSearch) onSearchQueryChange("")
            },
            modifier = Modifier.testTag("toggle_search_button"),
          ) {
            Icon(
              imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
              contentDescription = "Search Macros",
            )
          }
        },
        scrollBehavior = scrollBehavior,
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
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 128.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "search_bar") {
        AnimatedVisibility(
          visible = showSearch,
          enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("macro_search_input"),
            placeholder = { Text("Search triggers, actions, or macros...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
          )
        }
      }

      item(key = "account_card") {
        AccountStatusCard(
          account = account,
          nowMs = nowMs,
          onOpenAccountSheet = onOpenAccountSheet,
        )
      }

      item(key = "engine_hero_card") {
        EngineTelemetryHeroCard(
          isServiceRunning = isServiceRunning,
          isAccessibilityConnected = isAccessibilityConnected,
          diagnostics = diagnostics,
          runningMacro = runningMacro,
          onToggleEngineService = onToggleEngineService,
          onOpenAccessibilitySettings = onOpenAccessibilitySettings,
        )
      }

      item(key = "studio_tools_card") {
        StudioToolsCard(
          onOpenRecorderTab = onOpenRecorderTab,
          onOpenGestureStudio = onOpenGestureStudio,
          onOpenScriptsTab = onOpenScriptsTab,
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

      item(key = "category_filter") {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          tonalElevation = 1.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Macro Categories",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            ExpressiveConnectedFilterGroup(
              items = MacroCategory.entries,
              selectedItem = selectedCategory,
              labelProvider = { it.label },
              onSelect = onSelectCategory,
              modifier = Modifier.testTag("category_filter_group"),
            )
          }
        }
      }

      if (macros.isEmpty()) {
        item(key = "empty_state") {
          EmptyMacrosCard(
            onCreateMacro = onCreateMacro,
            modifier = Modifier.animateItem(fadeInSpec = spring(), fadeOutSpec = spring()),
          )
        }
      } else {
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
  isAccessibilityConnected: Boolean,
  diagnostics: SystemDiagnostics,
  runningMacro: RunningMacroBanner?,
  onToggleEngineService: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 2.dp,
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Image(
        painter = painterResource(id = R.drawable.img_automation_hero),
        contentDescription = null,
        modifier = Modifier.matchParentSize().clip(MaterialTheme.shapes.extraLarge),
        contentScale = ContentScale.Crop,
        alpha = 0.14f,
      )
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.verticalGradient(
                listOf(
                  MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                  MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          PulsingEngineOrb(
            isEngineActive = isServiceRunning,
            isRunningMacro = runningMacro != null,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = if (isServiceRunning) "Background Engine Live" else "Engine Paused",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (isServiceRunning) "Monitoring system triggers & gestures"
                else "Tap switch to arm background triggers",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          PhysicsSwitch(
            checked = isServiceRunning,
            onCheckedChange = onToggleEngineService,
            modifier = Modifier.testTag("hero_engine_switch"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AssistChip(
            onClick = {
              haptics.click()
              onOpenAccessibilitySettings()
            },
            label = {
              Text(
                if (isAccessibilityConnected) "Accessibility Active" else "Enable Accessibility",
                maxLines = 1,
              )
            },
            leadingIcon = {
              Icon(
                Icons.Outlined.AccessibilityNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors =
              AssistChipDefaults.assistChipColors(
                containerColor =
                  if (isAccessibilityConnected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerLow
              ),
          )
          AssistChip(
            onClick = { haptics.tick() },
            label = {
              Text(
                "${diagnostics.batteryPercent}%${if (diagnostics.isCharging) " Charging" else ""}",
                maxLines = 1,
              )
            },
            leadingIcon = {
              Icon(
                Icons.Outlined.BatteryChargingFull,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors =
              AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun StudioToolsCard(
  onOpenRecorderTab: () -> Unit,
  onOpenGestureStudio: () -> Unit,
  onOpenScriptsTab: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Automation Studio",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StudioMiniCard(
          icon = Icons.Filled.FiberManualRecord,
          title = "Recorder",
          onClick = onOpenRecorderTab,
          modifier = Modifier.weight(1f).testTag("toolbar_recorder"),
        )
        StudioMiniCard(
          icon = Icons.Filled.TouchApp,
          title = "Gestures",
          onClick = onOpenGestureStudio,
          modifier = Modifier.weight(1f).testTag("toolbar_gesture_studio"),
        )
        StudioMiniCard(
          icon = Icons.Filled.Code,
          title = "Scripts",
          onClick = onOpenScriptsTab,
          modifier = Modifier.weight(1f).testTag("toolbar_scripts"),
        )
      }
    }
  }
}

@Composable
private fun StudioMiniCard(
  icon: ImageVector,
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  Surface(
    onClick = {
      haptics.click()
      onClick()
    },
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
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
          shape = RoundedCornerShape(12.dp),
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

@Composable
private fun EmptyMacrosCard(onCreateMacro: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_macros),
        contentDescription = "No matching macros",
        modifier = Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.large),
        contentScale = ContentScale.Crop,
      )
      Text(
        text = "No matching macros yet",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "Combine system triggers, recorded UI gestures, and PulseScripts into your own automation.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      androidx.compose.material3.Button(
        onClick = onCreateMacro,
        modifier = Modifier.testTag("empty_create_macro_btn"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Build First Macro")
      }
    }
  }
}
