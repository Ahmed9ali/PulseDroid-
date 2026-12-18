package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.haptics.LocalHapticEngine
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ScheduleClockUnit(val label: String, val shortLabel: String) {
  HOUR("Hour", "HR"),
  MINUTE("Minute", "MIN"),
  SECOND("Second", "SEC"),
}

fun formatScheduleTime12h(hour24: Int, minute: Int, second: Int): String {
  val safeHour = hour24.coerceIn(0, 23)
  val safeMinute = minute.coerceIn(0, 59)
  val safeSecond = second.coerceIn(0, 59)
  val period = if (safeHour < 12) "AM" else "PM"
  val hour12 = (safeHour % 12).let { if (it == 0) 12 else it }
  return String.format(Locale.US, "%02d:%02d:%02d %s", hour12, safeMinute, safeSecond, period)
}

fun formatScheduleTime24h(hour24: Int, minute: Int, second: Int): String =
  String.format(
    Locale.US,
    "%02d:%02d:%02d",
    hour24.coerceIn(0, 23),
    minute.coerceIn(0, 59),
    second.coerceIn(0, 59),
  )

@Composable
fun ScheduleClockPicker(
  hour24: Int,
  minute: Int,
  second: Int,
  onTimeChange: (hour24: Int, minute: Int, second: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  var activeUnit by remember { mutableStateOf(ScheduleClockUnit.HOUR) }

  val isPm = hour24 >= 12
  val hour12 = (hour24 % 12).let { if (it == 0) 12 else it }

  val setHour12: (Int) -> Unit = { newHour12 ->
    val normalized = ((newHour12 - 1).mod(12)) + 1
    val nextHour24 =
      if (isPm) {
        if (normalized == 12) 12 else normalized + 12
      } else {
        if (normalized == 12) 0 else normalized
      }
    onTimeChange(nextHour24, minute, second)
  }

  Column(
    modifier = modifier.fillMaxWidth().testTag("schedule_clock_picker"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Digital HH : MM : SS selector header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      TimeUnitBox(
        valueText = String.format(Locale.US, "%02d", hour12),
        unitLabel = "HR",
        selected = activeUnit == ScheduleClockUnit.HOUR,
        onClick = {
          haptics.tick()
          activeUnit = ScheduleClockUnit.HOUR
        },
        modifier = Modifier.weight(1f).testTag("clock_unit_hour"),
      )
      Text(
        text = ":",
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      TimeUnitBox(
        valueText = String.format(Locale.US, "%02d", minute),
        unitLabel = "MIN",
        selected = activeUnit == ScheduleClockUnit.MINUTE,
        onClick = {
          haptics.tick()
          activeUnit = ScheduleClockUnit.MINUTE
        },
        modifier = Modifier.weight(1f).testTag("clock_unit_minute"),
      )
      Text(
        text = ":",
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      TimeUnitBox(
        valueText = String.format(Locale.US, "%02d", second),
        unitLabel = "SEC",
        selected = activeUnit == ScheduleClockUnit.SECOND,
        onClick = {
          haptics.tick()
          activeUnit = ScheduleClockUnit.SECOND
        },
        modifier = Modifier.weight(1f).testTag("clock_unit_second"),
      )
    }

    // AM / PM segmented toggle
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PeriodToggleButton(
        label = "AM",
        selected = !isPm,
        onClick = {
          if (isPm) {
            haptics.tick()
            onTimeChange(hour24 - 12, minute, second)
          }
        },
        modifier = Modifier.weight(1f).testTag("clock_period_am"),
      )
      PeriodToggleButton(
        label = "PM",
        selected = isPm,
        onClick = {
          if (!isPm) {
            haptics.tick()
            onTimeChange(hour24 + 12, minute, second)
          }
        },
        modifier = Modifier.weight(1f).testTag("clock_period_pm"),
      )
    }

    // Analog Clock Dial
    val selectedValue =
      when (activeUnit) {
        ScheduleClockUnit.HOUR -> hour12
        ScheduleClockUnit.MINUTE -> minute
        ScheduleClockUnit.SECOND -> second
      }

    AnalogClockDial(
      activeUnit = activeUnit,
      selectedValue = selectedValue,
      onValueChanged = { nextVal, fromTap ->
        if (nextVal != selectedValue) {
          haptics.tick()
        }
        when (activeUnit) {
          ScheduleClockUnit.HOUR -> {
            setHour12(nextVal)
            if (fromTap) activeUnit = ScheduleClockUnit.MINUTE
          }
          ScheduleClockUnit.MINUTE -> {
            onTimeChange(hour24, nextVal.coerceIn(0, 59), second)
            if (fromTap) activeUnit = ScheduleClockUnit.SECOND
          }
          ScheduleClockUnit.SECOND -> {
            onTimeChange(hour24, minute, nextVal.coerceIn(0, 59))
          }
        }
      },
    )

    // Fine-tune stepper row for exact 1-step precision
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        FilledTonalIconButton(
          onClick = {
            haptics.tick()
            when (activeUnit) {
              ScheduleClockUnit.HOUR -> onTimeChange((hour24 + 23) % 24, minute, second)
              ScheduleClockUnit.MINUTE -> onTimeChange(hour24, (minute + 59) % 60, second)
              ScheduleClockUnit.SECOND -> onTimeChange(hour24, minute, (second + 59) % 60)
            }
          },
          modifier = Modifier.testTag("clock_decrement_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Remove,
            contentDescription = "Decrease ${activeUnit.label}",
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text =
              when (activeUnit) {
                ScheduleClockUnit.HOUR -> String.format(Locale.US, "Hour %02d %s", hour12, if (isPm) "PM" else "AM")
                ScheduleClockUnit.MINUTE -> String.format(Locale.US, "Minute %02d", minute)
                ScheduleClockUnit.SECOND -> String.format(Locale.US, "Second %02d", second)
              },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Tap dial or use − / +",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        FilledTonalIconButton(
          onClick = {
            haptics.tick()
            when (activeUnit) {
              ScheduleClockUnit.HOUR -> onTimeChange((hour24 + 1) % 24, minute, second)
              ScheduleClockUnit.MINUTE -> onTimeChange(hour24, (minute + 1) % 60, second)
              ScheduleClockUnit.SECOND -> onTimeChange(hour24, minute, (second + 1) % 60)
            }
          },
          modifier = Modifier.testTag("clock_increment_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "Increase ${activeUnit.label}",
          )
        }
      }
    }
  }
}

@Composable
private fun TimeUnitBox(
  valueText: String,
  unitLabel: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "unit_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "unit_border",
    )
  val contentColor =
    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = bgColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    modifier =
      modifier.heightIn(min = 58.dp).semantics {
        contentDescription = "Select $unitLabel, currently $valueText"
      },
  ) {
    Column(
      modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = valueText,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = contentColor,
        maxLines = 1,
      )
      Text(
        text = unitLabel,
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          letterSpacing = 0.8.sp,
        ),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun PeriodToggleButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLow,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "period_bg",
    )
  val textColor =
    if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = textColor,
      )
    }
  }
}

