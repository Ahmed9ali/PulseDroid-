package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import kotlin.math.roundToInt

enum class GestureStudioMode(val label: String) {
  TAP("Tap"),
  LONG_PRESS("Long Press"),
  SWIPE("Swipe"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GesturePickerScreen(
  initialMode: GestureStudioMode,
  showApplyToMacro: Boolean,
  onTestTap: (Float, Float, Long) -> Unit,
  onTestSwipe: (Float, Float, Float, Float, Long) -> Unit,
  onApplyToMacro: (Map<String, String>) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val haptics = LocalHapticEngine.current
  val displayMetrics = remember(context) { context.resources.displayMetrics }
  val screenW = displayMetrics.widthPixels.toFloat().coerceAtLeast(1080f)
  val screenH = displayMetrics.heightPixels.toFloat().coerceAtLeast(2200f)

  var mode by remember(initialMode) { mutableStateOf(initialMode) }
  var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
  var startFrac by remember { mutableStateOf(Offset(0.5f, 0.55f)) }
  var endFrac by remember { mutableStateOf(Offset(0.5f, 0.25f)) }
  var durationMs by remember { mutableFloatStateOf(if (initialMode == GestureStudioMode.TAP) 60f else 360f) }
  var pulseTrigger by remember { mutableIntStateOf(0) }

  val rippleRadius = remember { Animatable(0f) }
  LaunchedEffect(pulseTrigger) {
    rippleRadius.snapTo(0.2f)
    rippleRadius.animateTo(
      targetValue = 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
    )
  }

  val animatedStart by
    animateOffsetAsState(
      targetValue = Offset(startFrac.x * canvasSize.width, startFrac.y * canvasSize.height),
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "start_reticle",
    )
  val animatedEnd by
    animateOffsetAsState(
      targetValue = Offset(endFrac.x * canvasSize.width, endFrac.y * canvasSize.height),
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "end_reticle",
    )

  val realStartX = (startFrac.x * screenW).roundToInt()
  val realStartY = (startFrac.y * screenH).roundToInt()
  val realEndX = (endFrac.x * screenW).roundToInt()
  val realEndY = (endFrac.y * screenH).roundToInt()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Gesture & Tap Studio",
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            }
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ExpressiveConnectedFilterGroup(
        items = GestureStudioMode.entries,
        selectedItem = mode,
        labelProvider = { it.label },
        onSelect = {
          mode = it
          durationMs =
            when (it) {
              GestureStudioMode.TAP -> 60f
              GestureStudioMode.LONG_PRESS -> 750f
              GestureStudioMode.SWIPE -> 320f
            }
        },
      )

      // Interactive Touch & Trajectory Canvas
      Surface(
        modifier = Modifier.fillMaxWidth().weight(1f).testTag("gesture_canvas"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        val primaryColor = MaterialTheme.colorScheme.primary
        val secondaryColor = MaterialTheme.colorScheme.secondary
        val tertiaryColor = MaterialTheme.colorScheme.tertiary

        Box(
          modifier =
            Modifier.fillMaxSize()
              .onSizeChanged { canvasSize = it }
              .pointerInput(mode) {
                detectTapGestures { offset ->
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val h = size.height.toFloat().coerceAtLeast(1f)
                  startFrac = Offset((offset.x / w).coerceIn(0.02f, 0.98f), (offset.y / h).coerceIn(0.02f, 0.98f))
                  pulseTrigger++
                  haptics.confirm()
                }
              }
              .pointerInput(mode) {
                if (mode == GestureStudioMode.SWIPE) {
                  detectDragGestures(
                    onDragStart = { offset ->
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      startFrac = Offset((offset.x / w).coerceIn(0.02f, 0.98f), (offset.y / h).coerceIn(0.02f, 0.98f))
                      endFrac = startFrac
                      haptics.click()
                    },
                    onDrag = { change, _ ->
                      change.consume()
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      endFrac =
                        Offset(
                          (change.position.x / w).coerceIn(0.02f, 0.98f),
                          (change.position.y / h).coerceIn(0.02f, 0.98f),
                        )
                      haptics.gestureStep()
                    },
                    onDragEnd = {
                      pulseTrigger++
                      haptics.confirm()
                    },
                  )
                }
              }
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle architectural coordinate grid
            val stepX = size.width / 6f
            val stepY = size.height / 10f
            for (i in 1..5) {
              drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), strokeWidth = 1.dp.toPx())
            }
            for (j in 1..9) {
              drawLine(gridColor, Offset(0f, stepY * j), Offset(size.width, stepY * j), strokeWidth = 1.dp.toPx())
            }

            // Crosshair for active touch point
            drawLine(
              color = primaryColor.copy(alpha = 0.25f),
              start = Offset(animatedStart.x, 0f),
              end = Offset(animatedStart.x, size.height),
              strokeWidth = 1.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
            )
            drawLine(
              color = primaryColor.copy(alpha = 0.25f),
              start = Offset(0f, animatedStart.y),
              end = Offset(size.width, animatedStart.y),
              strokeWidth = 1.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
            )

            if (mode == GestureStudioMode.SWIPE) {
              drawLine(
                color = secondaryColor,
                start = animatedStart,
                end = animatedEnd,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
              )
              drawCircle(color = secondaryColor, radius = 14.dp.toPx(), center = animatedEnd)
              drawCircle(
                color = secondaryColor.copy(alpha = 0.25f),
                radius = 28.dp.toPx() * rippleRadius.value,
                center = animatedEnd,
                style = Stroke(2.dp.toPx()),
              )
            }

            // Physics ripple ring around tap / start reticle
            drawCircle(
              color = tertiaryColor.copy(alpha = 0.35f),
              radius = 38.dp.toPx() * rippleRadius.value,
              center = animatedStart,
              style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(color = primaryColor, radius = 14.dp.toPx(), center = animatedStart)
            drawCircle(color = primaryColor.copy(alpha = 0.3f), radius = 24.dp.toPx(), center = animatedStart)
          }

          Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
          ) {
            Text(
              text =
                if (mode == GestureStudioMode.SWIPE) {
                  "Drag anywhere to draw swipe\n($realStartX, $realStartY) → ($realEndX, $realEndY)"
                } else {
                  "Tap anywhere to place target\nX: $realStartX px  •  Y: $realStartY px"
                },
              style = CodeTextStyle,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Gesture Duration: ${durationMs.roundToInt()} ms",
          style = MaterialTheme.typography.titleSmall,
        )
        Slider(
          value = durationMs,
          onValueChange = {
            durationMs = it
            haptics.tick()
          },
          valueRange = 40f..1500f,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = {
            haptics.click()
            val dur = durationMs.roundToInt().toLong()
            if (mode == GestureStudioMode.SWIPE) {
              onTestSwipe(
                realStartX.toFloat(),
                realStartY.toFloat(),
                realEndX.toFloat(),
                realEndY.toFloat(),
                dur,
              )
            } else {
              onTestTap(realStartX.toFloat(), realStartY.toFloat(), dur)
            }
          },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier = Modifier.weight(1f).testTag("test_gesture_button"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Test Live", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Button(
          onClick = {
            haptics.confirm()
            val dur = durationMs.roundToInt().toString()
            val result =
              when (mode) {
                GestureStudioMode.SWIPE ->
                  mapOf(
                    "gestureMode" to "SWIPE",
                    "startX" to realStartX.toString(),
                    "startY" to realStartY.toString(),
                    "endX" to realEndX.toString(),
                    "endY" to realEndY.toString(),
                    "durationMs" to dur,
                  )
                GestureStudioMode.LONG_PRESS ->
                  mapOf(
                    "gestureMode" to "LONG_PRESS",
                    "x" to realStartX.toString(),
                    "y" to realStartY.toString(),
                    "durationMs" to dur,
                  )
                GestureStudioMode.TAP ->
                  mapOf(
                    "gestureMode" to "TAP",
                    "x" to realStartX.toString(),
                    "y" to realStartY.toString(),
                    "durationMs" to dur,
                  )
              }
            onApplyToMacro(result)
          },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier = Modifier.weight(1f).testTag("apply_gesture_button"),
        ) {
          Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            if (showApplyToMacro) "Use in Macro" else "Create Tap Macro",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
