package com.example.engine

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single global execution lock preventing manual runs, repeat runs, and scheduled runs from
 * overlapping. Also manages the persistent active-run notification with a Stop action.
 */
object GlobalRunLock {
  const val ACTIVE_RUN_NOTIFICATION_ID = 4088
  const val PAUSE_ALERT_NOTIFICATION_ID = 4089
  const val SCHEDULE_ALERT_NOTIFICATION_ID = 4090
  const val ACTION_STOP_ACTIVE_RUN = "com.example.action.STOP_ACTIVE_RUN"

  private val lockMonitor = Any()
  @Volatile private var ownerId: String? = null
  @Volatile private var stopHandler: (() -> Unit)? = null

  private val _isLocked = MutableStateFlow(false)
  val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

  private val _activeLabel = MutableStateFlow<String?>(null)
  val activeLabel: StateFlow<String?> = _activeLabel.asStateFlow()

  fun tryAcquire(owner: String, label: String, onStop: () -> Unit): Boolean {
    synchronized(lockMonitor) {
      if (ownerId != null && ownerId != owner) return false
      ownerId = owner
      stopHandler = onStop
      _isLocked.value = true
      _activeLabel.value = label
      return true
    }
  }

  fun updateLabel(owner: String, label: String) {
    synchronized(lockMonitor) {
      if (ownerId == owner) {
        _activeLabel.value = label
      }
    }
  }

  fun release(owner: String) {
    synchronized(lockMonitor) {
      if (ownerId == owner) {
        ownerId = null
        stopHandler = null
        _isLocked.value = false
        _activeLabel.value = null
      }
    }
  }

  fun currentLabel(): String? = _activeLabel.value

  fun requestStopActiveRun() {
    val handler = synchronized(lockMonitor) { stopHandler }
    handler?.invoke()
  }

  private fun canPostNotifications(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun showActiveRunNotification(context: Context, title: String, contentText: String) {
    if (!canPostNotifications(context)) return
    val openIntent =
      PendingIntent.getActivity(
        context,
        ACTIVE_RUN_NOTIFICATION_ID,
        Intent(context, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val stopIntent =
      PendingIntent.getBroadcast(
        context,
        ACTIVE_RUN_NOTIFICATION_ID + 1,
        Intent(context, StopRunReceiver::class.java).apply { action = ACTION_STOP_ACTIVE_RUN },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, SystemActionExecutor.CHANNEL_ENGINE)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentText(contentText)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(openIntent)
        .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
        .build()
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(ACTIVE_RUN_NOTIFICATION_ID, notification)
  }

  fun cancelActiveRunNotification(context: Context) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.cancel(ACTIVE_RUN_NOTIFICATION_ID)
  }

  fun postAlertNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
  ) {
    if (!canPostNotifications(context)) return
    val openIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        Intent(context, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, SystemActionExecutor.CHANNEL_ALERTS)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setAutoCancel(true)
        .setContentIntent(openIntent)
        .build()
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(notificationId, notification)
  }

  fun cancelNotification(context: Context, notificationId: Int) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.cancel(notificationId)
  }
}
