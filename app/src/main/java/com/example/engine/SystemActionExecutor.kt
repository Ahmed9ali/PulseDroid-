package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.ActionType
import com.example.domain.model.ConstraintType
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroConstraint
import com.example.ui.components.readDeviceScreenResolution
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class ActionOutcome(
  val executed: Boolean,
  val partialWarning: Boolean = false,
  val message: String,
  val varUpdates: Map<String, String> = emptyMap(),
)

data class SystemDiagnostics(
  val batteryPercent: Int,
  val isCharging: Boolean,
  val isWifiConnected: Boolean,
  val isScreenOn: Boolean,
  val canWriteSettings: Boolean,
  val hasDndPolicyAccess: Boolean,
  val hasPostNotifications: Boolean,
  val isAccessibilityActive: Boolean,
)

class SystemActionExecutor(private val context: Context) {
  val appContext: Context
    get() = context.applicationContext
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .build()

  @Volatile private var torchOn = false

  fun ensureNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val engineChannel =
        NotificationChannel(
            CHANNEL_ENGINE,
            context.getString(R.string.notification_channel_engine_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = context.getString(R.string.notification_channel_engine_desc)
            setShowBadge(false)
          }
      val alertsChannel =
        NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_DEFAULT,
          )
          .apply { description = context.getString(R.string.notification_channel_alerts_desc) }
      nm.createNotificationChannel(engineChannel)
      nm.createNotificationChannel(alertsChannel)
    }
  }

  fun readDiagnostics(): SystemDiagnostics {
    val batteryStatus =
      context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 80
    val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging =
      status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val activeNet = cm.activeNetwork
    val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
    val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val screenOn = pm.isInteractive

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val notifGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
          context,
          android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      } else {
        true
      }

    return SystemDiagnostics(
      batteryPercent = pct,
      isCharging = isCharging,
      isWifiConnected = wifi,
      isScreenOn = screenOn,
      canWriteSettings = Settings.System.canWrite(context),
      hasDndPolicyAccess = nm.isNotificationPolicyAccessGranted,
      hasPostNotifications = notifGranted,
      isAccessibilityActive = PulseAccessibilityService.isEnabledInSettings(context),
    )
  }

  fun getBatteryPercent(): Int = readDiagnostics().batteryPercent

  fun isCharging(): Boolean = readDiagnostics().isCharging

  fun checkConstraints(constraints: List<MacroConstraint>): Pair<Boolean, String?> {
    if (constraints.isEmpty()) return true to null
    val diag = readDiagnostics()
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)

    for (c in constraints) {
      when (c.type) {
        ConstraintType.BATTERY_ABOVE -> {
          val min = c.params["minPercent"]?.toIntOrNull() ?: 20
          if (diag.batteryPercent <= min) {
            return false to "Skipped: Battery ${diag.batteryPercent}% <= $min%"
          }
        }
        ConstraintType.ONLY_WHILE_CHARGING -> {
          if (!diag.isCharging) {
            return false to "Skipped: Device is not charging"
          }
        }
        ConstraintType.WIFI_CONNECTED -> {
          if (!diag.isWifiConnected) {
            return false to "Skipped: Wi-Fi is disconnected"
          }
        }
        ConstraintType.SCREEN_IS_ON -> {
          if (!diag.isScreenOn) {
            return false to "Skipped: Screen is off"
          }
        }
        ConstraintType.TIME_WINDOW -> {
          val start = c.params["startHour"]?.toIntOrNull() ?: 22
          val end = c.params["endHour"]?.toIntOrNull() ?: 6
          val inside =
            if (start <= end) hour in start..end else (hour >= start || hour <= end)
          if (!inside) {
            return false to "Skipped: Current hour ($hour:00) outside $start:00–$end:00"
          }
        }
        ConstraintType.WEEKDAY_ONLY -> {
          if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
            return false to "Skipped: Weekend constraint active"
          }
        }
      }
    }
    return true to null
  }

  suspend fun executeAction(
    action: MacroAction,
    scriptRunner: suspend (String) -> ScriptExecutionResult,
  ): ActionOutcome {
    return when (action.type) {
      ActionType.SET_BRIGHTNESS -> {
        val percent = (action.params["percent"]?.toIntOrNull() ?: 50).coerceIn(5, 100)
        setBrightness(percent)
      }
      ActionType.SET_AUTO_ROTATE -> {
        val enabled = action.params["enabled"]?.toBooleanStrictOrNull() ?: true
        setAutoRotate(enabled)
      }
      ActionType.SET_DND_MODE -> {
        val enabled = action.params["enabled"]?.toBooleanStrictOrNull() ?: true
        setDndMode(enabled)
      }
      ActionType.SET_VOLUME -> {
        val stream = action.params["stream"] ?: "MEDIA"
        val percent = (action.params["percent"]?.toIntOrNull() ?: 60).coerceIn(0, 100)
        setVolume(stream, percent)
      }
      ActionType.TOGGLE_FLASHLIGHT -> {
        val mode = action.params["mode"] ?: "TOGGLE"
        setFlashlight(mode)
      }
      ActionType.SCREEN_TAP -> {
        val mode = action.params["clickMode"] ?: "XY_LOCATION"
        when (mode) {
          "CURRENT_FOCUS" -> {
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Click (Current Focus) requires Accessibility Service enabled",
              )
            } else {
              val ok = withContext(Dispatchers.Main) { service.clickCurrentFocus() }
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Clicked currently focused element"
                  else "No clickable focused element found",
              )
            }
          }
          "TEXT_CONTENT" -> {
            val text = action.params["targetText"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Click '$text' requires Accessibility Service enabled",
              )
            } else if (text.isBlank()) {
              ActionOutcome(executed = false, message = "Target text content is empty")
            } else {
              val ok = withContext(Dispatchers.Main) { service.clickNodeByText(text) }
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Clicked text '$text'"
                  else "Text '$text' not found on screen",
              )
            }
          }
          "VIEW_ID" -> {
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Click View ID '$viewId' requires Accessibility Service enabled",
              )
            } else if (viewId.isBlank()) {
              ActionOutcome(executed = false, message = "View ID is empty")
            } else {
              val ok = withContext(Dispatchers.Main) { service.clickNodeByViewId(viewId) }
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Clicked View ID '$viewId'"
                  else "View ID '$viewId' not found on screen",
              )
            }
          }
          "IDENTIFY_IN_APP" -> {
            val pkg = action.params["appPackage"].orEmpty()
            val targetText = action.params["targetText"].orEmpty()
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Identify in App click requires Accessibility Service enabled",
              )
            } else {
              val ok =
                withContext(Dispatchers.Main) {
                  service.clickInApp(pkg, targetText, viewId)
                }
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Clicked target in app '$pkg'"
                  else "Target not found in foreground app '$pkg'",
              )
            }
          }
          else -> {
            val x = action.params["x"]?.toFloatOrNull() ?: 540f
            val y = action.params["y"]?.toFloatOrNull() ?: 1100f
            val duration = action.params["durationMs"]?.toLongOrNull() ?: 60L
            performTap(x, y, duration)
          }
        }
      }
      ActionType.LONG_PRESS -> {
        val mode = action.params["clickMode"] ?: "XY_LOCATION"
        val duration = (action.params["durationMs"]?.toLongOrNull() ?: 750L).coerceAtLeast(450L)
        when (mode) {
          "CURRENT_FOCUS" -> {
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Long click (Current Focus) requires Accessibility Service enabled",
              )
            } else {
              val ok = service.longClickCurrentFocus(duration)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Long clicked currently focused element"
                  else "No long-clickable focused element found",
              )
            }
          }
          "TEXT_CONTENT" -> {
            val text = action.params["targetText"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Long click '$text' requires Accessibility Service enabled",
              )
            } else if (text.isBlank()) {
              ActionOutcome(executed = false, message = "Target text content is empty")
            } else {
              val ok = service.longClickNodeByText(text, duration)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Long clicked text '$text'"
                  else "Text '$text' not found on screen",
              )
            }
          }
          "VIEW_ID" -> {
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Long click View ID '$viewId' requires Accessibility Service enabled",
              )
            } else if (viewId.isBlank()) {
              ActionOutcome(executed = false, message = "View ID is empty")
            } else {
              val ok = service.longClickNodeByViewId(viewId, duration)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Long clicked View ID '$viewId'"
                  else "View ID '$viewId' not found on screen",
              )
            }
          }
          "IDENTIFY_IN_APP" -> {
            val pkg = action.params["appPackage"].orEmpty()
            val targetText = action.params["targetText"].orEmpty()
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Identify in App long click requires Accessibility Service enabled",
              )
            } else {
              val ok = service.longClickInApp(pkg, targetText, viewId, duration)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Long clicked target in app '$pkg'"
                  else "Target not found in foreground app '$pkg'",
              )
            }
          }
          else -> {
            val x = action.params["x"]?.toFloatOrNull() ?: 540f
            val y = action.params["y"]?.toFloatOrNull() ?: 1100f
            performTap(x, y, duration)
          }
        }
      }
      ActionType.SCREEN_SWIPE -> {
        val usePercent = action.params["coordUnit"] == "PERCENTAGE"
        val twoFinger = action.params["fingers"] == "TWO_FINGER"
        val blockUntilComplete =
          action.params["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
        val duration = (action.params["durationMs"]?.toLongOrNull() ?: 320L).coerceIn(40L, 4000L)
        val (screenW, screenH) = readDeviceScreenResolution(context)

        val rawSx = action.params["startX"]?.toFloatOrNull() ?: if (usePercent) 50f else 540f
        val rawSy = action.params["startY"]?.toFloatOrNull() ?: if (usePercent) 70f else 1600f
        val rawEx = action.params["endX"]?.toFloatOrNull() ?: if (usePercent) 50f else 540f
        val rawEy = action.params["endY"]?.toFloatOrNull() ?: if (usePercent) 25f else 600f

        val sx = if (usePercent) (rawSx.coerceIn(0f, 100f) / 100f) * screenW else rawSx
        val sy = if (usePercent) (rawSy.coerceIn(0f, 100f) / 100f) * screenH else rawSy
        val ex = if (usePercent) (rawEx.coerceIn(0f, 100f) / 100f) * screenW else rawEx
        val ey = if (usePercent) (rawEy.coerceIn(0f, 100f) / 100f) * screenH else rawEy

        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Gesture requires PulseMacro Accessibility Service enabled",
          )
        } else {
          val ok =
            service.performGesture(
              startX = sx,
              startY = sy,
              endX = ex,
              endY = ey,
              durationMs = duration,
              twoFinger = twoFinger,
              blockUntilComplete = blockUntilComplete,
            )
          val fingerText = if (twoFinger) "2-finger" else "1-finger"
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) {
                "$fingerText gesture (${sx.toInt()},${sy.toInt()}) → (${ex.toInt()},${ey.toInt()}) in ${duration}ms"
              } else {
                "$fingerText gesture cancelled"
              },
          )
        }
      }
      ActionType.CONTEXT_CLICK -> {
        val mode = action.params["clickMode"] ?: "XY_LOCATION"
        when (mode) {
          "CURRENT_FOCUS" -> {
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Context click (Current Focus) requires Accessibility Service enabled",
              )
            } else {
              val ok = service.contextClickCurrentFocus()
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Context clicked currently focused element"
                  else "No focused element available for context click",
              )
            }
          }
          "TEXT_CONTENT" -> {
            val text = action.params["targetText"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Context click '$text' requires Accessibility Service enabled",
              )
            } else if (text.isBlank()) {
              ActionOutcome(executed = false, message = "Target text content is empty")
            } else {
              val ok = service.contextClickNodeByText(text)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Context clicked text '$text'"
                  else "Text '$text' not found on screen",
              )
            }
          }
          "VIEW_ID" -> {
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Context click View ID '$viewId' requires Accessibility Service enabled",
              )
            } else if (viewId.isBlank()) {
              ActionOutcome(executed = false, message = "View ID is empty")
            } else {
              val ok = service.contextClickNodeByViewId(viewId)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Context clicked View ID '$viewId'"
                  else "View ID '$viewId' not found on screen",
              )
            }
          }
          "IDENTIFY_IN_APP" -> {
            val pkg = action.params["appPackage"].orEmpty()
            val targetText = action.params["targetText"].orEmpty()
            val viewId = action.params["viewId"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Identify in App context click requires Accessibility Service enabled",
              )
            } else {
              val ok = service.contextClickInApp(pkg, targetText, viewId)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Context clicked target in app '$pkg'"
                  else "Target not found in foreground app '$pkg'",
              )
            }
          }
          else -> {
            val x = action.params["x"]?.toFloatOrNull() ?: 540f
            val y = action.params["y"]?.toFloatOrNull() ?: 1100f
            val targetText = action.params["targetText"].orEmpty()
            val service = PulseAccessibilityService.instance
            if (service == null) {
              ActionOutcome(
                executed = false,
                partialWarning = true,
                message = "Context click requires PulseMacro Accessibility Service",
              )
            } else {
              val ok = service.performContextClickAt(x, y, targetText)
              ActionOutcome(
                executed = ok,
                partialWarning = !ok,
                message =
                  if (ok) "Context click at (${x.toInt()}, ${y.toInt()})"
                  else "Context click cancelled",
              )
            }
          }
        }
      }
      ActionType.COPY_TEXT -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Copy requires PulseMacro Accessibility Service",
          )
        } else {
          val ok = withContext(Dispatchers.Main) { service.performFocusedCopy() }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message = if (ok) "Copied selected text" else "No selectable text found to copy",
          )
        }
      }
      ActionType.CUT_TEXT -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Cut requires PulseMacro Accessibility Service",
          )
        } else {
          val ok = withContext(Dispatchers.Main) { service.performFocusedCut() }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message = if (ok) "Cut selected text" else "No selectable text found to cut",
          )
        }
      }
      ActionType.PASTE_TEXT -> {
        val useCustom = action.params["pasteSource"] == "CUSTOM_TEXT"
        val customText = action.params["customText"].orEmpty()
        val clearExisting = action.params["clearExisting"]?.toBooleanStrictOrNull() ?: false
        val targetMode = action.params["pasteTarget"] ?: "CURRENT_FOCUS"
        val viewId = action.params["viewId"].orEmpty()
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Paste requires PulseMacro Accessibility Service",
          )
        } else if (useCustom && customText.isBlank()) {
          ActionOutcome(executed = false, message = "Custom paste text is empty")
        } else {
          val ok =
            withContext(Dispatchers.Main) {
              service.performPasteIntoTarget(
                useCustomText = useCustom,
                customText = customText,
                clearExisting = clearExisting,
                targetMode = targetMode,
                viewId = viewId,
              )
            }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) {
                val srcLabel = if (useCustom) "custom text" else "clipboard text"
                val dstLabel = if (targetMode == "VIEW_ID") "View ID '$viewId'" else "focused field"
                val clearNote = if (clearExisting) " (cleared existing)" else ""
                "Pasted $srcLabel into $dstLabel$clearNote"
              } else {
                "Target field not found for paste"
              },
          )
        }
      }
      ActionType.CLEAR_SELECTION -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Clear selection requires PulseMacro Accessibility Service",
          )
        } else {
          val ok = withContext(Dispatchers.Main) { service.performClearSelection() }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message = if (ok) "Cleared text selection" else "No active text selection found",
          )
        }
      }
      ActionType.GESTURE_SEQUENCE -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Gesture sequence requires PulseMacro Accessibility Service",
          )
        } else if (action.params.containsKey("swipes") || action.params.containsKey("startX")) {
          val usePercent = action.params["coordUnit"] == "PERCENTAGE"
          val blockUntilComplete =
            action.params["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
          val segmentDuration =
            (action.params["durationMs"]?.toLongOrNull() ?: 320L).coerceIn(40L, 4000L)
          val (screenW, screenH) = readDeviceScreenResolution(context)

          val rawSx = action.params["startX"]?.toFloatOrNull() ?: if (usePercent) 50f else 540f
          val rawSy = action.params["startY"]?.toFloatOrNull() ?: if (usePercent) 70f else 1600f
          val toPxX: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenW else v
          }
          val toPxY: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenH else v
          }

          val points = mutableListOf(toPxX(rawSx) to toPxY(rawSy))
          val rawSwipes = action.params["swipes"].orEmpty()
          rawSwipes.split(';').forEach { segment ->
            val parts = segment.split(',').mapNotNull { it.trim().toFloatOrNull() }
            if (parts.size >= 2) {
              points += toPxX(parts[0]) to toPxY(parts[1])
            }
          }

          if (points.size < 2) {
            ActionOutcome(executed = false, message = "Gesture sequence needs at least one swipe point")
          } else {
            val ok =
              service.performGestureSequencePath(
                points = points,
                segmentDurationMs = segmentDuration,
                blockUntilComplete = blockUntilComplete,
              )
            val swipeCount = points.size - 1
            ActionOutcome(
              executed = ok,
              partialWarning = !ok,
              message =
                if (ok) {
                  "Executed gesture sequence ($swipeCount swipe${if (swipeCount == 1) "" else "s"})" +
                    if (!blockUntilComplete) " [non-blocking]" else ""
                } else {
                  "Gesture sequence cancelled or rejected"
                },
            )
          }
        } else {
          val steps = action.params["steps"].orEmpty()
          val gapMs = action.params["delayBetweenMs"]?.toLongOrNull() ?: 160L
          if (steps.isBlank()) {
            ActionOutcome(executed = false, message = "Gesture sequence has no steps")
          } else {
            val (done, total) = service.performGestureSequence(steps, gapMs)
            ActionOutcome(
              executed = done == total && total > 0,
              partialWarning = done in 1 until total || total == 0,
              message = "Executed $done/$total gesture step(s)",
            )
          }
        }
      }
      ActionType.PRESS_ENTER -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Press Enter requires PulseMacro Accessibility Service",
          )
        } else {
          val ok = withContext(Dispatchers.Main) { service.performPressEnter() }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) "Sent Enter / IME submit action"
              else "Press Enter unsupported on focused node (requires Android 11+)",
          )
        }
      }
      ActionType.PINCH_ZOOM -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Pinch zoom requires PulseMacro Accessibility Service",
          )
        } else if (action.params.containsKey("point1X") || action.params.containsKey("point2X")) {
          val usePercent = action.params["coordUnit"] == "PERCENTAGE"
          val zoomIn = action.params["mode"] != "OUT"
          val zoomAmountPercent =
            (action.params["zoomAmountPercent"]?.toFloatOrNull() ?: 50f).coerceIn(5f, 100f)
          val duration = (action.params["durationMs"]?.toLongOrNull() ?: 420L).coerceIn(80L, 4000L)
          val blockUntilComplete =
            action.params["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
          val (screenW, screenH) = readDeviceScreenResolution(context)

          val toPxX: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenW else v
          }
          val toPxY: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenH else v
          }

          val p1x =
            toPxX(action.params["point1X"]?.toFloatOrNull() ?: if (usePercent) 28f else 300f)
          val p1y =
            toPxY(action.params["point1Y"]?.toFloatOrNull() ?: if (usePercent) 50f else 1100f)
          val p2x =
            toPxX(action.params["point2X"]?.toFloatOrNull() ?: if (usePercent) 72f else 780f)
          val p2y =
            toPxY(action.params["point2Y"]?.toFloatOrNull() ?: if (usePercent) 50f else 1100f)

          val ok =
            service.performPinchZoomPoints(
              point1X = p1x,
              point1Y = p1y,
              point2X = p2x,
              point2Y = p2y,
              zoomIn = zoomIn,
              zoomAmountPercent = zoomAmountPercent,
              durationMs = duration,
              blockUntilComplete = blockUntilComplete,
            )
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) {
                "${if (zoomIn) "Pinch zoom in" else "Pinch zoom out"} (${zoomAmountPercent.toInt()}%)" +
                  if (!blockUntilComplete) " [non-blocking]" else ""
              } else {
                "Pinch zoom gesture cancelled"
              },
          )
        } else {
          val cx = action.params["centerX"]?.toFloatOrNull() ?: 540f
          val cy = action.params["centerY"]?.toFloatOrNull() ?: 1100f
          val zoomIn = action.params["mode"] != "OUT"
          val spread = action.params["spreadPx"]?.toFloatOrNull() ?: 260f
          val duration = action.params["durationMs"]?.toLongOrNull() ?: 420L
          val ok = service.performPinchZoom(cx, cy, zoomIn, spread, duration)
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) "${if (zoomIn) "Pinch zoom in" else "Pinch zoom out"} at (${cx.toInt()}, ${cy.toInt()})"
              else "Pinch zoom gesture cancelled",
          )
        }
      }
      ActionType.TWO_FINGER_ROTATE -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Two-finger rotate requires PulseMacro Accessibility Service",
          )
        } else if (action.params.containsKey("point1X") || action.params.containsKey("point2X")) {
          val usePercent = action.params["coordUnit"] == "PERCENTAGE"
          val rotationDeg =
            (action.params["rotationDegrees"]?.toFloatOrNull() ?: 90f).coerceIn(-360f, 360f)
          val duration = (action.params["durationMs"]?.toLongOrNull() ?: 520L).coerceIn(120L, 4000L)
          val blockUntilComplete =
            action.params["blockUntilComplete"]?.toBooleanStrictOrNull() ?: true
          val (screenW, screenH) = readDeviceScreenResolution(context)

          val toPxX: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenW else v
          }
          val toPxY: (Float) -> Float = { v ->
            if (usePercent) (v.coerceIn(0f, 100f) / 100f) * screenH else v
          }

          val p1x =
            toPxX(action.params["point1X"]?.toFloatOrNull() ?: if (usePercent) 28f else 300f)
          val p1y =
            toPxY(action.params["point1Y"]?.toFloatOrNull() ?: if (usePercent) 50f else 1100f)
          val p2x =
            toPxX(action.params["point2X"]?.toFloatOrNull() ?: if (usePercent) 72f else 780f)
          val p2y =
            toPxY(action.params["point2Y"]?.toFloatOrNull() ?: if (usePercent) 50f else 1100f)

          val ok =
            service.performTwoFingerRotatePoints(
              point1X = p1x,
              point1Y = p1y,
              point2X = p2x,
              point2Y = p2y,
              rotationDegrees = rotationDeg,
              durationMs = duration,
              blockUntilComplete = blockUntilComplete,
            )
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) {
                "Rotated ${rotationDeg.toInt()}°" +
                  if (!blockUntilComplete) " [non-blocking]" else ""
              } else {
                "Two-finger rotate gesture cancelled"
              },
          )
        } else {
          val cx = action.params["centerX"]?.toFloatOrNull() ?: 540f
          val cy = action.params["centerY"]?.toFloatOrNull() ?: 1100f
          val clockwise = action.params["direction"] != "CCW"
          val angle = action.params["angleDeg"]?.toFloatOrNull() ?: 90f
          val radius = action.params["radiusPx"]?.toFloatOrNull() ?: 220f
          val duration = action.params["durationMs"]?.toLongOrNull() ?: 520L
          val ok = service.performTwoFingerRotate(cx, cy, clockwise, angle, radius, duration)
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) {
                "Rotated ${angle.toInt()}° ${if (clockwise) "clockwise" else "counter-clockwise"} at (${cx.toInt()}, ${cy.toInt()})"
              } else {
                "Two-finger rotate gesture cancelled"
              },
          )
        }
      }
      ActionType.CLICK_NODE_BY_TEXT -> {
        val text = action.params["targetText"].orEmpty()
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Click '$text' skipped: Enable PulseMacro Accessibility Service",
          )
        } else if (text.isBlank()) {
          ActionOutcome(executed = false, message = "Target UI text is empty")
        } else {
          val ok = withContext(Dispatchers.Main) { service.clickNodeByText(text) }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message = if (ok) "Clicked UI node '$text'" else "UI node '$text' not found on screen",
          )
        }
      }
      ActionType.INPUT_TEXT -> {
        val rawText = action.params["text"].orEmpty()
        val text = SecretVault.decryptIfEncrypted(rawText)
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Auto-type skipped: Enable PulseMacro Accessibility Service",
          )
        } else if (text.isBlank()) {
          ActionOutcome(executed = false, message = "Auto-type text is empty")
        } else {
          val isSecret =
            (action.params["isSecret"]?.toBooleanStrictOrNull() ?: false) ||
              SecretVault.isEncrypted(rawText)
          val hasSelector =
            !action.params["viewId"].isNullOrBlank() ||
              !action.params["hint"].isNullOrBlank() ||
              !action.params["contentDescription"].isNullOrBlank() ||
              (action.params["editableIndex"]?.toIntOrNull() ?: -1) >= 0
          if (hasSelector) {
            val step = ActionRecorderEngine().fromMacroActions(listOf(action)).first()
            val replayStep =
              step.copy(
                kind = RecordedStepKind.INPUT_TEXT,
                isSecret = isSecret,
              )
            val result =
              service.replayStepWithWait(
                step = replayStep,
                resolvedText = text,
                onHighlightBounds = { service.highlightTargetBounds(it) },
                isPausedCheck = { false },
              )
            ActionOutcome(
              executed = result.succeeded,
              partialWarning = !result.succeeded,
              message = result.message,
            )
          } else {
            val ok = withContext(Dispatchers.Main) { service.inputTextIntoFocusedNode(text) }
            ActionOutcome(
              executed = ok,
              partialWarning = !ok,
              message =
                if (ok) "Typed '${if (isSecret) "••••••••" else text.take(24)}'"
                else "No focused editable field found",
            )
          }
        }
      }
      ActionType.GLOBAL_BACK -> performGlobal(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
      ActionType.GLOBAL_HOME -> performGlobal(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
      ActionType.OPEN_QUICK_SETTINGS ->
        performGlobal(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "Quick Settings")
      ActionType.SCROLL -> {
        val direction = action.params["direction"].orEmpty().ifBlank { "DOWN" }.uppercase()
        val distancePct = (action.params["distancePercent"]?.toIntOrNull() ?: 55).coerceIn(15, 90)
        val durationMs = (action.params["durationMs"]?.toLongOrNull() ?: 350L).coerceIn(100L, 3000L)
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Scroll $direction requires Accessibility Service enabled",
          )
        } else {
          val ok = service.performScroll(direction, distancePct, durationMs)
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message =
              if (ok) "Scrolled $direction (${distancePct}% in ${durationMs}ms)"
              else "Scroll $direction cancelled",
          )
        }
      }
      ActionType.WAIT_DELAY -> {
        val ms = (action.params["delayMs"]?.toLongOrNull() ?: 400L).coerceIn(50L, 30_000L)
        delay(ms)
        ActionOutcome(executed = true, message = "Waited ${ms}ms")
      }
      ActionType.WAIT_FOR_ELEMENT -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Wait for Element requires Accessibility Service enabled",
          )
        } else {
          val step = ActionRecorderEngine().fromMacroActions(listOf(action)).first()
            .copy(kind = RecordedStepKind.WAIT_FOR_ELEMENT)
          val result = service.replayStepWithWait(step, null, {}, { false })
          ActionOutcome(executed = result.succeeded, partialWarning = !result.succeeded, message = result.message)
        }
      }
      ActionType.IF_EXISTS_CLICK -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "If Exists, Click requires Accessibility Service enabled",
          )
        } else {
          val step = ActionRecorderEngine().fromMacroActions(listOf(action)).first()
            .copy(kind = RecordedStepKind.IF_EXISTS_CLICK)
          val result = service.replayStepWithWait(step, null, {}, { false })
          // Optional click: treat absent element as non-fatal success.
          ActionOutcome(
            executed = true,
            partialWarning = false,
            message = if (result.succeeded) result.message else "Optional element not found — skipped",
          )
        }
      }
      ActionType.PAUSE_FOR_USER -> {
        val msg =
          action.params["pauseMessage"]?.takeIf { it.isNotBlank() }
            ?: action.params["message"]?.takeIf { it.isNotBlank() }
            ?: "Complete captcha/OTP, then tap Continue"
        val timeoutMs = (action.params["pauseTimeoutMs"]?.toLongOrNull() ?: 0L).coerceIn(0L, 600_000L)
        val onTimeout = action.params["pauseOnTimeout"].orEmpty().ifBlank { "STOP" }
        val activeRecorder = (context.applicationContext as? com.example.PulseApplication)?.actionRecorder
        if (activeRecorder != null) {
          val step =
            RecordedStep(
              id = action.id,
              kind = RecordedStepKind.PAUSE_FOR_USER,
              label = action.label,
              summary = msg,
              pauseMessage = msg,
              pauseTimeoutMs = timeoutMs,
              pauseOnTimeout = onTimeout,
            )
          val res = activeRecorder.awaitUserResumeExternal(step, context)
          ActionOutcome(executed = res.succeeded, partialWarning = !res.succeeded, message = res.message)
        } else {
          showNotification("Action required", msg)
          val waitMs = if (timeoutMs > 0L) timeoutMs else 5_000L
          delay(waitMs.coerceAtMost(30_000L))
          ActionOutcome(executed = true, message = "Paused for user: $msg")
        }
      }
      ActionType.WAIT_FOR_NETWORK -> {
        val timeoutMs = (action.params["timeoutMs"]?.toLongOrNull() ?: 15_000L).coerceIn(1_000L, 120_000L)
        waitForNetwork(timeoutMs)
      }
      ActionType.WAIT_FOR_OTP -> {
        val pkgFilter = action.params["otpPackageFilter"].orEmpty()
        val regex = action.params["otpRegex"].orEmpty().ifBlank { OtpExtractor.DEFAULT_OTP_REGEX }
        val timeoutMs = (action.params["timeoutMs"]?.toLongOrNull() ?: 45_000L).coerceIn(5_000L, 300_000L)
        val otp =
          PulseOtpNotificationListenerService.awaitOtp(
            packageOrPattern = pkgFilter,
            regexPattern = regex,
            timeoutMs = timeoutMs,
          )
        if (otp == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "OTP not received within ${timeoutMs / 1000}s",
          )
        } else {
          val masked = FieldTypeMapper.maskValue(otp, isSecret = true)
          val service = PulseAccessibilityService.instance
          if (service == null) {
            ActionOutcome(
              executed = false,
              partialWarning = true,
              message = "OTP received ($masked) but Accessibility Service is disabled",
            )
          } else {
            val step = ActionRecorderEngine().fromMacroActions(listOf(action)).first()
              .copy(kind = RecordedStepKind.INPUT_TEXT, isSecret = true)
            val typed =
              if (step.viewId.isNotBlank() || step.hint.isNotBlank() || step.contentDescription.isNotBlank() || step.editableIndex >= 0) {
                service.replayStepWithWait(step, otp, {}, { false }).succeeded
              } else {
                service.inputTextIntoFocusedNode(otp)
              }
            ActionOutcome(
              executed = typed,
              partialWarning = !typed,
              message = if (typed) "OTP received & entered ($masked)" else "OTP received ($masked) but typing failed",
            )
          }
        }
      }
      ActionType.CLEAR_APP_DATA -> {
        val pkg = action.params["clearAppDataPackage"]?.takeIf { it.isNotBlank() }
          ?: action.params["packageName"].orEmpty()
        clearAppDataWithFallback(pkg)
      }
      ActionType.AIRPLANE_MODE -> {
        val enabled = action.params["airplaneModeEnabled"]?.toBooleanStrictOrNull() ?: true
        setAirplaneModeWithFallback(enabled)
      }
      ActionType.SHOW_NOTIFICATION -> {
        val title = action.params["title"].orEmpty().ifBlank { "PulseMacro Alert" }
        val body =
          action.params["body"]?.takeIf { it.isNotBlank() }
            ?: action.params["message"]?.takeIf { it.isNotBlank() }
            ?: "Automation action completed."
        showNotification(title, body)
      }
      ActionType.HAPTIC_VIBRATE -> {
        val ms = (action.params["durationMs"]?.toLongOrNull() ?: 80L).coerceIn(20L, 1500L)
        vibrate(ms)
      }
      ActionType.LAUNCH_APP -> {
        val pkg = action.params["packageName"].orEmpty()
        launchApp(pkg)
      }
      ActionType.HTTP_WEBHOOK -> {
        val url = action.params["url"].orEmpty()
        val resp = httpGet(url)
        ActionOutcome(executed = resp.first, partialWarning = !resp.first, message = resp.second)
      }
      ActionType.HTTP_REQUEST -> {
        val method = action.params["method"].orEmpty().ifBlank { "POST" }
        val url = action.params["url"].orEmpty()
        val headers = action.params["headers"].orEmpty()
        val body = action.params["body"].orEmpty()
        val saveVar = action.params["saveToVar"].orEmpty().trim()
        val (ok, code, respBody) =
          ExtendedActionHelpers.httpRequest(httpClient, method, url, headers, body)
        val updates = if (ok && saveVar.isNotEmpty()) mapOf(saveVar to respBody) else emptyMap()
        ActionOutcome(
          executed = ok,
          partialWarning = !ok,
          message = "HTTP $method $code: ${respBody.take(140).replace("\n", " ")}",
          varUpdates = updates,
        )
      }
      ActionType.WAIT_ELEMENT_GONE -> {
        val target = action.params["waitText"]?.takeIf { it.isNotBlank() }
          ?: action.params["targetText"].orEmpty()
        val timeoutMs = (action.params["timeoutMs"]?.toLongOrNull() ?: 10_000L).coerceIn(1_000L, 120_000L)
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Wait Until Disappears requires Accessibility Service enabled",
          )
        } else {
          val gone = service.waitUntilTextGone(target, timeoutMs)
          ActionOutcome(
            executed = gone,
            partialWarning = !gone,
            message = if (gone) "'$target' disappeared" else "'$target' still visible after ${timeoutMs / 1000}s",
          )
        }
      }
      ActionType.SCROLL_UNTIL_FOUND -> {
        val target = action.params["targetText"].orEmpty()
        val dir = action.params["direction"].orEmpty().ifBlank { "DOWN" }
        val maxScrolls = (action.params["maxScrolls"]?.toIntOrNull() ?: 8).coerceIn(1, 30)
        val clickWhenFound = action.params["clickWhenFound"]?.toBooleanStrictOrNull() ?: false
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Scroll Until Found requires Accessibility Service enabled",
          )
        } else {
          val (found, msg) = service.scrollUntilTextFound(target, dir, maxScrolls, clickWhenFound)
          ActionOutcome(executed = found, partialWarning = !found, message = msg)
        }
      }
      ActionType.READ_SCREEN_TEXT -> {
        val query = action.params["query"].orEmpty()
        val saveVar = action.params["saveToVar"].orEmpty().trim().ifBlank { "screen_text" }
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Read Screen Text requires Accessibility Service enabled",
          )
        } else {
          val text = service.extractTextFromNode(query)
          ActionOutcome(
            executed = text.isNotEmpty(),
            partialWarning = text.isEmpty(),
            message = if (text.isNotEmpty()) "Read '$saveVar' (${text.length} chars)" else "No matching text found for '$query'",
            varUpdates = if (text.isNotEmpty()) mapOf(saveVar to text) else emptyMap(),
          )
        }
      }
      ActionType.SCREEN_TEXT_OCR -> {
        val saveVar = action.params["saveToVar"].orEmpty().trim().ifBlank { "visible_text" }
        val ocrMode = action.params["ocrMode"].orEmpty().ifBlank { "AUTO" }
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Screen OCR requires Accessibility Service enabled",
          )
        } else {
          val (text, sourceLabel) = ScreenOcrHelper.readScreenText(service, ocrMode)
          ActionOutcome(
            executed = text.isNotEmpty(),
            partialWarning = text.isEmpty(),
            message =
              if (text.isNotEmpty()) "Captured ${text.length} chars via $sourceLabel into '$saveVar'"
              else "No text detected on screen",
            varUpdates = mapOf(saveVar to text),
          )
        }
      }
      ActionType.SET_VARIABLE -> {
        val name = action.params["varName"].orEmpty().trim()
        val op = action.params["op"].orEmpty().ifBlank { "SET" }
        val operandA = action.params["operandA"].orEmpty()
        val operandB = action.params["operandB"].orEmpty()
        val current = action.params["currentValue"].orEmpty()
        if (name.isEmpty()) {
          ActionOutcome(executed = false, message = "Variable name is empty")
        } else {
          val result = ExtendedActionHelpers.applyVariableOperation(current, op, operandA, operandB)
          ActionOutcome(
            executed = true,
            message = "Var '$name' ($op) -> ${result.take(40)}",
            varUpdates = mapOf(name to result),
          )
        }
      }
      ActionType.SET_CLIPBOARD -> {
        val value = action.params["text"].orEmpty()
        runCatching {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
          cm.setPrimaryClip(android.content.ClipData.newPlainText("PulseDroid", value))
          ActionOutcome(executed = true, message = "Clipboard set (${value.length} chars)")
        }.getOrElse {
          ActionOutcome(executed = false, partialWarning = true, message = "Clipboard set failed: ${it.message}")
        }
      }
      ActionType.GET_CLIPBOARD -> {
        val saveVar = action.params["saveToVar"].orEmpty().trim().ifBlank { "clipboard" }
        runCatching {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
          val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
          ActionOutcome(
            executed = true,
            message = "Read clipboard (${text.length} chars) into '$saveVar'",
            varUpdates = mapOf(saveVar to text),
          )
        }.getOrElse {
          ActionOutcome(executed = false, partialWarning = true, message = "Clipboard read failed: ${it.message}")
        }
      }
      ActionType.SELECT_ALL -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(executed = false, partialWarning = true, message = "Select All requires Accessibility Service")
        } else {
          val ok = service.selectAllInFocusedNode()
          ActionOutcome(executed = ok, partialWarning = !ok, message = if (ok) "Selected all text" else "No focused text field")
        }
      }
      ActionType.CLEAR_FIELD -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(executed = false, partialWarning = true, message = "Clear Field requires Accessibility Service")
        } else {
          val ok = service.clearFocusedField()
          ActionOutcome(executed = ok, partialWarning = !ok, message = if (ok) "Cleared focused field" else "No editable field focused")
        }
      }
      ActionType.DISMISS_KEYBOARD -> {
        val service = PulseAccessibilityService.instance
        if (service == null) {
          ActionOutcome(executed = false, partialWarning = true, message = "Dismiss Keyboard requires Accessibility Service")
        } else {
          val ok = service.dismissKeyboard()
          ActionOutcome(executed = ok, partialWarning = !ok, message = if (ok) "Dismissed keyboard" else "Could not dismiss keyboard")
        }
      }
      ActionType.PRESS_KEY -> {
        val keyName = action.params["keyName"].orEmpty().ifBlank { "ENTER" }
        val service = PulseAccessibilityService.instance
        if (keyName.startsWith("MEDIA_", ignoreCase = true)) {
          ExtendedActionHelpers.dispatchMediaKey(context, keyName.removePrefix("MEDIA_"))
        } else if (service == null) {
          ActionOutcome(executed = false, partialWarning = true, message = "Press Key requires Accessibility Service")
        } else {
          val ok = service.performBackspaceOrSpecialKey(keyName)
          ActionOutcome(executed = ok, partialWarning = !ok, message = if (ok) "Pressed $keyName" else "Key $keyName not handled")
        }
      }
      ActionType.FORCE_STOP_APP -> {
        val pkg = action.params["packageName"].orEmpty()
        ExtendedActionHelpers.forceStopApp(context, pkg)
      }
      ActionType.OPEN_URL_INTENT -> {
        val uri = action.params["uri"].orEmpty()
        ExtendedActionHelpers.openUrlOrIntent(context, uri)
      }
      ActionType.GLOBAL_RECENTS -> performGlobal(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recents")
      ActionType.GLOBAL_NOTIFICATIONS ->
        performGlobal(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "Notifications")
      ActionType.GLOBAL_LOCK_SCREEN -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          performGlobal(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "Lock Screen")
        } else {
          ActionOutcome(executed = false, partialWarning = true, message = "Lock Screen requires Android 9+")
        }
      }
      ActionType.GLOBAL_SPLIT_SCREEN ->
        performGlobal(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, "Split Screen")
      ActionType.MEDIA_CONTROL -> {
        val cmd = action.params["mediaCommand"].orEmpty().ifBlank { "PLAY_PAUSE" }
        ExtendedActionHelpers.dispatchMediaKey(context, cmd)
      }
      ActionType.SET_RINGER_MODE -> {
        val mode = action.params["ringerMode"].orEmpty().ifBlank { "VIBRATE" }.uppercase()
        runCatching {
          val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
          val target =
            when (mode) {
              "NORMAL", "RING" -> AudioManager.RINGER_MODE_NORMAL
              "SILENT" -> AudioManager.RINGER_MODE_SILENT
              else -> AudioManager.RINGER_MODE_VIBRATE
            }
          am.ringerMode = target
          ActionOutcome(executed = true, message = "Ringer mode -> $mode")
        }.getOrElse {
          ActionOutcome(executed = false, partialWarning = true, message = "Ringer mode needs Do Not Disturb access")
        }
      }
      ActionType.KEEP_SCREEN_ON -> {
        if (!Settings.System.canWrite(context)) {
          ActionOutcome(executed = false, partialWarning = true, message = "Screen Timeout requires Modify System Settings")
        } else {
          val ms = (action.params["timeoutMs"]?.toIntOrNull() ?: 60_000).coerceIn(15_000, 1_800_000)
          runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
            ActionOutcome(executed = true, message = "Screen timeout -> ${ms / 1000}s")
          }.getOrElse {
            ActionOutcome(executed = false, partialWarning = true, message = "Screen timeout failed: ${it.message}")
          }
        }
      }
      ActionType.DEVICE_TOGGLE -> {
        val toggle = action.params["toggleType"].orEmpty().ifBlank { "WIFI" }
        val enabled = action.params["enabled"]?.toBooleanStrictOrNull() ?: true
        ExtendedActionHelpers.toggleDeviceSetting(context, toggle, enabled)
      }
      ActionType.FILE_OPERATION -> {
        val mode = action.params["fileMode"].orEmpty().ifBlank { "WRITE" }
        val fileName = action.params["fileName"].orEmpty()
        val content = action.params["content"].orEmpty()
        val saveVar = action.params["saveToVar"].orEmpty().trim()
        val (ok, msgOrContent) = ExtendedActionHelpers.performFileOperation(context, mode, fileName, content)
        val updates =
          if (ok && mode.equals("READ", ignoreCase = true) && saveVar.isNotEmpty()) {
            mapOf(saveVar to msgOrContent)
          } else emptyMap()
        ActionOutcome(
          executed = ok,
          partialWarning = !ok,
          message = if (ok && mode.equals("READ", ignoreCase = true)) "Read ${msgOrContent.length} chars from $fileName" else msgOrContent,
          varUpdates = updates,
        )
      }
      ActionType.SHARE_OR_SEND -> {
        val mode = action.params["shareMode"].orEmpty().ifBlank { "SHARE" }
        val target = action.params["target"].orEmpty()
        val subject = action.params["subject"].orEmpty()
        val body = action.params["body"].orEmpty()
        ExtendedActionHelpers.launchShareOrSend(context, mode, target, subject, body)
      }
      ActionType.IF_CONDITION,
      ActionType.LOOP_REPEAT,
      ActionType.RUN_MACRO,
      ActionType.STOP_MACRO,
      ActionType.READ_AND_FILL_MY_DATA ->
        ActionOutcome(executed = true, message = "Flow control (${action.type.title}) handled by engine")
      ActionType.RUN_CUSTOM_SCRIPT -> {
        val code = action.params["code"].orEmpty()
        if (code.isBlank()) {
          ActionOutcome(executed = false, message = "Script action has empty code")
        } else {
          val result = scriptRunner(code)
          ActionOutcome(
            executed = result.success,
            partialWarning = !result.success,
            message =
              if (result.success) {
                "Script executed (${result.durationMs}ms, ${result.logs.size} log lines)"
              } else {
                "Script error line ${result.errorLine}: ${result.errorMessage}"
              },
          )
        }
      }
    }
  }

  fun setBrightness(percent: Int): ActionOutcome {
    if (!Settings.System.canWrite(context)) {
      return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Brightness ($percent%) requires Modify System Settings permission",
      )
    }
    return runCatching {
        Settings.System.putInt(
          context.contentResolver,
          Settings.System.SCREEN_BRIGHTNESS_MODE,
          Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        val value = ((percent.coerceIn(1, 100) / 100f) * 255f).toInt().coerceIn(5, 255)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        ActionOutcome(executed = true, message = "Brightness -> $percent% ($value/255)")
      }
      .getOrElse {
        ActionOutcome(executed = false, partialWarning = true, message = "Brightness error: ${it.message}")
      }
  }

  fun setAutoRotate(enabled: Boolean): ActionOutcome {
    if (!Settings.System.canWrite(context)) {
      return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Auto-Rotate requires Modify System Settings permission",
      )
    }
    return runCatching {
        Settings.System.putInt(
          context.contentResolver,
          Settings.System.ACCELEROMETER_ROTATION,
          if (enabled) 1 else 0,
        )
        ActionOutcome(executed = true, message = "Auto-Rotate -> ${if (enabled) "ON" else "OFF"}")
      }
      .getOrElse {
        ActionOutcome(executed = false, partialWarning = true, message = "Auto-Rotate error: ${it.message}")
      }
  }

  fun setDndMode(enabled: Boolean): ActionOutcome {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (!nm.isNotificationPolicyAccessGranted) {
      return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Do Not Disturb requires Notification Policy Access",
      )
    }
    return runCatching {
        nm.setInterruptionFilter(
          if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
          else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        ActionOutcome(executed = true, message = "Do Not Disturb -> ${if (enabled) "ON" else "OFF"}")
      }
      .getOrElse {
        ActionOutcome(executed = false, partialWarning = true, message = "DND error: ${it.message}")
      }
  }

  fun setVolume(streamName: String, percent: Int): ActionOutcome {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val stream =
      when (streamName.uppercase()) {
        "RING" -> AudioManager.STREAM_RING
        "ALARM" -> AudioManager.STREAM_ALARM
        "NOTIFICATION" -> AudioManager.STREAM_NOTIFICATION
        else -> AudioManager.STREAM_MUSIC
      }
    return runCatching {
        val max = am.getStreamMaxVolume(stream)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt().coerceIn(0, max)
        am.setStreamVolume(stream, target, 0)
        ActionOutcome(executed = true, message = "$streamName volume -> $percent% ($target/$max)")
      }
      .getOrElse {
        ActionOutcome(executed = false, partialWarning = true, message = "Volume error: ${it.message}")
      }
  }

  fun setFlashlight(mode: String): ActionOutcome {
    val cam = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    return runCatching {
        val cameraId =
          cam.cameraIdList.firstOrNull { id ->
            cam.getCameraCharacteristics(id)
              .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          }
            ?: return ActionOutcome(
              executed = false,
              partialWarning = true,
              message = "No hardware camera flash unit available",
            )
        val next =
          when (mode.uppercase()) {
            "ON" -> true
            "OFF" -> false
            else -> !torchOn
          }
        cam.setTorchMode(cameraId, next)
        torchOn = next
        ActionOutcome(executed = true, message = "Flashlight -> ${if (next) "ON" else "OFF"}")
      }
      .getOrElse {
        ActionOutcome(
          executed = false,
          partialWarning = true,
          message = "Flashlight unavailable: ${it.message}",
        )
      }
  }

  suspend fun performTap(x: Float, y: Float, durationMs: Long): ActionOutcome {
    val service = PulseAccessibilityService.instance
      ?: return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Tap (${x.toInt()}, ${y.toInt()}) requires Accessibility Service enabled",
      )
    val ok = service.performTap(x, y, durationMs)
    return ActionOutcome(
      executed = ok,
      partialWarning = !ok,
      message =
        if (ok) "Tapped (${x.toInt()}, ${y.toInt()}) for ${durationMs}ms"
        else "Gesture cancelled at (${x.toInt()}, ${y.toInt()})",
    )
  }

  suspend fun performSwipe(
    sx: Float,
    sy: Float,
    ex: Float,
    ey: Float,
    durationMs: Long,
  ): ActionOutcome {
    val service = PulseAccessibilityService.instance
      ?: return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Swipe (${sx.toInt()},${sy.toInt()})->(${ex.toInt()},${ey.toInt()}) requires Accessibility Service",
      )
    val ok = service.performSwipe(sx, sy, ex, ey, durationMs)
    return ActionOutcome(
      executed = ok,
      partialWarning = !ok,
      message =
        if (ok) "Swiped (${sx.toInt()},${sy.toInt()}) -> (${ex.toInt()},${ey.toInt()}) in ${durationMs}ms"
        else "Swipe gesture cancelled",
    )
  }

  fun performGlobal(globalAction: Int, label: String): ActionOutcome {
    val service = PulseAccessibilityService.instance
      ?: return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Global '$label' requires Accessibility Service enabled",
      )
    val ok = service.performGlobalAction(globalAction)
    return ActionOutcome(
      executed = ok,
      partialWarning = !ok,
      message = if (ok) "Global action: $label" else "Failed global action: $label",
    )
  }

  fun showNotification(title: String, body: String): ActionOutcome {
    ensureNotificationChannels()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Notification skipped: Grant Post Notifications permission",
      )
    }
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pi =
      PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val notification =
      NotificationCompat.Builder(context, CHANNEL_ALERTS)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    nm.notify((System.currentTimeMillis() % 100_000).toInt() + 100, notification)
    return ActionOutcome(executed = true, message = "Notification posted: $title")
  }

  fun vibrate(durationMs: Long): ActionOutcome {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
          vm.defaultVibrator.vibrate(
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
          )
        } else {
          @Suppress("DEPRECATION")
          val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
              VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
          } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
          }
        }
        ActionOutcome(executed = true, message = "Vibrated ${durationMs}ms")
      }
      .getOrElse {
        ActionOutcome(executed = false, partialWarning = true, message = "Vibrate failed: ${it.message}")
      }
  }

  fun launchApp(packageName: String): ActionOutcome {
    if (packageName.isBlank()) {
      return ActionOutcome(executed = false, message = "Package name is empty")
    }
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
      ?: return ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "App '$packageName' not installed or has no launchable activity",
      )
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(launchIntent)
    return ActionOutcome(executed = true, message = "Launched $packageName")
  }

  suspend fun httpGet(url: String): Pair<Boolean, String> =
    withContext(Dispatchers.IO) {
      if (!url.startsWith("http://") && !url.startsWith("https://")) {
        return@withContext false to "Invalid URL (must start with http:// or https://)"
      }
      runCatching {
          val request = Request.Builder().url(url).get().build()
          httpClient.newCall(request).execute().use { response ->
            val snippet = response.body?.string()?.take(180)?.replace("\n", " ") ?: ""
            response.isSuccessful to "HTTP ${response.code}: $snippet"
          }
        }
        .getOrElse { false to "HTTP failed: ${it.message}" }
    }

  suspend fun readClipboardText(): String =
    withContext(Dispatchers.Main) {
      runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
      }.getOrDefault("")
    }

  fun isNetworkConnected(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
  }

  suspend fun waitForNetwork(timeoutMs: Long): ActionOutcome {
    val safeTimeout = timeoutMs.coerceIn(1_000L, 120_000L)
    val deadline = System.currentTimeMillis() + safeTimeout
    while (System.currentTimeMillis() < deadline) {
      if (isNetworkConnected()) {
        return ActionOutcome(executed = true, message = "Network connected")
      }
      delay(350L)
    }
    return ActionOutcome(
      executed = false,
      partialWarning = true,
      message = "No network connection within ${safeTimeout / 1000}s",
    )
  }

  fun isAirplaneModeOn(): Boolean =
    runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
      }
      .getOrDefault(false)

  suspend fun clearAppDataWithFallback(packageName: String): ActionOutcome {
    val pkg = packageName.trim()
    if (!ShizukuBridge.isValidPackageName(pkg)) {
      return ActionOutcome(
        executed = false,
        message = "Invalid package name '$pkg' for Clear App Data",
      )
    }
    // 1) Try Shizuku backend first
    if (ShizukuBridge.getStatus(context) == ShizukuStatus.READY) {
      val res = ShizukuBridge.clearAppData(pkg)
      if (res.succeeded && !res.output.contains("Failed", ignoreCase = true)) {
        return ActionOutcome(
          executed = true,
          message = "Cleared app data for $pkg (Shizuku)",
        )
      }
    }
    // 2) Fallback to Accessibility UI automation
    val a11y = PulseAccessibilityService.instance
    if (a11y != null) {
      val ok = a11y.clearAppDataViaAccessibility(pkg)
      return if (ok.first) {
        ActionOutcome(executed = true, message = "Cleared app data for $pkg (Accessibility)")
      } else {
        ActionOutcome(executed = false, partialWarning = true, message = ok.second)
      }
    }
    // 3) Neither backend available
    return ActionOutcome(
      executed = false,
      partialWarning = true,
      message = "Cannot clear app data: Shizuku not authorized and Accessibility Service is disabled",
    )
  }

  suspend fun setAirplaneModeWithFallback(enabled: Boolean): ActionOutcome {
    val desiredLabel = if (enabled) "ON" else "OFF"
    if (isAirplaneModeOn() == enabled) {
      return ActionOutcome(executed = true, message = "Airplane mode already $desiredLabel")
    }
    // 1) Try Shizuku cmd connectivity airplane-mode enable|disable
    if (ShizukuBridge.getStatus(context) == ShizukuStatus.READY) {
      val res = ShizukuBridge.setAirplaneMode(enabled)
      if (res.succeeded) {
        delay(500L)
        if (isAirplaneModeOn() == enabled) {
          return ActionOutcome(
            executed = true,
            message = "Airplane mode -> $desiredLabel (Shizuku)",
          )
        }
      }
    }
    // 2) Fallback: Quick Settings tile click via Accessibility
    val a11y = PulseAccessibilityService.instance
    if (a11y != null) {
      val (clicked, reason) = a11y.toggleAirplaneModeViaQuickSettings(enabled)
      if (clicked) {
        delay(700L)
        val verified = isAirplaneModeOn() == enabled
        return if (verified) {
          ActionOutcome(executed = true, message = "Airplane mode -> $desiredLabel (Quick Settings)")
        } else {
          ActionOutcome(
            executed = false,
            partialWarning = true,
            message = "Clicked Airplane mode tile but state did not change to $desiredLabel",
          )
        }
      }
      return ActionOutcome(executed = false, partialWarning = true, message = reason)
    }
    return ActionOutcome(
      executed = false,
      partialWarning = true,
      message = "Cannot toggle Airplane mode: Shizuku not authorized and Accessibility Service is disabled",
    )
  }

  companion object {
    const val CHANNEL_ENGINE = "pulsemacro_engine"
    const val CHANNEL_ALERTS = "pulsemacro_alerts"
  }
}
