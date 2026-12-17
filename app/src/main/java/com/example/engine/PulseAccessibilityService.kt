package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.PulseApplication
import com.example.domain.model.TriggerType
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine

class PulseAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    _isConnected.value = true
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val pkg = event.packageName?.toString()
    if (!pkg.isNullOrBlank()) {
      _currentForegroundPackage.value = pkg
    }
    val app = applicationContext as? PulseApplication ?: return
    if (app.actionRecorder.isRecording.value && pkg != packageName) {
      captureAccessibilityRecording(event, pkg, app.actionRecorder)
    }
    when (event.eventType) {
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        if (!pkg.isNullOrBlank() && pkg != packageName) {
          app.automationEngine.dispatchTrigger(
            type = TriggerType.APP_LAUNCHED,
            payload = mapOf("packageName" to pkg),
            summary = "App Launched: $pkg",
          )
        }
      }
      AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> {
        val text = event.text.joinToString(" ")
        if (text.isNotBlank()) {
          app.automationEngine.dispatchTrigger(
            type = TriggerType.NOTIFICATION_RECEIVED,
            payload = mapOf("packageName" to (pkg ?: ""), "text" to text),
            summary = "Notification: ${text.take(40)}",
          )
        }
      }
    }
  }

  private fun captureAccessibilityRecording(
    event: AccessibilityEvent,
    pkg: String?,
    recorder: ActionRecorderEngine,
  ) {
    when (event.eventType) {
      AccessibilityEvent.TYPE_VIEW_CLICKED -> {
        val bounds = android.graphics.Rect()
        event.source?.getBoundsInScreen(bounds)
        val nodeText =
          event.text.joinToString(" ").ifBlank {
            event.contentDescription?.toString().orEmpty()
          }
        if (nodeText.isNotBlank()) {
          recorder.recordStep(
            kind = RecordedStepKind.CLICK_TEXT,
            label = "Click '${nodeText.take(22)}'",
            summary = "External UI click (${pkg.orEmpty()})",
            params = mapOf("targetText" to nodeText),
          )
        } else if (!bounds.isEmpty) {
          val cx = bounds.centerX()
          val cy = bounds.centerY()
          recorder.recordStep(
            kind = RecordedStepKind.TAP,
            label = "Tap ($cx, $cy)",
            summary = "Captured in ${pkg.orEmpty()}",
            params = mapOf("x" to cx.toString(), "y" to cy.toString(), "durationMs" to "60"),
          )
        }
      }
      AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
        val bounds = android.graphics.Rect()
        event.source?.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) {
          val cx = bounds.centerX()
          val cy = bounds.centerY()
          recorder.recordStep(
            kind = RecordedStepKind.LONG_PRESS,
            label = "Long Press ($cx, $cy)",
            summary = "Captured in ${pkg.orEmpty()}",
            params = mapOf("x" to cx.toString(), "y" to cy.toString(), "durationMs" to "750"),
          )
        }
      }
      AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
        val typed = event.text.joinToString("")
        if (typed.isNotBlank()) {
          recorder.recordStep(
            kind = RecordedStepKind.INPUT_TEXT,
            label = "Type '${typed.take(20)}'",
            summary = "Auto-type in ${pkg.orEmpty()}",
            params = mapOf("text" to typed),
          )
        }
      }
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        if (!pkg.isNullOrBlank() && !pkg.contains("systemui")) {
          recorder.recordStep(
            kind = RecordedStepKind.APP_SWITCH,
            label = "Open ${pkg.substringAfterLast('.')}",
            summary = "Package: $pkg",
            params = mapOf("packageName" to pkg),
          )
        }
      }
    }
  }

  override fun onInterrupt() {
    // No-op
  }

  override fun onDestroy() {
    super.onDestroy()
    if (instance === this) {
      instance = null
    }
    _isConnected.value = false
  }

  suspend fun performTap(x: Float, y: Float, durationMs: Long = 60L): Boolean {
    val safeX = x.coerceAtLeast(1f)
    val safeY = y.coerceAtLeast(1f)
    val safeDuration = durationMs.coerceIn(20L, 4000L)
    val path = Path().apply { moveTo(safeX, safeY) }
    val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    return dispatchGestureAsync(gesture)
  }

  suspend fun performSwipe(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    durationMs: Long = 300L,
  ): Boolean {
    val path =
      Path().apply {
        moveTo(startX.coerceAtLeast(1f), startY.coerceAtLeast(1f))
        lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
      }
    val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(40L, 4000L))
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    return dispatchGestureAsync(gesture)
  }

  fun clickNodeByText(targetText: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val matches = root.findAccessibilityNodeInfosByText(targetText)
    for (node in matches) {
      var current: AccessibilityNodeInfo? = node
      while (current != null) {
        if (current.isClickable) {
          return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        current = current.parent
      }
    }
    return false
  }

  fun inputTextIntoFocusedNode(text: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused =
      root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: findEditableNode(root)
        ?: return false
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
    if (node == null) return null
    if (node.isEditable) return node
    for (i in 0 until node.childCount) {
      val found = findEditableNode(node.getChild(i))
      if (found != null) return found
    }
    return null
  }

  private suspend fun dispatchGestureAsync(gesture: GestureDescription): Boolean =
    suspendCancellableCoroutine { cont ->
      val dispatched =
        dispatchGesture(
          gesture,
          object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
              if (cont.isActive) cont.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
              if (cont.isActive) cont.resume(false)
            }
          },
          null,
        )
      if (!dispatched && cont.isActive) {
        cont.resume(false)
      }
    }

  companion object {
    @Volatile var instance: PulseAccessibilityService? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentForegroundPackage = MutableStateFlow<String?>(null)
    val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()

    fun isEnabledInSettings(context: Context): Boolean {
      if (instance != null) return true
      val expected = ComponentName(context, PulseAccessibilityService::class.java).flattenToString()
      val enabledServices =
        Settings.Secure.getString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
      return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
    }
  }
}
