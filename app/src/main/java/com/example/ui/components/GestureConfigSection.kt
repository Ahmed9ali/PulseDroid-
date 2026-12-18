package com.example.ui.components

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.haptics.LocalHapticEngine
import kotlin.math.hypot
import kotlin.math.roundToInt

fun readDeviceScreenResolution(context: Context): Pair<Int, Int> {
  return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val bounds = wm.maximumWindowMetrics.bounds
    bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
  } else {
    val dm = context.resources.displayMetrics
    dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
  }
}

@Composable
fun GestureConfigSection(
  usePercentage: Boolean,
  onUsePercentageChange: (Boolean) -> Unit,
  twoFinger: Boolean,
  onTwoFingerChange: (Boolean) -> Unit,
  showTouchLocation: Boolean,
  onShowTouchLocationChange: (Boolean) -> Unit,
  startXStr: String,
  onStartXChange: (String) -> Unit,
  startYStr: String,
  onStartYChange: (String) -> Unit,
  endXStr: String,
  onEndXChange: (String) -> Unit,
  endYStr: String,
  onEndYChange: (String) -> Unit,
  durationStr: String,
  onDurationChange: (String) -> Unit,
  blockUntilComplete: Boolean,
  onBlockUntilCompleteChange: (Boolean) -> Unit,
  onOpenGestureStudio: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val (screenW, screenH) = remember(context) { readDeviceScreenResolution(context) }

  val unitSuffix = if (usePercentage) "%" else "px"

  val startXFrac =
    if (usePercentage) ((startXStr.toFloatOrNull() ?: 50f) / 100f).coerceIn(0f, 1f)
    else ((startXStr.toFloatOrNull() ?: (screenW * 0.5f)) / screenW.toFloat()).coerceIn(0f, 1f)
  val startYFrac =
    if (usePercentage) ((startYStr.toFloatOrNull() ?: 70f) / 100f).coerceIn(0f, 1f)
    else ((startYStr.toFloatOrNull() ?: (screenH * 0.7f)) / screenH.toFloat()).coerceIn(0f, 1f)
  val endXFrac =
    if (usePercentage) ((endXStr.toFloatOrNull() ?: 50f) / 100f).coerceIn(0f, 1f)
    else ((endXStr.toFloatOrNull() ?: (screenW * 0.5f)) / screenW.toFloat()).coerceIn(0f, 1f)
  val endYFrac =
    if (usePercentage) ((endYStr.toFloatOrNull() ?: 25f) / 100f).coerceIn(0f, 1f)
    else ((endYStr.toFloatOrNull() ?: (screenH * 0.25f)) / screenH.toFloat()).coerceIn(0f, 1f)

  val convertMode: (Boolean) -> Unit = { toPercent ->
    if (toPercent != usePercentage) {
      haptics.tick()
      val sx = startXStr.toFloatOrNull()
      val sy = startYStr.toFloatOrNull()
      val ex = endXStr.toFloatOrNull()
      val ey = endYStr.toFloatOrNull()
      if (toPercent) {
        if (sx != null) onStartXChange(((sx / screenW) * 100f).roundToInt().coerceIn(0, 100).toString())
        if (sy != null) onStartYChange(((sy / screenH) * 100f).roundToInt().coerceIn(0, 100).toString())
        if (ex != null) onEndXChange(((ex / screenW) * 100f).roundToInt().coerceIn(0, 100).toString())
        if (ey != null) onEndYChange(((ey / screenH) * 100f).roundToInt().coerceIn(0, 100).toString())
      } else {
        if (sx != null) onStartXChange(((sx / 100f) * screenW).roundToInt().coerceIn(0, screenW).toString())
        if (sy != null) onStartYChange(((sy / 100f) * screenH).roundToInt().coerceIn(0, screenH).toString())
        if (ex != null) onEndXChange(((ex / 100f) * screenW).roundToInt().coerceIn(0, screenW).toString())
        if (ey != null) onEndYChange(((ey / 100f) * screenH).roundToInt().coerceIn(0, screenH).toString())
      }
      onUsePercentageChange(toPercent)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Coordinate unit radio group: Pixels / Percentage
    Text(
      text = "Coordinate Unit",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      RadioOptionTile(
        label = "Pixels",
        selected = !usePercentage,
        onClick = { convertMode(false) },
        modifier = Modifier.weight(1f).testTag("gesture_unit_pixels"),
      )
      RadioOptionTile(
        label = "Percentage",
        selected = usePercentage,
        onClick = { convertMode(true) },
        modifier = Modifier.weight(1f).testTag("gesture_unit_percentage"),
      )
    }

    // Finger mode radio group: One Finger / Two Finger
    Text(
      text = "Touch Fingers",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      RadioOptionTile(
        label = "One Finger",
        selected = !twoFinger,
        onClick = {
          haptics.tick()
          onTwoFingerChange(false)
        },
        modifier = Modifier.weight(1f).testTag("gesture_finger_one"),
      )
      RadioOptionTile(
        label = "Two Finger",
        selected = twoFinger,
        onClick = {
          haptics.tick()
          onTwoFingerChange(true)
        },
        modifier = Modifier.weight(1f).testTag("gesture_finger_two"),
      )
    }

    // Show touch location overlay toggle + screen resolution readout
    Surface(
      onClick = {
        haptics.tick()
        onShowTouchLocationChange(!showTouchLocation)
      },
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("gesture_touch_overlay_toggle"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Show Touch Location",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Screen Resolution: $screenW × $screenH px",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Switch(
          checked = showTouchLocation,
          onCheckedChange = {
            haptics.tick()
            onShowTouchLocationChange(it)
          },
          modifier = Modifier.testTag("gesture_touch_overlay_switch"),
        )
      }
    }

    AnimatedVisibility(visible = showTouchLocation) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("gesture_touch_overlay_preview"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Touch Overlay Preview",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "${screenW}×${screenH}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val primaryColor = MaterialTheme.colorScheme.primary
          val secondaryColor = MaterialTheme.colorScheme.tertiary
          val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
          val surfaceBg = MaterialTheme.colorScheme.surface

          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(
              modifier =
                Modifier.width(120.dp)
                  .height((120f * (screenH.toFloat() / screenW.toFloat())).coerceIn(140f, 220f).dp),
            ) {
              drawRect(color = surfaceBg)
              drawRect(color = gridColor, style = Stroke(width = 1.dp.toPx()))
              // Faint 4x4 alignment grid
              val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
              for (i in 1..3) {
                val gx = size.width * (i / 4f)
                val gy = size.height * (i / 4f)
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f, pathEffect = dash)
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f, pathEffect = dash)
              }

              val p1Start = Offset(size.width * startXFrac, size.height * startYFrac)
              val p1End = Offset(size.width * endXFrac, size.height * endYFrac)

              if (twoFinger) {
                val dx = p1End.x - p1Start.x
                val dy = p1End.y - p1Start.y
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val nx = -dy / len
                val ny = dx / len
                val halfGap = 10.dp.toPx()

                val f1Start = Offset(p1Start.x + nx * halfGap, p1Start.y + ny * halfGap)
                val f1End = Offset(p1End.x + nx * halfGap, p1End.y + ny * halfGap)
                val f2Start = Offset(p1Start.x - nx * halfGap, p1Start.y - ny * halfGap)
                val f2End = Offset(p1End.x - nx * halfGap, p1End.y - ny * halfGap)

                drawLine(primaryColor, f1Start, f1End, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(primaryColor, radius = 5.dp.toPx(), center = f1Start)
                drawCircle(primaryColor.copy(alpha = 0.45f), radius = 7.dp.toPx(), center = f1End)

                drawLine(secondaryColor, f2Start, f2End, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(secondaryColor, radius = 5.dp.toPx(), center = f2Start)
                drawCircle(secondaryColor.copy(alpha = 0.45f), radius = 7.dp.toPx(), center = f2End)
              } else {
                drawLine(primaryColor, p1Start, p1End, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(primaryColor, radius = 6.dp.toPx(), center = p1Start)
                drawCircle(primaryColor.copy(alpha = 0.45f), radius = 8.dp.toPx(), center = p1End)
                drawCircle(primaryColor, radius = 3.dp.toPx(), center = p1End)
              }
            }
          }
          Text(
            text =
              "Start (${startXStr.ifBlank { "0" }}$unitSuffix, ${startYStr.ifBlank { "0" }}$unitSuffix) → End (${endXStr.ifBlank { "0" }}$unitSuffix, ${endYStr.ifBlank { "0" }}$unitSuffix)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    FilledTonalButton(onClick = onOpenGestureStudio, modifier = Modifier.fillMaxWidth()) {
      Icon(Icons.Filled.TouchApp, contentDescription = null)
      Spacer(Modifier.width(8.dp))
      Text("Draw Gesture Path Visually")
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = startXStr,
        onValueChange = onStartXChange,
        label = { Text("Start X ($unitSuffix)") },
        modifier = Modifier.weight(1f).testTag("gesture_start_x_input"),
        singleLine = true,
      )
      OutlinedTextField(
        value = startYStr,
        onValueChange = onStartYChange,
        label = { Text("Start Y ($unitSuffix)") },
        modifier = Modifier.weight(1f).testTag("gesture_start_y_input"),
        singleLine = true,
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = endXStr,
        onValueChange = onEndXChange,
        label = { Text("End X ($unitSuffix)") },
        modifier = Modifier.weight(1f).testTag("gesture_end_x_input"),
        singleLine = true,
      )
      OutlinedTextField(
        value = endYStr,
        onValueChange = onEndYChange,
        label = { Text("End Y ($unitSuffix)") },
        modifier = Modifier.weight(1f).testTag("gesture_end_y_input"),
        singleLine = true,
      )
    }
    OutlinedTextField(
      value = durationStr,
      onValueChange = onDurationChange,
      label = { Text("Duration (ms)") },
      placeholder = { Text("320") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("gesture_duration_input"),
    )

    // Checkbox: Block next actions until complete
    Surface(
      onClick = {
        haptics.tick()
        onBlockUntilCompleteChange(!blockUntilComplete)
      },
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("gesture_block_until_complete_row"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Checkbox(
          checked = blockUntilComplete,
          onCheckedChange = {
            haptics.tick()
            onBlockUntilCompleteChange(it)
          },
          modifier = Modifier.testTag("gesture_block_until_complete_checkbox"),
        )
        Text(
          text = "Block next actions until complete",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun RadioOptionTile(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceContainerLow,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RadioButton(
        selected = selected,
        onClick = onClick,
      )
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          ),
        color =
          if (selected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