@Composable
private fun AnalogClockDial(
  activeUnit: ScheduleClockUnit,
  selectedValue: Int,
  onValueChanged: (value: Int, fromTap: Boolean) -> Unit,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
  val dialSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val dialBorderColor = MaterialTheme.colorScheme.outlineVariant

  val currentUnit by rememberUpdatedState(activeUnit)
  val currentCallback by rememberUpdatedState(onValueChanged)

  val labels =
    remember(activeUnit) {
      when (activeUnit) {
        ScheduleClockUnit.HOUR -> (1..12).map { it to it.toString() }
        ScheduleClockUnit.MINUTE,
        ScheduleClockUnit.SECOND -> (0..55 step 5).map { it to String.format(Locale.US, "%02d", it) }
      }
    }

  val selectedAngleDeg =
    when (activeUnit) {
      ScheduleClockUnit.HOUR -> ((selectedValue % 12) * 30f)
      ScheduleClockUnit.MINUTE,
      ScheduleClockUnit.SECOND -> (selectedValue * 6f)
    }

  val density = LocalDensity.current

  BoxWithConstraints(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    contentAlignment = Alignment.Center,
  ) {
    val dialSizeDp = minOf(maxWidth, 232.dp)
    val dialSizePx = with(density) { dialSizeDp.toPx() }
    val labelBoxSizeDp = 36.dp
    val labelBoxSizePx = with(density) { labelBoxSizeDp.toPx() }
    val centerPx = dialSizePx / 2f
    val labelRadiusPx = centerPx - with(density) { 28.dp.toPx() }
    val selectorRadiusPx = with(density) { 19.dp.toPx() }

    Box(
      modifier =
        Modifier.size(dialSizeDp)
          .clip(CircleShape)
          .border(1.dp, dialBorderColor, CircleShape)
          .background(dialSurfaceColor)
          .semantics {
            contentDescription = "${activeUnit.label} clock dial, currently $selectedValue"
          }
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              val next =
                pickClockValueFromOffset(
                  offset = offset,
                  center = Offset(size.width / 2f, size.height / 2f),
                  unit = currentUnit,
                )
              currentCallback(next, true)
            }
          }
          .pointerInput(Unit) {
            detectDragGestures { change, _ ->
              change.consume()
              val next =
                pickClockValueFromOffset(
                  offset = change.position,
                  center = Offset(size.width / 2f, size.height / 2f),
                  unit = currentUnit,
                )
              currentCallback(next, false)
            }
          },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = minOf(cx, cy)
        val handR = outerR - 28.dp.toPx()
        val tickOuterR = outerR - 5.dp.toPx()

        // Draw subtle tick marks around the rim
        for (i in 0 until 60) {
          val rad = ((i * 6.0) - 90.0) * (PI / 180.0)
          val isMajor = i % 5 == 0
          val tickLen = if (isMajor) 5.dp.toPx() else 2.5.dp.toPx()
          val start =
            Offset(
              x = cx + (tickOuterR - tickLen) * cos(rad).toFloat(),
              y = cy + (tickOuterR - tickLen) * sin(rad).toFloat(),
            )
          val end =
            Offset(
              x = cx + tickOuterR * cos(rad).toFloat(),
              y = cy + tickOuterR * sin(rad).toFloat(),
            )
          drawLine(
            color = onSurfaceVariantColor.copy(alpha = if (isMajor) 0.42f else 0.18f),
            start = start,
            end = end,
            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }

        // Draw clock hand from center to selected value
        val selectedRad = (selectedAngleDeg - 90f) * (PI / 180.0)
        val handleEnd =
          Offset(
            x = cx + handR * cos(selectedRad).toFloat(),
            y = cy + handR * sin(selectedRad).toFloat(),
          )

        drawLine(
          color = primaryColor,
          start = Offset(cx, cy),
          end = handleEnd,
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Center anchor dot
        drawCircle(
          color = primaryColor,
          radius = 4.5.dp.toPx(),
          center = Offset(cx, cy),
        )

        // Active selector knob
        drawCircle(
          color = primaryColor,
          radius = selectorRadiusPx,
          center = handleEnd,
        )

        // Inner dot when pointing between labeled 5-step ticks (for minute/second)
        val isOnLabelTick =
          activeUnit == ScheduleClockUnit.HOUR || selectedValue % 5 == 0
        if (!isOnLabelTick) {
          drawCircle(
            color = onPrimaryColor,
            radius = 3.5.dp.toPx(),
            center = handleEnd,
          )
        }
      }

      // Draw crisp typography dial labels centered over their angular positions
      labels.forEach { (value, text) ->
        val angleDeg =
          when (activeUnit) {
            ScheduleClockUnit.HOUR -> (value % 12) * 30.0
            ScheduleClockUnit.MINUTE,
            ScheduleClockUnit.SECOND -> value * 6.0
          }
        val rad = (angleDeg - 90.0) * (PI / 180.0)
        val xPx = centerPx + labelRadiusPx * cos(rad).toFloat() - labelBoxSizePx / 2f
        val yPx = centerPx + labelRadiusPx * sin(rad).toFloat() - labelBoxSizePx / 2f
        val isSelected = selectedValue == value

        Box(
          modifier =
            Modifier.offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
              .size(labelBoxSizeDp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = text,
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = if (isSelected) onPrimaryColor else onSurfaceColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
          )
        }
      }
    }
  }
}

private fun pickClockValueFromOffset(
  offset: Offset,
  center: Offset,
  unit: ScheduleClockUnit,
): Int {
  val dx = offset.x - center.x
  val dy = offset.y - center.y
  var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
  if (deg < 0.0) deg += 360.0
  return when (unit) {
    ScheduleClockUnit.HOUR -> ((deg / 30.0).roundToInt() % 12).let { if (it == 0) 12 else it }
    ScheduleClockUnit.MINUTE,
    ScheduleClockUnit.SECOND -> (deg / 6.0).roundToInt() % 60
  }
}
