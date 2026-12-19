package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.haptics.LocalHapticEngine

@Composable
fun PhysicsPressableCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
  borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
  tonalElevation: Dp = 2.dp,
  contentPadding: PaddingValues = PaddingValues(22.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.975f else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "card_press_scale",
    )

  Surface(
    onClick = {
      haptics.click()
      onClick()
    },
    interactionSource = interactionSource,
    modifier = modifier.scale(scale),
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    tonalElevation = tonalElevation,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(contentPadding),
      content = content,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulsingEngineOrb(
  isEngineActive: Boolean,
  isRunningMacro: Boolean,
  modifier: Modifier = Modifier,
  alwaysPulse: Boolean = false,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "engine_orb_pulse")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.92f,
      targetValue = 1.18f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_scale",
    )

  val orbColor by
    animateColorAsState(
      targetValue =
        when {
          isRunningMacro -> MaterialTheme.colorScheme.tertiary
          isEngineActive -> MaterialTheme.colorScheme.primary
          alwaysPulse -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.outline
        },
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "orb_color",
    )

  Box(modifier = modifier.size(56.dp), contentAlignment = Alignment.Center) {
    if (isEngineActive || isRunningMacro || alwaysPulse) {
      Canvas(modifier = Modifier.size(56.dp).scale(pulseScale)) {
        drawCircle(
          color = orbColor.copy(alpha = 0.22f),
          radius = size.minDimension / 2f,
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
      }
    }
    if (isRunningMacro) {
      ContainedLoadingIndicator(modifier = Modifier.size(44.dp))
    } else {
      Surface(
        modifier = Modifier.size(44.dp),
        shape = RoundedCornerShape(16.dp),
        color = orbColor.copy(alpha = 0.18f),
        border = BorderStroke(1.5.dp, orbColor),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = if (isEngineActive) "Engine Active" else "Engine Paused",
            tint = orbColor,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulsingRecordOrb(
  isRecording: Boolean,
  isReplaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "record_orb_pulse")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.90f,
      targetValue = 1.24f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "rec_pulse_scale",
    )

  val cornerRadius by
    animateDpAsState(
      targetValue = if (isRecording) 14.dp else 26.dp,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "rec_corner_morph",
    )

  val orbColor by
    animateColorAsState(
      targetValue =
        when {
          isRecording -> MaterialTheme.colorScheme.error
          isReplaying -> MaterialTheme.colorScheme.tertiary
          else -> MaterialTheme.colorScheme.secondary
        },
      animationSpec = spring(),
      label = "rec_orb_color",
    )

  Box(modifier = modifier.size(56.dp), contentAlignment = Alignment.Center) {
    if (isRecording) {
      Canvas(modifier = Modifier.size(56.dp).scale(pulseScale)) {
        drawCircle(
          color = orbColor.copy(alpha = 0.28f),
          radius = size.minDimension / 2f,
          style = Stroke(width = 3.dp.toPx()),
        )
      }
    }
    if (isReplaying) {
      ContainedLoadingIndicator(modifier = Modifier.size(46.dp))
    } else {
      Surface(
        modifier = Modifier.size(46.dp),
        shape = RoundedCornerShape(cornerRadius),
        color = orbColor.copy(alpha = 0.18f),
        border = BorderStroke(1.5.dp, orbColor),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
            contentDescription = if (isRecording) "Recording active" else "Recorder ready",
            tint = orbColor,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}

@Composable
fun PhysicsSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val scale by
    animateFloatAsState(
      targetValue = if (checked) 1.04f else 0.97f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "switch_spring",
    )

  Switch(
    checked = checked,
    onCheckedChange = { next ->
      haptics.toggle(next)
      onCheckedChange(next)
    },
    modifier = modifier.scale(scale),
    colors =
      SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
      ),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedFilterGroup(
  items: List<T>,
  selectedItem: T,
  labelProvider: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val useEqualRow = items.size <= 3

  if (useEqualRow) {
    Row(
      modifier = modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items.forEachIndexed { index, item ->
        val isSelected = item == selectedItem
        val shapes =
          when {
            items.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
          }
        ToggleButton(
          checked = isSelected,
          onCheckedChange = {
            haptics.tick()
            onSelect(item)
          },
          shapes = shapes,
          border =
            if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else null,
          contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = labelProvider(item),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
  } else {
    Row(
      modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items.forEachIndexed { index, item ->
        val isSelected = item == selectedItem
        val shapes =
          when {
            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
          }
        ToggleButton(
          checked = isSelected,
          onCheckedChange = {
            haptics.tick()
            onSelect(item)
          },
          shapes = shapes,
          border =
            if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else null,
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
          Text(
            text = labelProvider(item),
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MacroSplitRunButton(
  isRunning: Boolean,
  onRunNow: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onEditSteps: (() -> Unit)? = null,
  onRepeatRun: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  var menuExpanded by remember { mutableStateOf(false) }
  val arrowRotation by
    animateFloatAsState(
      targetValue = if (menuExpanded) 180f else 0f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "split_arrow_rot",
    )

  Box(modifier = modifier) {
    SplitButtonLayout(
      leadingButton = {
        SplitButtonDefaults.LeadingButton(
          onClick = {
            haptics.confirm()
            onRunNow()
          }
        ) {
          if (isRunning) {
            LoadingIndicator(modifier = Modifier.size(18.dp))
          } else {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = "Run Macro",
              modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
            )
          }
          Spacer(Modifier.size(ButtonDefaults.IconSpacing))
          Text(if (isRunning) "Running" else "Run")
        }
      },
      trailingButton = {
        SplitButtonDefaults.TrailingButton(
          checked = menuExpanded,
          onCheckedChange = { checked ->
            haptics.click()
            menuExpanded = checked
          },
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = "Macro Options",
            modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize).rotate(arrowRotation),
          )
        }
      },
    )

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
    ) {
      DropdownMenuItem(
        text = { Text("Edit Macro") },
        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
        onClick = {
          haptics.click()
          menuExpanded = false
          onEdit()
        },
      )
      if (onEditSteps != null) {
        DropdownMenuItem(
          text = { Text("Edit steps") },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
          onClick = {
            haptics.click()
            menuExpanded = false
            onEditSteps()
          },
        )
      }
      if (onRepeatRun != null) {
        DropdownMenuItem(
          text = { Text("Repeat run") },
          leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
          onClick = {
            haptics.click()
            menuExpanded = false
            onRepeatRun()
          },
        )
      }
      DropdownMenuItem(
        text = { Text("Duplicate") },
        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
        onClick = {
          haptics.click()
          menuExpanded = false
          onDuplicate()
        },
      )
      DropdownMenuItem(
        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
        leadingIcon = {
          Icon(
            Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
          )
        },
        onClick = {
          haptics.reject()
          menuExpanded = false
          onDelete()
        },
      )
    }
  }
}

@Composable
fun ExpressiveBlockPill(
  icon: ImageVector,
  label: String,
  accentColor: Color,
  containerColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(15.dp),
    color = containerColor,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.32f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(14.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
