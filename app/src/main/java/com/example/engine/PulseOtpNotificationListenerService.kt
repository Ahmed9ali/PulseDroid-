package com.example.engine

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

data class OtpNotificationEvent(
  val packageName: String,
  val text: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-JVM OTP extraction helper. Never logs extracted OTP values.
 */
object OtpExtractor {
  const val DEFAULT_OTP_REGEX = """(?<!\d)\d{4,8}(?!\d)"""

  fun extractOtp(text: String, regexPattern: String = DEFAULT_OTP_REGEX): String? {
    val cleanPattern = regexPattern.trim().ifBlank { DEFAULT_OTP_REGEX }
    val regex = runCatching { Regex(cleanPattern) }.getOrNull() ?: Regex(DEFAULT_OTP_REGEX)
    val match = regex.find(text) ?: return null
    return if (match.groupValues.size > 1 && match.groupValues[1].isNotBlank()) {
      match.groupValues[1]
    } else {
      match.value
    }
  }
}

class PulseOtpNotificationListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    _isConnected.value = true
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    _isConnected.value = false
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn == null) return
    val pkg = sbn.packageName.orEmpty()
    if (pkg == packageName) return
    val extras = sbn.notification?.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
    val combined = listOf(title, bigText.ifBlank { body }).filter { it.isNotBlank() }.joinToString(" ")
    if (combined.isBlank()) return
    _incomingNotifications.tryEmit(
      OtpNotificationEvent(
        packageName = pkg,
        text = combined,
        timestampMs = System.currentTimeMillis(),
      )
    )
  }

  companion object {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _incomingNotifications =
      MutableSharedFlow<OtpNotificationEvent>(replay = 0, extraBufferCapacity = 32)
    val incomingNotifications: SharedFlow<OtpNotificationEvent> =
      _incomingNotifications.asSharedFlow()

    fun isEnabledInSettings(context: Context): Boolean {
      val flat =
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
          ?: return false
      val target = ComponentName(context, PulseOtpNotificationListenerService::class.java)
      return flat.split(':').any { ComponentName.unflattenFromString(it) == target }
    }

    fun openSettings(context: Context) {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
      }
    }

    /**
     * Waits for an OTP notification matching [packageOrPattern] and extracts digits via [regexPattern].
     * Returns null on timeout. Callers must NEVER log the returned value unmasked.
     */
    suspend fun awaitOtp(
      packageOrPattern: String,
      regexPattern: String = OtpExtractor.DEFAULT_OTP_REGEX,
      timeoutMs: Long = 60_000L,
    ): String? {
      val filter = packageOrPattern.trim()
      val safeTimeout = timeoutMs.coerceIn(5_000L, 300_000L)
      val startedAt = System.currentTimeMillis()
      return withTimeoutOrNull(safeTimeout) {
        incomingNotifications
          .firstOrNull { event ->
            if (event.timestampMs < startedAt - 500L) return@firstOrNull false
            val matchesSource =
              filter.isBlank() ||
                event.packageName.equals(filter, ignoreCase = true) ||
                event.packageName.contains(filter, ignoreCase = true) ||
                event.text.contains(filter, ignoreCase = true)
            if (!matchesSource) return@firstOrNull false
            OtpExtractor.extractOtp(event.text, regexPattern) != null
          }
          ?.let { matchedEvent ->
            OtpExtractor.extractOtp(matchedEvent.text, regexPattern)
          }
      }
    }
  }
}
