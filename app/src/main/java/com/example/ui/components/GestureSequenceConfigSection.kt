package com.example.ui.components

import android.graphics.Paint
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.haptics.LocalHapticEngine
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class GestureSwipePoint(
  val x: String,
  val y: String,
)

@Composable
fun GestureSequenceConfigSection(
  usePercentage: Boolean,
  onUsePercentageChange: (Boolean) -> Unit,
  showTouchLocation: Boolean,
  onShowTouchLocationChange: (Boolean) -> Unit,
  showTouchOverlay: Boolean,
  onShowTouchOverlayChange: (Boolean) -> Unit,
  startXStr: String,
  onStartXChange: (String) -> Unit,
  startYStr: String,
  onStartYChange: (String) -> Unit,
  swipes: List<GestureSwipePoint>,
  onSwipesChange: (List<GestureSwipePoint>) -> Unit,
  durationStr: String,
  onDurationChange: (String) -> Unit,
  blockUntilComplete: Boolean,
  onBlockUntilCompleteChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val (screenW, screenH) = remember(context) { readDeviceScreenResolution(context) }

  val unitSuffix = if (usePercentage) "%" else "px"

  val toFrac: (String, Int, Float) -> Float = { raw, maxPx, fallbackFrac ->
    val v = raw.toFloatOrNull()
    when {
      v == null -> fallbackFrac
      usePercentage -> (v / 100f).coerceIn(0f, 1f)
      else -> (v / maxPx.toFloat()).coerceIn(0f, 1f)
    }
  }

  val convertCoord: (String, Int, Boolean) -> String = { raw, maxPx, toPercent ->
    val v = raw.toFloatOrNull()
    if (v == null) {
      raw
    } else if (toPercent) {
      ((v / maxPx.toFloat()) * 100f).roundToInt().coerceIn(0, 100).toString()
    } else {
      ((v / 100f) * maxPx.toFloat()).roundToInt().coerceIn(0, maxPx).toString()
    }
  }

  val convertMode: (Boolean) -> Unit = { toPercent ->
    if (toPercent != usePercentage) {
      haptics.tick()
      onStartXChange(convertCoord(startXStr, screenW, toPercent))
      onStartYChange(convertCoord(startYStr, screenH, toPercent))
      onSwipesChange(
        swipes.map { pt ->
          GestureSwipePoint(
            x = convertCoord(pt.x, screenW, toPercent),
            y = convertCoord(pt.y, screenH, toPercent),
          )
        }
      )
      onUsePercentageChange(toPercent)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Coordinate Unit Radio Buttons: Pixels / Percentage
    Text(
      text = "Coordinate Unit",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SequenceRadioOptionTile(
        label = "Pixels",
        selected = !usePercentage,
        onClick = { convertMode(false) },
        modifier = Modifier.weight(1f).testTag("gesture_seq_unit_pixels"),
      )
      SequenceRadioOptionTile(
        label = "Percentage",
        selected = usePercentage,
        onClick = { convertMode(true) },
        modifier = Modifier.weight(1f).testTag("gesture_seq_unit_percentage"),
      )
    }

    // Show touch location checkbox
    Surface(
      onClick = {
        haptics.tick()
        onShowTouchLocationChange(!showTouchLocation)
      },
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("gesture_seq_show_touch_location_row"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Checkbox(
          checked = showTouchLocation,
          onCheckedChange = {
            haptics.tick()
            onShowTouchLocationChange(it)
          },
          modifier = Modifier.testTag("gesture_seq_show_touch_location_checkbox"),
        )
        Text(
          text = "Show touch location",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    // Touch location overlay switch + screen resolution readout
    Surface(
      onClick = {
        haptics.tick()
        onShowTouchOverlayChange(!showTouchOverlay)
      },
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 56.dp)
          .testTag("gesture_seq_touch_overlay_toggle"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Touch location overlay",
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
          checked = showTouchOverlay,
          onCheckedChange = {
            haptics.tick()
            onShowTouchOverlayChange(it)
          },
          modifier = Modifier.testTag("gesture_seq_touch_overlay_switch"),
        )
      }
    }

    // Live Preview Canvas when either indicator toggle is enabled
    AnimatedVisibility(visible = showTouchLocation || showTouchOverlay) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("gesture_seq_overlay_preview"),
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
              text = "Sequence Path Preview",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "$screenW×$screenH px",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val primaryColor = MaterialTheme.colorScheme.primary
          val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
          val secondaryColor = MaterialTheme.colorScheme.tertiary
          val onTertiaryColor = MaterialTheme.colorScheme.onTertiary
          val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
          val surfaceBg = MaterialTheme.colorScheme.surface

          val labelPaint =
            remember(onPrimaryColor) {
              Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
              }
            }

          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(
              modifier =
                Modifier.width(128.dp)
                  .height((128f * (screenH.toFloat() / screenW.toFloat())).coerceIn(150f, 230f).dp),
            ) {
              drawRect(color = surfaceBg)
              drawRect(color = gridColor, style = Stroke(width = 1.dp.toPx()))

              if (showTouchOverlay) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                for (i in 1..3) {
                  val gx = size.width * (i / 4f)
                  val gy = size.height * (i / 4f)
                  drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), 1f, pathEffect = dash)
                  drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1f, pathEffect = dash)
                }
              }

              val startOffset =
                Offset(
                  x = size.width * toFrac(startXStr, screenW, 0.5f),
                  y = size.height * toFrac(startYStr, screenH, 0.72f),
                )
              val waypoints =
                swipes.mapIndexed { idx, pt ->
                  val fallbackY = if (idx % 2 == 0) 0.3f else 0.6f
                  Offset(
                    x = size.width * toFrac(pt.x, screenW, 0.5f),
                    y = size.height * toFrac(pt.y, screenH, fallbackY),
                  )
                }
              val allPoints = listOf(startOffset) + waypoints

              // Draw connecting lines and directional arrowheads
              val arrowSize = 7.dp.toPx()
              for (i in 0 until allPoints.lastIndex) {
                val from = allPoints[i]
                val to = allPoints[i + 1]
                drawLine(
                  color = primaryColor,
                  start = from,
                  end = to,
                  strokeWidth = 2.5.dp.toPx(),
                  cap = StrokeCap.Round,
                )
                val angle = atan2(to.y - from.y, to.x - from.x)
                val mid = Offset((from.x + to.x) * 0.5f, (from.y + to.y) * 0.5f)
                val wing1 =
                  Offset(
                    mid.x - arrowSize * cos(angle - 0.55f),
                    mid.y - arrowSize * sin(angle - 0.55f),
                  )
                val wing2 =
                  Offset(
                    mid.x - arrowSize * cos(angle + 0.55f),
                    mid.y - arrowSize * sin(angle + 0.55f),
                  )
                val arrowPath =
                  Path().apply {
                    moveTo(mid.x, mid.y)
                    lineTo(wing1.x, wing1.y)
                    moveTo(mid.x, mid.y)
                    lineTo(wing2.x, wing2.y)
                  }
                drawPath(
                  path = arrowPath,
                  color = primaryColor,
                  style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
              }

              // Draw numbered touch point markers
              if (showTouchLocation) {
                val radius = 8.dp.toPx()
                labelPaint.textSize = 9.dp.toPx()
                allPoints.forEachIndexed { idx, pt ->
                  val isStart = idx == 0
                  drawCircle(
                    color = (if (isStart) primaryColor else secondaryColor).copy(alpha = 0.25f),
                    radius = radius + 3.dp.toPx(),
                    center = pt,
                  )
                  drawCircle(
                    color = if (isStart) primaryColor else secondaryColor,
                    radius = radius,
                    center = pt,
                  )
                  labelPaint.color =
                    if (isStart) onPrimaryColor.toArgb() else onTertiaryColor.toArgb()
                  val textOffset = (labelPaint.descent() + labelPaint.ascent()) / 2f
                  drawContext.canvas.nativeCanvas.drawText(
                    if (isStart) "S" else idx.toString(),
                    pt.x,
                    pt.y - textOffset,
                    labelPaint,
                  )
                }
              }
            }
          }

          Text(
            text =
              "Start (${startXStr.ifBlank { "0" }}$unitSuffix, ${startYStr.ifBlank { "0" }}$unitSuffix) · ${swipes.size} swipe${if (swipes.size == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Start X and Start Y
    Text(
      text = "Start Position",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = startXStr,
        onValueChange = onStartXChange,
        label = { Text("Start X ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("gesture_seq_start_x_input"),
      )
      OutlinedTextField(
        value = startYStr,
        onValueChange = onStartYChange,
        label = { Text("Start Y ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("gesture_seq_start_y_input"),
      )
    }

    // Swipes list
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Swipes (${swipes.size})",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = unitSuffix,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    swipes.forEachIndexed { index, swipe ->
      val prevX = if (index == 0) startXStr else swipes[index - 1].x
      val prevY = if (index == 0) startYStr else swipes[index - 1].y
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("gesture_seq_swipe_card_$index"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Swipe ${index + 1}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  "From (${prevX.ifBlank { "0" }}$unitSuffix, ${prevY.ifBlank { "0" }}$unitSuffix)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (swipes.size > 1) {
              IconButton(
                onClick = {
                  haptics.tick()
                  onSwipesChange(swipes.toMutableList().apply { removeAt(index) })
                },
                modifier = Modifier.testTag("gesture_seq_remove_swipe_$index"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = "Remove Swipe ${index + 1}",
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = swipe.x,
              onValueChange = { newX ->
                val updated = swipes.toMutableList()
                updated[index] = swipe.copy(x = newX)
                onSwipesChange(updated)
              },
              label = { Text("X ($unitSuffix)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("gesture_seq_swipe_x_$index"),
            )
            OutlinedTextField(
              value = swipe.y,
              onValueChange = { newY ->
                val updated = swipes.toMutableList()
                updated[index] = swipe.copy(y = newY)
                onSwipesChange(updated)
              },
              label = { Text("Y ($unitSuffix)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("gesture_seq_swipe_y_$index"),
            )
          }
        }
      }
    }

    OutlinedButton(
      onClick = {
        haptics.click()
        val last = swipes.lastOrNull()
        val defaultX =
          last?.x?.ifBlank { if (usePercentage) "50" else (screenW / 2).toString() }
            ?: if (usePercentage) "50" else (screenW / 2).toString()
        val defaultY =
          if (usePercentage) {
            if ((last?.y?.toFloatOrNull() ?: 50f) > 50f) "25" else "75"
          } else {
            val midH = screenH / 2
            if ((last?.y?.toFloatOrNull() ?: midH.toFloat()) > midH) {
              (screenH * 0.25f).roundToInt().toString()
            } else {
              (screenH * 0.75f).roundToInt().toString()
            }
          }
        onSwipesChange(swipes + GestureSwipePoint(x = defaultX, y = defaultY))
      },
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("gesture_seq_add_swipe"),
    ) {
      Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("Add Swipe Point")
    }

    // Duration (ms)
    OutlinedTextField(
      value = durationStr,
      onValueChange = onDurationChange,
      label = { Text("Duration (ms)") },
      placeholder = { Text("320") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("gesture_seq_duration_input"),
    )

    // Block next actions until complete checkbox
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
          .testTag("gesture_seq_block_until_complete_row"),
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
          modifier = Modifier.testTag("gesture_seq_block_until_complete_checkbox"),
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
private fun SequenceRadioOptionTile(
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
