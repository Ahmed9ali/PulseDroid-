package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DashboardTool
import com.example.data.preferences.WorkspaceToolsState
import com.example.engine.RunningMacroBanner
import com.example.ui.components.PhysicsSwitch
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.PulsingEngineOrb
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MacrosScreen(
  macroCount: Int,
  scriptsCount: Int,
  isServiceRunning: Boolean,
  isAccessibilityActive: Boolean,
  runningMacro: RunningMacroBanner?,
  workspaceTools: WorkspaceToolsState,
  onToggleEngineService: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenTool: (DashboardTool) -> Unit,
  onOpenSchedules: () -> Unit = {},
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
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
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

      item(key = "running_banner") {
        AnimatedVisibility(
          visible = runningMacro != null,
          enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          runningMacro?.let { banner ->
            Surface(
              shape = RoundedCornerShape(20.dp),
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

      item(key = "home_primary_cards") {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          // Height of a 3-column card slot so the horizontal Add Macro card spans the exact 3-card row footprint.
          val threeCardRowHeight = ((maxWidth - 20.dp) / 3f).coerceIn(118.dp, 144.dp)
          val dataSetsCount =
            workspaceTools.defaultDataProfiles.size + workspaceTools.groupDataWorkspaces.size
          val schedulesCount = workspaceTools.schedules.size
          val enabledSchedulesCount = workspaceTools.schedules.count { it.isEnabled }

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              onClick = {
                haptics.click()
                onOpenTool(DashboardTool.ADD_MACRO)
              },
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = threeCardRowHeight)
                  .testTag("home_add_macro_card"),
              shape = RoundedCornerShape(22.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              tonalElevation = 1.dp,
            ) {
              Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Add,
                      contentDescription = "Add Macro",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.padding(8.dp),
                    )
                  }
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text = "Add Macro",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    text = if (macroCount == 1) "1 macro saved" else "$macroCount macros saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }

            HomeActionRowCard(
              title = "Record",
              subtitle = "Record & replay in any app",
              icon = Icons.Filled.FiberManualRecord,
              iconTint = MaterialTheme.colorScheme.error,
              iconContainer = MaterialTheme.colorScheme.errorContainer,
              onClick = {
                haptics.click()
                onOpenTool(DashboardTool.ACTION_RECORDER)
              },
              modifier = Modifier.fillMaxWidth().testTag("home_record_card"),
            )

            Row(
              modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HomeSecondaryCard(
                title = "My Data",
                subtitle =
                  if (dataSetsCount == 0) "Profiles & groups"
                  else if (dataSetsCount == 1) "1 dataset"
                  else "$dataSetsCount datasets",
                icon = Icons.Filled.Dataset,
                iconTint = MaterialTheme.colorScheme.secondary,
                iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                onClick = {
                  haptics.click()
                  onOpenTool(DashboardTool.MY_DATA)
                },
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home_my_data_card"),
              )
              HomeSecondaryCard(
                title = "My Scripts",
                subtitle = if (scriptsCount == 1) "1 script" else "$scriptsCount scripts",
                icon = Icons.Filled.Terminal,
                iconTint = MaterialTheme.colorScheme.tertiary,
                iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                onClick = {
                  haptics.click()
                  onOpenTool(DashboardTool.MY_SCRIPTS)
                },
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home_my_scripts_card"),
              )
            }

            HomeActionRowCard(
              title = "Schedules",
              subtitle =
                when {
                  schedulesCount == 0 -> "Run scripts automatically on a timer"
                  enabledSchedulesCount == 1 -> "1 active schedule"
                  enabledSchedulesCount > 1 -> "$enabledSchedulesCount active schedules"
                  schedulesCount == 1 -> "1 saved schedule (paused)"
                  else -> "$schedulesCount saved schedules (paused)"
                },
              icon = Icons.Filled.Schedule,
              iconTint = MaterialTheme.colorScheme.primary,
              iconContainer = MaterialTheme.colorScheme.primaryContainer,
              onClick = {
                haptics.click()
                onOpenSchedules()
              },
              modifier = Modifier.fillMaxWidth().testTag("home_schedules_card"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HomeSecondaryCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  iconTint: Color,
  iconContainer: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.heightIn(min = 132.dp),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(15.dp),
          color = iconContainer,
          modifier = Modifier.size(42.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.padding(9.dp),
          )
        }
        Spacer(Modifier.height(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun HomeActionRowCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  iconTint: Color,
  iconContainer: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.heightIn(min = 76.dp),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(15.dp),
        color = iconContainer,
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = iconTint,
          modifier = Modifier.padding(10.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = Icons.Filled.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
