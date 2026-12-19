package com.example.engine

import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.PulseApplication
import com.example.R
import com.example.domain.model.TriggerType
import com.example.ui.components.formatScheduleTime12h
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PulseAutomationService : Service(), SensorEventListener {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var intervalTickerJob: Job? = null
  private var lastShakeMs = 0L
  private var shakeThreshold = 14.5f
  private var shakeRegistered = false
  @Volatile private var activeClockTargets: Set<Triple<Int, Int, Int>> = emptySet()
  @Volatile private var hasLegacyIntervalTriggers: Boolean = false

  private val systemReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        val engine = (applicationContext as PulseApplication).automationEngine
        when (intent.action) {
          Intent.ACTION_BATTERY_CHANGED -> {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) {
              val pct = (level * 100) / scale
              engine.dispatchTrigger(
                TriggerType.BATTERY_LEVEL,
                mapOf("level" to pct.toString()),
                "Battery Level: $pct%",
              )
            }
          }
          Intent.ACTION_POWER_CONNECTED -> {
            engine.dispatchTrigger(
              TriggerType.CHARGING_STATE,
              mapOf("charging" to "true"),
              "Charger Connected",
            )
          }
          Intent.ACTION_POWER_DISCONNECTED -> {
            engine.dispatchTrigger(
              TriggerType.CHARGING_STATE,
              mapOf("charging" to "false"),
              "Charger Disconnected",
            )
          }
          Intent.ACTION_SCREEN_ON -> {
            engine.dispatchTrigger(
              TriggerType.SCREEN_STATE,
              mapOf("state" to "ON"),
              "Screen Turns On",
            )
          }
          Intent.ACTION_SCREEN_OFF -> {
            engine.dispatchTrigger(
              TriggerType.SCREEN_STATE,
              mapOf("state" to "OFF"),
              "Screen Turns Off",
            )
          }
          Intent.ACTION_HEADSET_PLUG -> {
            val state = intent.getIntExtra("state", 0) == 1
            engine.dispatchTrigger(
              TriggerType.HEADSET_PLUG,
              mapOf("plugged" to state.toString()),
              if (state) "Headset Plugged In" else "Headset Unplugged",
            )
          }
        }
      }
    }

  private val wifiCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        val engine = (applicationContext as PulseApplication).automationEngine
        engine.dispatchTrigger(
          TriggerType.WIFI_STATE,
          mapOf("connected" to "true"),
          "Wi-Fi Connected",
        )
      }

      override fun onLost(network: Network) {
        val engine = (applicationContext as PulseApplication).automationEngine
        engine.dispatchTrigger(
          TriggerType.WIFI_STATE,
          mapOf("connected" to "false"),
          "Wi-Fi Disconnected",
        )
      }
    }

  override fun onCreate() {
    super.onCreate()
    val app = applicationContext as PulseApplication
    app.automationEngine.executor.ensureNotificationChannels()
    startForegroundWithNotification(activeCount = 0)
    _isRunning.value = true

    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_HEADSET_PLUG)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(systemReceiver, filter, RECEIVER_NOT_EXPORTED)
    } else {
      @Suppress("UnspecifiedRegisterReceiverFlag")
      registerReceiver(systemReceiver, filter)
    }

    runCatching {
      val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val req =
        NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
      cm.registerNetworkCallback(req, wifiCallback)
    }

    serviceScope.launch {
      app.preferencesRepository.preferences.collectLatest { prefs ->
        shakeThreshold = prefs.shakeSensitivity
      }
    }

    serviceScope.launch {
      app.macroRepository.macros.collectLatest { macros ->
        val enabled = macros.filter { it.isEnabled }
        updateNotification(enabled.size)
        val needsShake = enabled.any { m -> m.triggers.any { it.type == TriggerType.SHAKE_DEVICE } }
        updateShakeListener(needsShake)

        val clockTargets = mutableSetOf<Triple<Int, Int, Int>>()
        var legacyIntervals = false
        enabled.forEach { macro ->
          macro.triggers.forEach { trigger ->
            if (trigger.isEnabled && trigger.type == TriggerType.TIME_INTERVAL) {
              val h = trigger.params["hour"]?.toIntOrNull()
              val m = trigger.params["minute"]?.toIntOrNull()
              val s = trigger.params["second"]?.toIntOrNull()
              if (trigger.params["scheduleMode"] == "CLOCK" || (h != null && m != null)) {
                clockTargets +=
                  Triple(
                    (h ?: 0).coerceIn(0, 23),
                    (m ?: 0).coerceIn(0, 59),
                    (s ?: 0).coerceIn(0, 59),
                  )
              } else {
                legacyIntervals = true
              }
            }
          }
        }
        activeClockTargets = clockTargets
        hasLegacyIntervalTriggers = legacyIntervals
      }
    }

    intervalTickerJob =
      serviceScope.launch {
        var elapsedMinutes = 0
        var lastMinuteChecked = Calendar.getInstance().get(Calendar.MINUTE)
        var lastClockDispatchKey = ""
        while (true) {
          val nowMs = System.currentTimeMillis()
          val waitMs = (1000L - (nowMs % 1000L)).coerceIn(200L, 1000L)
          delay(waitMs)
          val cal = Calendar.getInstance()
          val hour = cal.get(Calendar.HOUR_OF_DAY)
          val minute = cal.get(Calendar.MINUTE)
          val second = cal.get(Calendar.SECOND)
          val key = "$hour:$minute:$second"
          if (
            key != lastClockDispatchKey &&
              activeClockTargets.contains(Triple(hour, minute, second))
          ) {
            lastClockDispatchKey = key
            if (app.accountRepository.hasCachedProAccess(nowMs)) {
              val formatted = formatScheduleTime12h(hour, minute, second)
              app.automationEngine.dispatchTrigger(
                TriggerType.TIME_INTERVAL,
                mapOf(
                  "scheduleMode" to "CLOCK",
                  "hour" to hour.toString(),
                  "minute" to minute.toString(),
                  "second" to second.toString(),
                ),
                "Clock Schedule ($formatted)",
              )
            }
          }
          if (minute != lastMinuteChecked) {
            lastMinuteChecked = minute
            elapsedMinutes += 1
            if (hasLegacyIntervalTriggers && app.accountRepository.hasCachedProAccess(nowMs)) {
              app.automationEngine.dispatchTrigger(
                TriggerType.TIME_INTERVAL,
                mapOf("elapsedMinutes" to elapsedMinutes.toString()),
                "Periodic Interval (${elapsedMinutes}m tick)",
              )
            }
          }
        }
      }

    schedulePeriodicBackupWorker(this)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  override fun onDestroy() {
    super.onDestroy()
    _isRunning.value = false
    intervalTickerJob?.cancel()
    serviceScope.cancel()
    runCatching { unregisterReceiver(systemReceiver) }
    runCatching {
      val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      cm.unregisterNetworkCallback(wifiCallback)
    }
    updateShakeListener(false)
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onSensorChanged(event: SensorEvent?) {
    if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
    val x = event.values[0]
    val y = event.values[1]
    val z = event.values[2]
    val gForce = sqrt(x * x + y * y + z * z)
    if (gForce > shakeThreshold) {
      val now = System.currentTimeMillis()
      if (now - lastShakeMs > 2000L) {
        lastShakeMs = now
        (applicationContext as PulseApplication).automationEngine.dispatchTrigger(
          TriggerType.SHAKE_DEVICE,
          summary = "Shake Gesture (${String.format("%.1f", gForce)} m/s²)",
        )
      }
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

  private fun updateShakeListener(enable: Boolean) {
    val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
    if (enable && !shakeRegistered) {
      val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
      if (accel != null) {
        sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL)
        shakeRegistered = true
      }
    } else if (!enable && shakeRegistered) {
      sm.unregisterListener(this)
      shakeRegistered = false
    }
  }

  private fun buildNotification(activeCount: Int) =
    NotificationCompat.Builder(this, SystemActionExecutor.CHANNEL_ENGINE)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("PulseDroid Engine Active")
      .setContentText("Monitoring $activeCount armed automation macro(s)")
      .setOngoing(true)
      .setContentIntent(
        PendingIntent.getActivity(
          this,
          0,
          Intent(this, MainActivity::class.java),
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      )
      .build()

  private fun startForegroundWithNotification(activeCount: Int) {
    val notification = buildNotification(activeCount)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun updateNotification(activeCount: Int) {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    nm.notify(NOTIFICATION_ID, buildNotification(activeCount))
  }

  companion object {
    const val NOTIFICATION_ID = 4041
    const val ACTION_START = "com.example.action.START_ENGINE"
    const val ACTION_STOP = "com.example.action.STOP_ENGINE"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      val intent = Intent(context, PulseAutomationService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent = Intent(context, PulseAutomationService::class.java).apply { action = ACTION_STOP }
      context.stopService(intent)
    }

    fun schedulePeriodicBackupWorker(context: Context) {
      val req = PeriodicWorkRequestBuilder<MacroTickWorker>(15, TimeUnit.MINUTES).build()
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
          "pulsemacro_periodic_tick",
          ExistingPeriodicWorkPolicy.KEEP,
          req,
        )
    }
  }
}

class MacroTickWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
  override suspend fun doWork(): Result {
    val app = applicationContext as? PulseApplication ?: return Result.success()
    app.automationEngine.dispatchTrigger(
      TriggerType.TIME_INTERVAL,
      mapOf("elapsedMinutes" to "15"),
      "WorkManager 15m Background Tick",
    )
    return Result.success()
  }
}

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
        intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
    ) {
      PulseAutomationService.schedulePeriodicBackupWorker(context)
      runCatching { PulseAutomationService.start(context) }
      val app = context.applicationContext as? PulseApplication ?: return
      val pending = goAsync()
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
          val state = app.workspaceToolsRepository.stateFlow.first()
          ScheduleAlarmScheduler.rescheduleAll(app, state.schedules)
        } finally {
          pending.finish()
        }
      }
    }
  }
}
