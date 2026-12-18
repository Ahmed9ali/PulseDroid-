package com.example.ui.components

import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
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
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PinchZoomConfigSection(
  usePercentage: Boolean,
  onUsePercentageChange: (Boolean) -> Unit,
  showTouchLocation: Boolean,
  onShowTouchLocationChange: (Boolean) -> Unit,
  showTouchOverlay: Boolean,
  onShowTouchOverlayChange: (Boolean) -> Unit,
  point1XStr: String,
  onPoint1XChange: (String) -> Unit,
  point1YStr: String,
  onPoint1YChange: (String) -> Unit,
  point2XStr: String,
  onPoint2XChange: (String) -> Unit,
  point2YStr: String,
  onPoint2YChange: (String) -> Unit,
  zoomIn: Boolean,
  onZoomInChange: (Boolean) -> Unit,
  zoomAmountPercentStr: String,
  onZoomAmountPercentChange: (String) -> Unit,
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
  val zoomAmountValue = (zoomAmountPercentStr.toFloatOrNull() ?: 50f).coerceIn(5f, 100f)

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
      onPoint1XChange(convertCoord(point1XStr, screenW, toPercent))
      onPoint1YChange(convertCoord(point1YStr, screenH, toPercent))
      onPoint2XChange(convertCoord(point2XStr, screenW, toPercent))
      onPoint2YChange(convertCoord(point2YStr, screenH, toPercent))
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
      PinchRadioOptionTile(
        label = "Pixels",
        selected = !usePercentage,
        onClick = { convertMode(false) },
        modifier = Modifier.weight(1f).testTag("pinch_unit_pixels"),
      )
      PinchRadioOptionTile(
        label = "Percentage",
        selected = usePercentage,
        onClick = { convertMode(true) },
        modifier = Modifier.weight(1f).testTag("pinch_unit_percentage"),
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
          .testTag("pinch_show_touch_location_row"),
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
          modifier = Modifier.testTag("pinch_show_touch_location_checkbox"),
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

    // Touch location overlay toggle + screen resolution readout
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
          .testTag("pinch_touch_overlay_toggle"),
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
          modifier = Modifier.testTag("pinch_touch_overlay_switch"),
        )
      }
    }

    // Live Preview Canvas when either indicator toggle is enabled
    AnimatedVisibility(visible = showTouchLocation || showTouchOverlay) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("pinch_overlay_preview"),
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
              text = if (zoomIn) "Pinch Zoom In Preview" else "Pinch Zoom Out Preview",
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

              val p1 =
                Offset(
                  x = size.width * toFrac(point1XStr, screenW, 0.28f),
                  y = size.height * toFrac(point1YStr, screenH, 0.5f),
                )
              val p2 =
                Offset(
                  x = size.width * toFrac(point2XStr, screenW, 0.72f),
                  y = size.height * toFrac(point2YStr, screenH, 0.5f),
                )
              val mid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
              val rawDx = p1.x - mid.x
              val rawDy = p1.y - mid.y
              val rawLen = hypot(rawDx, rawDy)
              val ux = if (rawLen < 1f) -1f else rawDx / rawLen
              val uy = if (rawLen < 1f) 0f else rawDy / rawLen
              val baseHalf = if (rawLen < 1f) size.width * 0.2f else rawLen
              val amt = zoomAmountValue / 100f
              val innerHalf = (baseHalf * (1f - amt * 0.72f)).coerceAtLeast(6.dp.toPx())
              val outerHalf = (baseHalf * (1f + amt * 0.28f)).coerceAtLeast(innerHalf + 8.dp.toPx())

              val (s1, e1, s2, e2) =
                if (zoomIn) {
                  PinchEndpoints(
                    start1 = Offset((mid.x + ux * innerHalf).coerceIn(4f, size.width - 4f), (mid.y + uy * innerHalf).coerceIn(4f, size.height - 4f)),
                    end1 = Offset((mid.x + ux * outerHalf).coerceIn(4f, size.width - 4f), (mid.y + uy * outerHalf).coerceIn(4f, size.height - 4f)),
                    start2 = Offset((mid.x - ux * innerHalf).coerceIn(4f, size.width - 4f), (mid.y - uy * innerHalf).coerceIn(4f, size.height - 4f)),
                    end2 = Offset((mid.x - ux * outerHalf).coerceIn(4f, size.width - 4f), (mid.y - uy * outerHalf).coerceIn(4f, size.height - 4f)),
                  )
                } else {
                  PinchEndpoints(
                    start1 = Offset((mid.x + ux * outerHalf).coerceIn(4f, size.width - 4f), (mid.y + uy * outerHalf).coerceIn(4f, size.height - 4f)),
                    end1 = Offset((mid.x + ux * innerHalf).coerceIn(4f, size.width - 4f), (mid.y + uy * innerHalf).coerceIn(4f, size.height - 4f)),
                    start2 = Offset((mid.x - ux * outerHalf).coerceIn(4f, size.width - 4f), (mid.y - uy * outerHalf).coerceIn(4f, size.height - 4f)),
                    end2 = Offset((mid.x - ux * innerHalf).coerceIn(4f, size.width - 4f), (mid.y - uy * innerHalf).coerceIn(4f, size.height - 4f)),
                  )
                }

              // Connecting guide line
              drawLine(
                color = gridColor,
                start = p1,
                end = p2,
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
              )

              // Finger 1 & 2 motion paths + directional arrowheads
              val arrowSize = 6.dp.toPx()
              fun drawMotionArrow(from: Offset, to: Offset, color: androidx.compose.ui.graphics.Color) {
                drawLine(color, from, to, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                val angle = atan2(to.y - from.y, to.x - from.x)
                val wing1 = Offset(to.x - arrowSize * cos(angle - 0.55f), to.y - arrowSize * sin(angle - 0.55f))
                val wing2 = Offset(to.x - arrowSize * cos(angle + 0.55f), to.y - arrowSize * sin(angle + 0.55f))
                val arrow =
                  Path().apply {
                    moveTo(to.x, to.y)
                    lineTo(wing1.x, wing1.y)
                    moveTo(to.x, to.y)
                    lineTo(wing2.x, wing2.y)
                  }
                drawPath(arrow, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
              }

              drawMotionArrow(s1, e1, primaryColor)
              drawMotionArrow(s2, e2, secondaryColor)

              // Draw numbered touch point anchors
              if (showTouchLocation) {
                val radius = 7.5.dp.toPx()
                labelPaint.textSize = 8.5.dp.toPx()
                drawCircle(primaryColor.copy(alpha = 0.25f), radius = radius + 3.dp.toPx(), center = s1)
                drawCircle(primaryColor, radius = radius, center = s1)
                labelPaint.color = onPrimaryColor.toArgb()
                val textOffset = (labelPaint.descent() + labelPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText("1", s1.x, s1.y - textOffset, labelPaint)

                drawCircle(secondaryColor.copy(alpha = 0.25f), radius = radius + 3.dp.toPx(), center = s2)
                drawCircle(secondaryColor, radius = radius, center = s2)
                labelPaint.color = onTertiaryColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText("2", s2.x, s2.y - textOffset, labelPaint)
              }
            }
          }

          Text(
            text =
              "P1 (${point1XStr.ifBlank { "0" }}$unitSuffix, ${point1YStr.ifBlank { "0" }}$unitSuffix) · P2 (${point2XStr.ifBlank { "0" }}$unitSuffix, ${point2YStr.ifBlank { "0" }}$unitSuffix) · ${zoomAmountValue.roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Point 1 X and Y
    Text(
      text = "Point 1 ($unitSuffix)",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = point1XStr,
        onValueChange = onPoint1XChange,
        label = { Text("Point 1 X ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("pinch_point1_x_input"),
      )
      OutlinedTextField(
        value = point1YStr,
        onValueChange = onPoint1YChange,
        label = { Text("Point 1 Y ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("pinch_point1_y_input"),
      )
    }

    // Point 2 X and Y
    Text(
      text = "Point 2 ($unitSuffix)",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = point2XStr,
        onValueChange = onPoint2XChange,
        label = { Text("Point 2 X ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("pinch_point2_x_input"),
      )
      OutlinedTextField(
        value = point2YStr,
        onValueChange = onPoint2YChange,
        label = { Text("Point 2 Y ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("pinch_point2_y_input"),
      )
    }

    // Zoom In / Zoom Out radio buttons
    Text(
      text = "Zoom Direction",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PinchRadioOptionTile(
        label = "Zoom In",
        selected = zoomIn,
        onClick = {
          haptics.tick()
          onZoomInChange(true)
        },
        modifier = Modifier.weight(1f).testTag("pinch_direction_zoom_in"),
      )
      PinchRadioOptionTile(
        label = "Zoom Out",
        selected = !zoomIn,
        onClick = {
          haptics.tick()
          onZoomInChange(false)
        },
        modifier = Modifier.weight(1f).testTag("pinch_direction_zoom_out"),
      )
    }

    // Zoom Amount (%) input + Slider
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      OutlinedTextField(
        value = zoomAmountPercentStr,
        onValueChange = onZoomAmountPercentChange,
        label = { Text("Zoom Amount (%)") },
        placeholder = { Text("50") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("pinch_zoom_amount_input"),
      )
      Slider(
        value = zoomAmountValue,
        onValueChange = {
          haptics.tick()
          onZoomAmountPercentChange(it.roundToInt().toString())
        },
        valueRange = 5f..100f,
        modifier = Modifier.fillMaxWidth().testTag("pinch_zoom_amount_slider"),
      )
    }

    // Duration (ms)
    OutlinedTextField(
      value = durationStr,
      onValueChange = onDurationChange,
      label = { Text("Duration (ms)") },
      placeholder = { Text("420") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("pinch_duration_input"),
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
          .testTag("pinch_block_until_complete_row"),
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
          modifier = Modifier.testTag("pinch_block_until_complete_checkbox"),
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

private data class PinchEndpoints(
  val start1: Offset,
  val end1: Offset,
  val start2: Offset,
  val end2: Offset,
)

@Composable
private fun PinchRadioOptionTile(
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
