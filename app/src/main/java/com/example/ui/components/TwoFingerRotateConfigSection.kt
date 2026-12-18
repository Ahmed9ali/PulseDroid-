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
import androidx.compose.ui.graphics.Color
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TwoFingerRotateConfigSection(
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
  rotationDegreesStr: String,
  onRotationDegreesChange: (String) -> Unit,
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
  val rotationDegValue = (rotationDegreesStr.toFloatOrNull() ?: 90f).coerceIn(-360f, 360f)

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
      RotateRadioOptionTile(
        label = "Pixels",
        selected = !usePercentage,
        onClick = { convertMode(false) },
        modifier = Modifier.weight(1f).testTag("rotate_unit_pixels"),
      )
      RotateRadioOptionTile(
        label = "Percentage",
        selected = usePercentage,
        onClick = { convertMode(true) },
        modifier = Modifier.weight(1f).testTag("rotate_unit_percentage"),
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
          .testTag("rotate_show_touch_location_row"),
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
          modifier = Modifier.testTag("rotate_show_touch_location_checkbox"),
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
          .testTag("rotate_touch_overlay_toggle"),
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
          modifier = Modifier.testTag("rotate_touch_overlay_switch"),
        )
      }
    }

    // Live Preview Canvas when either indicator toggle is enabled
    AnimatedVisibility(visible = showTouchLocation || showTouchOverlay) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("rotate_overlay_preview"),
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
              text = "Rotation Preview (${rotationDegValue.roundToInt()}°)",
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
              val d1x = p1.x - mid.x
              val d1y = p1.y - mid.y
              val rawR1 = hypot(d1x, d1y)
              val r1 = if (rawR1 < 1f) size.width * 0.22f else rawR1
              val d2x = p2.x - mid.x
              val d2y = p2.y - mid.y
              val rawR2 = hypot(d2x, d2y)
              val r2 = if (rawR2 < 1f) r1 else rawR2
              val baseAngle1 = if (rawR1 < 1f) PI else atan2(d1y.toDouble(), d1x.toDouble())
              val baseAngle2 = if (rawR2 < 1f) 0.0 else atan2(d2y.toDouble(), d2x.toDouble())
              val sweepRad = rotationDegValue.toDouble() * (PI / 180.0)
              val steps = maxOf(20, (abs(rotationDegValue) / 6f).toInt())

              // Orbit guide circle
              drawCircle(
                color = gridColor,
                radius = (r1 + r2) * 0.5f,
                center = mid,
                style =
                  Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                  ),
              )
              // Center pivot dot
              drawCircle(color = gridColor, radius = 2.5.dp.toPx(), center = mid)

              val arrowSize = 6.dp.toPx()
              fun drawArcStroke(baseAngle: Double, radius: Float, color: Color): Offset {
                val path = Path()
                var prev = Offset.Zero
                var last = Offset.Zero
                for (i in 0..steps) {
                  val frac = i.toFloat() / steps.toFloat()
                  val theta = baseAngle + sweepRad * frac
                  val pt =
                    Offset(
                      x = (mid.x + radius * cos(theta).toFloat()).coerceIn(4f, size.width - 4f),
                      y = (mid.y + radius * sin(theta).toFloat()).coerceIn(4f, size.height - 4f),
                    )
                  if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                  if (i == steps - 1) prev = pt
                  if (i == steps) last = pt
                }
                drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

                if (abs(rotationDegValue) >= 5f) {
                  val tangentAngle = atan2(last.y - prev.y, last.x - prev.x)
                  val w1 =
                    Offset(
                      last.x - arrowSize * cos(tangentAngle - 0.55f),
                      last.y - arrowSize * sin(tangentAngle - 0.55f),
                    )
                  val w2 =
                    Offset(
                      last.x - arrowSize * cos(tangentAngle + 0.55f),
                      last.y - arrowSize * sin(tangentAngle + 0.55f),
                    )
                  val arrow =
                    Path().apply {
                      moveTo(last.x, last.y)
                      lineTo(w1.x, w1.y)
                      moveTo(last.x, last.y)
                      lineTo(w2.x, w2.y)
                    }
                  drawPath(arrow, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                }
                return Offset(
                  x = (mid.x + radius * cos(baseAngle).toFloat()).coerceIn(4f, size.width - 4f),
                  y = (mid.y + radius * sin(baseAngle).toFloat()).coerceIn(4f, size.height - 4f),
                )
              }

              val start1 = drawArcStroke(baseAngle1, r1, primaryColor)
              val start2 = drawArcStroke(baseAngle2, r2, secondaryColor)

              if (showTouchLocation) {
                val markerR = 7.5.dp.toPx()
                labelPaint.textSize = 8.5.dp.toPx()
                val textOffset = (labelPaint.descent() + labelPaint.ascent()) / 2f

                drawCircle(primaryColor.copy(alpha = 0.25f), radius = markerR + 3.dp.toPx(), center = start1)
                drawCircle(primaryColor, radius = markerR, center = start1)
                labelPaint.color = onPrimaryColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText("1", start1.x, start1.y - textOffset, labelPaint)

                drawCircle(secondaryColor.copy(alpha = 0.25f), radius = markerR + 3.dp.toPx(), center = start2)
                drawCircle(secondaryColor, radius = markerR, center = start2)
                labelPaint.color = onTertiaryColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText("2", start2.x, start2.y - textOffset, labelPaint)
              }
            }
          }

          Text(
            text =
              "P1 (${point1XStr.ifBlank { "0" }}$unitSuffix, ${point1YStr.ifBlank { "0" }}$unitSuffix) · P2 (${point2XStr.ifBlank { "0" }}$unitSuffix, ${point2YStr.ifBlank { "0" }}$unitSuffix) · ${rotationDegValue.roundToInt()}°",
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
        modifier = Modifier.weight(1f).testTag("rotate_point1_x_input"),
      )
      OutlinedTextField(
        value = point1YStr,
        onValueChange = onPoint1YChange,
        label = { Text("Point 1 Y ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("rotate_point1_y_input"),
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
        modifier = Modifier.weight(1f).testTag("rotate_point2_x_input"),
      )
      OutlinedTextField(
        value = point2YStr,
        onValueChange = onPoint2YChange,
        label = { Text("Point 2 Y ($unitSuffix)") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("rotate_point2_y_input"),
      )
    }

    // Rotation Degrees (°) input + slider
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      OutlinedTextField(
        value = rotationDegreesStr,
        onValueChange = onRotationDegreesChange,
        label = { Text("Rotation Degrees (°)") },
        placeholder = { Text("90") },
        supportingText = { Text("Positive = Clockwise · Negative = Counter-clockwise") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rotate_degrees_input"),
      )
      Slider(
        value = rotationDegValue,
        onValueChange = {
          haptics.tick()
          onRotationDegreesChange(it.roundToInt().toString())
        },
        valueRange = -360f..360f,
        modifier = Modifier.fillMaxWidth().testTag("rotate_degrees_slider"),
      )
    }

    // Duration (ms)
    OutlinedTextField(
      value = durationStr,
      onValueChange = onDurationChange,
      label = { Text("Duration (ms)") },
      placeholder = { Text("520") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("rotate_duration_input"),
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
          .testTag("rotate_block_until_complete_row"),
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
          modifier = Modifier.testTag("rotate_block_until_complete_checkbox"),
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
private fun RotateRadioOptionTile(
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
