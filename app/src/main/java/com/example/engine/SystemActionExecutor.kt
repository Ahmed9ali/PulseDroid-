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
        val x = action.params["x"]?.toFloatOrNull() ?: 540f
        val y = action.params["y"]?.toFloatOrNull() ?: 1100f
        val duration = action.params["durationMs"]?.toLongOrNull() ?: 60L
        performTap(x, y, duration)
      }
      ActionType.LONG_PRESS -> {
        val x = action.params["x"]?.toFloatOrNull() ?: 540f
        val y = action.params["y"]?.toFloatOrNull() ?: 1100f
        val duration = (action.params["durationMs"]?.toLongOrNull() ?: 750L).coerceAtLeast(450L)
        performTap(x, y, duration)
      }
      ActionType.SCREEN_SWIPE -> {
        val sx = action.params["startX"]?.toFloatOrNull() ?: 540f
        val sy = action.params["startY"]?.toFloatOrNull() ?: 1600f
        val ex = action.params["endX"]?.toFloatOrNull() ?: 540f
        val ey = action.params["endY"]?.toFloatOrNull() ?: 600f
        val duration = action.params["durationMs"]?.toLongOrNull() ?: 320L
        performSwipe(sx, sy, ex, ey, duration)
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
        val text = action.params["text"].orEmpty()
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
          val ok = withContext(Dispatchers.Main) { service.inputTextIntoFocusedNode(text) }
          ActionOutcome(
            executed = ok,
            partialWarning = !ok,
            message = if (ok) "Typed '${text.take(24)}'" else "No focused editable field found",
          )
        }
      }
      ActionType.GLOBAL_BACK -> performGlobal(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
      ActionType.GLOBAL_HOME -> performGlobal(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
      ActionType.OPEN_QUICK_SETTINGS ->
        performGlobal(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "Quick Settings")
      ActionType.WAIT_DELAY -> {
        val ms = (action.params["delayMs"]?.toLongOrNull() ?: 400L).coerceIn(50L, 30_000L)
        delay(ms)
        ActionOutcome(executed = true, message = "Waited ${ms}ms")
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

  companion object {
    const val CHANNEL_ENGINE = "pulsemacro_engine"
    const val CHANNEL_ALERTS = "pulsemacro_alerts"
  }
}
