package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.example.MainActivity
import com.example.PulseApplication
import com.example.domain.model.TriggerType
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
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
    val captureMode = _pendingCaptureMode.value
    if (captureMode != null && pkg != packageName && pkg != "com.android.systemui") {
      if (handleScreenCaptureEvent(event, pkg.orEmpty(), captureMode)) {
        return
      }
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

  private fun handleScreenCaptureEvent(
    event: AccessibilityEvent,
    pkg: String,
    mode: ScreenCaptureMode,
  ): Boolean {
    if (
      event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
        event.eventType != AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
    ) {
      return false
    }
    val source = event.source
    val bounds = Rect()
    source?.getBoundsInScreen(bounds)
    val text =
      event.text.joinToString(" ").trim().ifBlank {
        event.contentDescription?.toString()?.trim().orEmpty()
      }.ifBlank {
        source?.text?.toString()?.trim().orEmpty()
      }.ifBlank {
        source?.contentDescription?.toString()?.trim().orEmpty()
      }
    val viewId = findNearestViewId(source)
    val appLabel =
      runCatching {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
      }.getOrDefault(pkg.substringAfterLast('.').ifBlank { "App" })

    val isMatch =
      when (mode) {
        ScreenCaptureMode.IDENTIFY_IN_APP -> pkg.isNotBlank()
        ScreenCaptureMode.VIEW_ID -> viewId.isNotBlank() || text.isNotBlank() || !bounds.isEmpty
        ScreenCaptureMode.TEXT_CONTENT -> text.isNotBlank() || viewId.isNotBlank()
        ScreenCaptureMode.XY_LOCATION -> !bounds.isEmpty
      }
    if (!isMatch) return false

    val target =
      CapturedScreenTarget(
        packageName = pkg,
        appLabel = appLabel,
        viewId = viewId,
        text = text,
        x = if (!bounds.isEmpty) bounds.centerX() else 540,
        y = if (!bounds.isEmpty) bounds.centerY() else 1100,
      )
    _pendingCaptureMode.value = null
    _capturedTarget.value = target

    val summary =
      when (mode) {
        ScreenCaptureMode.IDENTIFY_IN_APP ->
          "$appLabel${if (text.isNotBlank()) " • $text" else ""}"
        ScreenCaptureMode.VIEW_ID ->
          viewId.ifBlank { text.ifBlank { "(${target.x}, ${target.y})" } }
        ScreenCaptureMode.TEXT_CONTENT ->
          text.ifBlank { viewId.ifBlank { "(${target.x}, ${target.y})" } }
        ScreenCaptureMode.XY_LOCATION -> "(${target.x}, ${target.y})"
      }
    Toast.makeText(this, "Captured: ${summary.take(48)}", Toast.LENGTH_SHORT).show()

    val returnIntent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
      }
    startActivity(returnIntent)
    return true
  }

  private fun findNearestViewId(node: AccessibilityNodeInfo?): String {
    var current = node
    var depth = 0
    while (current != null && depth < 5) {
      val id = current.viewIdResourceName
      if (!id.isNullOrBlank()) return id
      current = current.parent
      depth++
    }
    return ""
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
  ): Boolean =
    performGesture(
      startX = startX,
      startY = startY,
      endX = endX,
      endY = endY,
      durationMs = durationMs,
      twoFinger = false,
      blockUntilComplete = true,
    )

  suspend fun performGesture(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    durationMs: Long = 320L,
    twoFinger: Boolean = false,
    blockUntilComplete: Boolean = true,
  ): Boolean {
    val safeDuration = durationMs.coerceIn(40L, 4000L)
    val builder = GestureDescription.Builder()

    if (twoFinger) {
      val dx = endX - startX
      val dy = endY - startY
      val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
      val nx = -dy / len
      val ny = dx / len
      val halfGap = 72f

      val path1 =
        Path().apply {
          moveTo((startX + nx * halfGap).coerceAtLeast(1f), (startY + ny * halfGap).coerceAtLeast(1f))
          lineTo((endX + nx * halfGap).coerceAtLeast(1f), (endY + ny * halfGap).coerceAtLeast(1f))
        }
      val path2 =
        Path().apply {
          moveTo((startX - nx * halfGap).coerceAtLeast(1f), (startY - ny * halfGap).coerceAtLeast(1f))
          lineTo((endX - nx * halfGap).coerceAtLeast(1f), (endY - ny * halfGap).coerceAtLeast(1f))
        }
      builder.addStroke(GestureDescription.StrokeDescription(path1, 0L, safeDuration))
      builder.addStroke(GestureDescription.StrokeDescription(path2, 0L, safeDuration))
    } else {
      val path =
        Path().apply {
          moveTo(startX.coerceAtLeast(1f), startY.coerceAtLeast(1f))
          lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
        }
      builder.addStroke(GestureDescription.StrokeDescription(path, 0L, safeDuration))
    }

    val gesture = builder.build()
    return if (blockUntilComplete) {
      dispatchGestureAsync(gesture)
    } else {
      dispatchGesture(gesture, null, null)
    }
  }

  fun clickCurrentFocus(): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused =
      root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: return false
    return clickNodeOrClickableParent(focused) ||
      focused.performAction(AccessibilityNodeInfo.ACTION_CLICK)
  }

  fun clickNodeByText(targetText: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = targetText.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByText(trimmed)
    for (node in matches) {
      if (clickNodeOrClickableParent(node)) return true
    }
    val descMatch = findNodeByContentDescription(root, trimmed) ?: return false
    return clickNodeOrClickableParent(descMatch)
  }

  fun clickNodeByViewId(viewId: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = viewId.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByViewId(trimmed)
    for (node in matches) {
      if (clickNodeOrClickableParent(node)) return true
    }
    return false
  }

  fun clickInApp(
    packageName: String,
    targetText: String,
    viewId: String,
  ): Boolean {
    val root = rootInActiveWindow ?: return false
    val targetPkg = packageName.trim()
    val activePkg = root.packageName?.toString().orEmpty()
    if (targetPkg.isNotEmpty() && !activePkg.equals(targetPkg, ignoreCase = true) &&
        !activePkg.contains(targetPkg, ignoreCase = true)
    ) {
      return false
    }
    if (viewId.isNotBlank() && clickNodeByViewId(viewId)) return true
    if (targetText.isNotBlank() && clickNodeByText(targetText)) return true
    return if (viewId.isBlank() && targetText.isBlank()) {
      clickCurrentFocus()
    } else {
      false
    }
  }

  suspend fun longClickCurrentFocus(durationMs: Long = 750L): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused =
      root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: return false
    return longClickNodeOrFallback(focused, durationMs)
  }

  suspend fun longClickNodeByText(targetText: String, durationMs: Long = 750L): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = targetText.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByText(trimmed)
    for (node in matches) {
      if (longClickNodeOrFallback(node, durationMs)) return true
    }
    val descMatch = findNodeByContentDescription(root, trimmed) ?: return false
    return longClickNodeOrFallback(descMatch, durationMs)
  }

  suspend fun longClickNodeByViewId(viewId: String, durationMs: Long = 750L): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = viewId.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByViewId(trimmed)
    for (node in matches) {
      if (longClickNodeOrFallback(node, durationMs)) return true
    }
    return false
  }

  suspend fun longClickInApp(
    packageName: String,
    targetText: String,
    viewId: String,
    durationMs: Long = 750L,
  ): Boolean {
    val root = rootInActiveWindow ?: return false
    val targetPkg = packageName.trim()
    val activePkg = root.packageName?.toString().orEmpty()
    if (targetPkg.isNotEmpty() && !activePkg.equals(targetPkg, ignoreCase = true) &&
        !activePkg.contains(targetPkg, ignoreCase = true)
    ) {
      return false
    }
    if (viewId.isNotBlank() && longClickNodeByViewId(viewId, durationMs)) return true
    if (targetText.isNotBlank() && longClickNodeByText(targetText, durationMs)) return true
    return if (viewId.isBlank() && targetText.isBlank()) {
      longClickCurrentFocus(durationMs)
    } else {
      false
    }
  }

  private suspend fun longClickNodeOrFallback(
    node: AccessibilityNodeInfo,
    durationMs: Long,
  ): Boolean {
    var current: AccessibilityNodeInfo? = node
    while (current != null) {
      if (current.isLongClickable) {
        return current.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
      }
      current = current.parent
    }
    val bounds = Rect()
    node.getBoundsInScreen(bounds)
    return if (!bounds.isEmpty) {
      performTap(bounds.centerX().toFloat(), bounds.centerY().toFloat(), durationMs.coerceAtLeast(450L))
    } else {
      false
    }
  }

  private fun clickNodeOrClickableParent(node: AccessibilityNodeInfo): Boolean {
    var current: AccessibilityNodeInfo? = node
    while (current != null) {
      if (current.isClickable) {
        return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
      current = current.parent
    }
    return false
  }

  private fun findNodeByContentDescription(
    node: AccessibilityNodeInfo?,
    target: String,
  ): AccessibilityNodeInfo? {
    if (node == null) return null
    val desc = node.contentDescription?.toString()
    if (!desc.isNullOrBlank() && desc.contains(target, ignoreCase = true)) {
      return node
    }
    for (i in 0 until node.childCount) {
      val found = findNodeByContentDescription(node.getChild(i), target)
      if (found != null) return found
    }
    return null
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

  suspend fun contextClickCurrentFocus(): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused =
      root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: return false
    return contextClickNodeOrFallback(focused)
  }

  suspend fun contextClickNodeByText(targetText: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = targetText.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByText(trimmed)
    for (node in matches) {
      if (contextClickNodeOrFallback(node)) return true
    }
    val descMatch = findNodeByContentDescription(root, trimmed) ?: return false
    return contextClickNodeOrFallback(descMatch)
  }

  suspend fun contextClickNodeByViewId(viewId: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val trimmed = viewId.trim()
    if (trimmed.isEmpty()) return false
    val matches = root.findAccessibilityNodeInfosByViewId(trimmed)
    for (node in matches) {
      if (contextClickNodeOrFallback(node)) return true
    }
    return false
  }

  suspend fun contextClickInApp(
    packageName: String,
    targetText: String,
    viewId: String,
  ): Boolean {
    val root = rootInActiveWindow ?: return false
    val targetPkg = packageName.trim()
    val activePkg = root.packageName?.toString().orEmpty()
    if (targetPkg.isNotEmpty() && !activePkg.equals(targetPkg, ignoreCase = true) &&
        !activePkg.contains(targetPkg, ignoreCase = true)
    ) {
      return false
    }
    if (viewId.isNotBlank() && contextClickNodeByViewId(viewId)) return true
    if (targetText.isNotBlank() && contextClickNodeByText(targetText)) return true
    return if (viewId.isBlank() && targetText.isBlank()) {
      contextClickCurrentFocus()
    } else {
      false
    }
  }

  private suspend fun contextClickNodeOrFallback(node: AccessibilityNodeInfo): Boolean {
    val contextActionId = AccessibilityNodeInfo.AccessibilityAction.ACTION_CONTEXT_CLICK.id
    var current: AccessibilityNodeInfo? = node
    while (current != null) {
      if (current.actionList.any { it.id == contextActionId }) {
        if (current.performAction(contextActionId)) return true
      }
      current = current.parent
    }
    val bounds = Rect()
    node.getBoundsInScreen(bounds)
    return if (!bounds.isEmpty) {
      performTap(bounds.centerX().toFloat(), bounds.centerY().toFloat(), 750L)
    } else {
      false
    }
  }

  suspend fun performContextClickAt(x: Float, y: Float, targetText: String = ""): Boolean {
    val root = rootInActiveWindow
    if (root != null) {
      val contextActionId = AccessibilityNodeInfo.AccessibilityAction.ACTION_CONTEXT_CLICK.id
      val candidates = mutableListOf<AccessibilityNodeInfo>()
      if (targetText.isNotBlank()) {
        candidates += root.findAccessibilityNodeInfosByText(targetText)
      }
      findNodesContainingPoint(root, x.toInt(), y.toInt(), candidates)
      root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { candidates += it }
      for (node in candidates) {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
          val supportsContextClick =
            current.actionList.any { it.id == contextActionId }
          if (supportsContextClick) {
            if (current.performAction(contextActionId)) return true
          }
          current = current.parent
        }
      }
    }
    // Fallback to long-press gesture at (x, y) to open context menus across apps
    return performTap(x, y, 750L)
  }

  fun performFocusedCopy(): Boolean {
    val node = findActionableTextNode() ?: return false
    return node.performAction(AccessibilityNodeInfo.ACTION_COPY)
  }

  fun performFocusedCut(): Boolean {
    val node = findActionableTextNode() ?: return false
    return node.performAction(AccessibilityNodeInfo.ACTION_CUT)
  }

  fun performFocusedPaste(): Boolean {
    return performPasteIntoTarget(
      useCustomText = false,
      customText = "",
      clearExisting = false,
      targetMode = "CURRENT_FOCUS",
      viewId = "",
    )
  }

  fun performPasteIntoTarget(
    useCustomText: Boolean,
    customText: String,
    clearExisting: Boolean,
    targetMode: String,
    viewId: String,
  ): Boolean {
    val root = rootInActiveWindow ?: return false
    val target =
      if (targetMode == "VIEW_ID" && viewId.isNotBlank()) {
        root.findAccessibilityNodeInfosByViewId(viewId.trim()).firstOrNull { it.isEditable }
          ?: root.findAccessibilityNodeInfosByViewId(viewId.trim()).firstOrNull()
          ?: return false
      } else {
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
          ?: findEditableNode(root)
          ?: return false
      }

    if (!target.isFocused) {
      target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
    }

    if (useCustomText) {
      val finalText =
        if (clearExisting) {
          customText
        } else {
          val isHint =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && target.isShowingHintText
          val existing = if (isHint) "" else target.text?.toString().orEmpty()
          val start = target.textSelectionStart
          val end = target.textSelectionEnd
          if (start >= 0 && end >= start && end <= existing.length) {
            existing.substring(0, start) + customText + existing.substring(end)
          } else {
            existing + customText
          }
        }
      val args =
        Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, finalText)
        }
      return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    if (clearExisting) {
      val clearArgs =
        Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        }
      target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, clearArgs)
    }
    return target.performAction(AccessibilityNodeInfo.ACTION_PASTE)
  }

  fun performClearSelection(): Boolean {
    val root = rootInActiveWindow ?: return false
    val target =
      root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: findNodeWithSelection(root)
        ?: findEditableNode(root)
        ?: return false
    val args =
      Bundle().apply {
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, 0)
      }
    return target.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
  }

  fun performPressEnter(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val root = rootInActiveWindow ?: return false
    val target =
      root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: findEditableNode(root)
        ?: return false
    return target.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
  }

  suspend fun performPinchZoom(
    centerX: Float,
    centerY: Float,
    zoomIn: Boolean,
    spreadPx: Float = 260f,
    durationMs: Long = 420L,
  ): Boolean {
    val safeSpread = spreadPx.coerceIn(60f, 600f)
    val safeMin = 40f
    val startDist = if (zoomIn) safeMin else safeSpread
    val endDist = if (zoomIn) safeSpread else safeMin
    val safeDuration = durationMs.coerceIn(120L, 4000L)

    val path1 =
      Path().apply {
        moveTo((centerX - startDist).coerceAtLeast(1f), centerY.coerceAtLeast(1f))
        lineTo((centerX - endDist).coerceAtLeast(1f), centerY.coerceAtLeast(1f))
      }
    val path2 =
      Path().apply {
        moveTo((centerX + startDist).coerceAtLeast(1f), centerY.coerceAtLeast(1f))
        lineTo((centerX + endDist).coerceAtLeast(1f), centerY.coerceAtLeast(1f))
      }
    val gesture =
      GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path1, 0L, safeDuration))
        .addStroke(GestureDescription.StrokeDescription(path2, 0L, safeDuration))
        .build()
    return dispatchGestureAsync(gesture)
  }

  suspend fun performPinchZoomPoints(
    point1X: Float,
    point1Y: Float,
    point2X: Float,
    point2Y: Float,
    zoomIn: Boolean,
    zoomAmountPercent: Float = 50f,
    durationMs: Long = 420L,
    blockUntilComplete: Boolean = true,
  ): Boolean {
    val midX = (point1X + point2X) * 0.5f
    val midY = (point1Y + point2Y) * 0.5f
    val rawDx = point1X - midX
    val rawDy = point1Y - midY
    val rawLen = kotlin.math.hypot(rawDx, rawDy)
    val ux = if (rawLen < 1f) -1f else rawDx / rawLen
    val uy = if (rawLen < 1f) 0f else rawDy / rawLen
    val baseHalf = if (rawLen < 1f) 200f else rawLen
    val amt = zoomAmountPercent.coerceIn(5f, 100f) / 100f
    val innerHalf = (baseHalf * (1f - amt * 0.72f)).coerceAtLeast(24f)
    val outerHalf = (baseHalf * (1f + amt * 0.28f)).coerceAtLeast(innerHalf + 24f)

    val startHalf = if (zoomIn) innerHalf else outerHalf
    val endHalf = if (zoomIn) outerHalf else innerHalf
    val safeDuration = durationMs.coerceIn(80L, 4000L)

    val path1 =
      Path().apply {
        moveTo((midX + ux * startHalf).coerceAtLeast(1f), (midY + uy * startHalf).coerceAtLeast(1f))
        lineTo((midX + ux * endHalf).coerceAtLeast(1f), (midY + uy * endHalf).coerceAtLeast(1f))
      }
    val path2 =
      Path().apply {
        moveTo((midX - ux * startHalf).coerceAtLeast(1f), (midY - uy * startHalf).coerceAtLeast(1f))
        lineTo((midX - ux * endHalf).coerceAtLeast(1f), (midY - uy * endHalf).coerceAtLeast(1f))
      }
    val gesture =
      GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path1, 0L, safeDuration))
        .addStroke(GestureDescription.StrokeDescription(path2, 0L, safeDuration))
        .build()
    return if (blockUntilComplete) {
      dispatchGestureAsync(gesture)
    } else {
      dispatchGesture(gesture, null, null)
    }
  }

  suspend fun performTwoFingerRotate(
    centerX: Float,
    centerY: Float,
    clockwise: Boolean,
    angleDeg: Float = 90f,
    radiusPx: Float = 220f,
    durationMs: Long = 520L,
  ): Boolean {
    val safeRadius = radiusPx.coerceIn(60f, 500f)
    val sweepDeg = angleDeg.coerceIn(10f, 180f) * if (clockwise) 1f else -1f
    val safeDuration = durationMs.coerceIn(160L, 4000L)
    val steps = 24

    val path1 = Path()
    val path2 = Path()
    for (i in 0..steps) {
      val fraction = i.toFloat() / steps.toFloat()
      val angle1Rad = (sweepDeg * fraction) * (PI / 180.0)
      val angle2Rad = (180.0 + sweepDeg * fraction) * (PI / 180.0)
      val x1 = (centerX + safeRadius * cos(angle1Rad).toFloat()).coerceAtLeast(1f)
      val y1 = (centerY + safeRadius * sin(angle1Rad).toFloat()).coerceAtLeast(1f)
      val x2 = (centerX + safeRadius * cos(angle2Rad).toFloat()).coerceAtLeast(1f)
      val y2 = (centerY + safeRadius * sin(angle2Rad).toFloat()).coerceAtLeast(1f)
      if (i == 0) {
        path1.moveTo(x1, y1)
        path2.moveTo(x2, y2)
      } else {
        path1.lineTo(x1, y1)
        path2.lineTo(x2, y2)
      }
    }

    val gesture =
      GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path1, 0L, safeDuration))
        .addStroke(GestureDescription.StrokeDescription(path2, 0L, safeDuration))
        .build()
    return dispatchGestureAsync(gesture)
  }

  suspend fun performTwoFingerRotatePoints(
    point1X: Float,
    point1Y: Float,
    point2X: Float,
    point2Y: Float,
    rotationDegrees: Float = 90f,
    durationMs: Long = 520L,
    blockUntilComplete: Boolean = true,
  ): Boolean {
    val midX = (point1X + point2X) * 0.5f
    val midY = (point1Y + point2Y) * 0.5f
    val d1x = point1X - midX
    val d1y = point1Y - midY
    val rawR1 = kotlin.math.hypot(d1x, d1y)
    val r1 = if (rawR1 < 1f) 200f else rawR1
    val d2x = point2X - midX
    val d2y = point2Y - midY
    val rawR2 = kotlin.math.hypot(d2x, d2y)
    val r2 = if (rawR2 < 1f) r1 else rawR2
    val baseAngle1 = if (rawR1 < 1f) PI else kotlin.math.atan2(d1y.toDouble(), d1x.toDouble())
    val baseAngle2 = if (rawR2 < 1f) 0.0 else kotlin.math.atan2(d2y.toDouble(), d2x.toDouble())

    val clampedDeg = rotationDegrees.coerceIn(-360f, 360f)
    val sweepRad = clampedDeg.toDouble() * (PI / 180.0)
    val safeDuration = durationMs.coerceIn(120L, 4000L)
    val steps = maxOf(24, (kotlin.math.abs(clampedDeg) / 6f).toInt())

    val path1 = Path()
    val path2 = Path()
    for (i in 0..steps) {
      val fraction = i.toFloat() / steps.toFloat()
      val angle1Rad = baseAngle1 + sweepRad * fraction
      val angle2Rad = baseAngle2 + sweepRad * fraction
      val x1 = (midX + r1 * cos(angle1Rad).toFloat()).coerceAtLeast(1f)
      val y1 = (midY + r1 * sin(angle1Rad).toFloat()).coerceAtLeast(1f)
      val x2 = (midX + r2 * cos(angle2Rad).toFloat()).coerceAtLeast(1f)
      val y2 = (midY + r2 * sin(angle2Rad).toFloat()).coerceAtLeast(1f)
      if (i == 0) {
        path1.moveTo(x1, y1)
        path2.moveTo(x2, y2)
      } else {
        path1.lineTo(x1, y1)
        path2.lineTo(x2, y2)
      }
    }

    val gesture =
      GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path1, 0L, safeDuration))
        .addStroke(GestureDescription.StrokeDescription(path2, 0L, safeDuration))
        .build()
    return if (blockUntilComplete) {
      dispatchGestureAsync(gesture)
    } else {
      dispatchGesture(gesture, null, null)
    }
  }

  suspend fun performGestureSequencePath(
    points: List<Pair<Float, Float>>,
    segmentDurationMs: Long = 320L,
    blockUntilComplete: Boolean = true,
  ): Boolean {
    if (points.size < 2) return false
    val path = Path()
    val first = points.first()
    path.moveTo(first.first.coerceAtLeast(1f), first.second.coerceAtLeast(1f))
    for (i in 1 until points.size) {
      val pt = points[i]
      path.lineTo(pt.first.coerceAtLeast(1f), pt.second.coerceAtLeast(1f))
    }
    val safeSegment = segmentDurationMs.coerceIn(40L, 4000L)
    val totalDuration = (safeSegment * (points.size - 1)).coerceIn(40L, 60_000L)
    val gesture =
      GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path, 0L, totalDuration))
        .build()
    return if (blockUntilComplete) {
      dispatchGestureAsync(gesture)
    } else {
      dispatchGesture(gesture, null, null)
    }
  }

  suspend fun performGestureSequence(
    rawSteps: String,
    delayBetweenMs: Long = 160L,
  ): Pair<Int, Int> {
    val lines =
      rawSteps
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("#") }
    var completed = 0
    val safeGap = delayBetweenMs.coerceIn(0L, 5000L)
    for ((idx, line) in lines.withIndex()) {
      val nums = line.split(',', ' ', ';').mapNotNull { it.trim().toFloatOrNull() }
      val ok =
        when {
          nums.size >= 5 -> performSwipe(nums[0], nums[1], nums[2], nums[3], nums[4].toLong())
          nums.size == 4 -> performSwipe(nums[0], nums[1], nums[2], nums[3], 320L)
          nums.size == 3 -> performTap(nums[0], nums[1], nums[2].toLong())
          nums.size == 2 -> performTap(nums[0], nums[1], 60L)
          else -> false
        }
      if (ok) completed++
      if (idx < lines.lastIndex && safeGap > 0L) {
        delay(safeGap)
      }
    }
    return completed to lines.size
  }

  private fun findActionableTextNode(): AccessibilityNodeInfo? {
    val root = rootInActiveWindow ?: return null
    return root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
      ?: findNodeWithSelection(root)
      ?: findEditableNode(root)
  }

  private fun findNodeWithSelection(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
    if (node == null) return null
    if (node.textSelectionStart >= 0 && node.textSelectionEnd > node.textSelectionStart) {
      return node
    }
    for (i in 0 until node.childCount) {
      val found = findNodeWithSelection(node.getChild(i))
      if (found != null) return found
    }
    return null
  }

  private fun findNodesContainingPoint(
    node: AccessibilityNodeInfo?,
    x: Int,
    y: Int,
    out: MutableList<AccessibilityNodeInfo>,
  ) {
    if (node == null) return
    val bounds = Rect()
    node.getBoundsInScreen(bounds)
    if (bounds.contains(x, y)) {
      out += node
      for (i in 0 until node.childCount) {
        findNodesContainingPoint(node.getChild(i), x, y, out)
      }
    }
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

  enum class ScreenCaptureMode(val prompt: String) {
    TEXT_CONTENT("Tap the element whose text you want to capture"),
    XY_LOCATION("Tap the screen location you want to capture"),
    IDENTIFY_IN_APP("Open the target app and tap the element"),
    VIEW_ID("Tap the UI element to capture its View ID"),
  }

  data class CapturedScreenTarget(
    val packageName: String,
    val appLabel: String,
    val viewId: String,
    val text: String,
    val x: Int,
    val y: Int,
  )

  companion object {
    @Volatile var instance: PulseAccessibilityService? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentForegroundPackage = MutableStateFlow<String?>(null)
    val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()

    private val _pendingCaptureMode = MutableStateFlow<ScreenCaptureMode?>(null)
    val pendingCaptureMode: StateFlow<ScreenCaptureMode?> = _pendingCaptureMode.asStateFlow()

    private val _capturedTarget = MutableStateFlow<CapturedScreenTarget?>(null)
    val capturedTarget: StateFlow<CapturedScreenTarget?> = _capturedTarget.asStateFlow()

    fun beginScreenCapture(context: Context, mode: ScreenCaptureMode): Boolean {
      if (instance == null) return false
      _capturedTarget.value = null
      _pendingCaptureMode.value = mode
      Toast.makeText(context, mode.prompt, Toast.LENGTH_LONG).show()
      val homeIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_HOME)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(homeIntent)
      return true
    }

    fun cancelScreenCapture() {
      _pendingCaptureMode.value = null
    }

    fun consumeCapturedTarget() {
      _capturedTarget.value = null
    }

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
