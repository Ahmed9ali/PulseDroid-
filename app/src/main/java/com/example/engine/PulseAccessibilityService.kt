package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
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

  private var hudOverlayManager: RecorderHudOverlayManager? = null
  private val mainHandler = Handler(Looper.getMainLooper())

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    _isConnected.value = true
    val app = applicationContext as? PulseApplication
    if (app != null) {
      hudOverlayManager = RecorderHudOverlayManager(this, app.actionRecorder)
      if (app.actionRecorder.hudVisible.value) {
        hudOverlayManager?.showHud()
      }
    }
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

    // Never record or re-pick events coming from our own package (including the HUD overlay)
    val isExternalApp = !pkg.isNullOrBlank() && pkg != packageName && pkg != "com.android.systemui"
    val repickId = app.actionRecorder.repickStepId.value
    if (repickId != null && isExternalApp) {
      if (handleRepickEvent(event, pkg.orEmpty(), repickId, app.actionRecorder)) {
        return
      }
    }

    if (
      app.actionRecorder.phase.value == RecorderPhase.RECORDING &&
        !app.actionRecorder.isPaused.value &&
        isExternalApp
    ) {
      if (!app.accountRepository.hasCachedProAccess()) {
        app.actionRecorder.stopRecording()
        hideRecordingHud()
        return
      }
      captureAccessibilityRecording(event, pkg.orEmpty(), app.actionRecorder)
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

  private fun handleRepickEvent(
    event: AccessibilityEvent,
    pkg: String,
    repickStepId: String,
    recorder: ActionRecorderEngine,
  ): Boolean {
    if (
      event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
        event.eventType != AccessibilityEvent.TYPE_VIEW_LONG_CLICKED &&
        event.eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED
    ) {
      return false
    }
    val meta = extractNodeSelectorMeta(event, pkg)
    val verified =
      meta.hasNode &&
        countSelectorMatches(
          root = rootInActiveWindow,
          viewId = meta.viewId,
          hint = meta.hint,
          className = meta.className,
          editableIndex = meta.editableIndex,
          targetText = meta.text,
          contentDesc = meta.contentDescription,
        ) == 1
    recorder.completeRepickStep(
      stepId = repickStepId,
      viewId = meta.viewId,
      hint = meta.hint,
      contentDescription = meta.contentDescription,
      className = meta.className,
      editableIndex = meta.editableIndex,
      boundsHint = RecordedStep.encodeBounds(meta.bounds),
      packageName = pkg,
      verified = verified,
      x = if (!meta.bounds.isEmpty) meta.bounds.centerX() else null,
      y = if (!meta.bounds.isEmpty) meta.bounds.centerY() else null,
      targetText = meta.text,
    )
    if (!meta.bounds.isEmpty) {
      highlightTargetBounds(meta.bounds)
      mainHandler.postDelayed({ highlightTargetBounds(null) }, 650L)
    }
    return true
  }

  private fun captureAccessibilityRecording(
    event: AccessibilityEvent,
    pkg: String,
    recorder: ActionRecorderEngine,
  ) {
    // Ignore soft keyboard package transitions
    if (pkg.contains("inputmethod", ignoreCase = true) || pkg.contains("keyboard", ignoreCase = true)) {
      return
    }
    when (event.eventType) {
      AccessibilityEvent.TYPE_VIEW_CLICKED -> {
        val meta = extractNodeSelectorMeta(event, pkg)
        val detectedType =
          FieldTypeMapper.classify(
            hint = meta.hint,
            contentDescription = meta.contentDescription,
            inputType = meta.inputType,
            viewId = meta.viewId,
            className = meta.className,
            isPasswordNode = meta.isPassword,
          )
        val verified =
          meta.hasNode &&
            countSelectorMatches(
              root = rootInActiveWindow,
              viewId = meta.viewId,
              hint = meta.hint,
              className = meta.className,
              editableIndex = meta.editableIndex,
              targetText = meta.text,
              contentDesc = meta.contentDescription,
            ) == 1

        val boundsEncoded = RecordedStep.encodeBounds(meta.bounds)
        val params = mutableMapOf<String, String>()
        if (meta.text.isNotBlank()) params["targetText"] = meta.text
        if (!meta.bounds.isEmpty) {
          params["x"] = meta.bounds.centerX().toString()
          params["y"] = meta.bounds.centerY().toString()
          params["durationMs"] = "60"
        }

        val kind =
          if (meta.text.isNotBlank() || meta.viewId.isNotBlank()) RecordedStepKind.CLICK_TEXT
          else RecordedStepKind.TAP
        val label =
          when {
            detectedType == FieldType.CHECKBOX ->
              "Toggle '${meta.text.ifBlank { meta.contentDescription.ifBlank { "Checkbox" } }.take(22)}'"
            meta.text.isNotBlank() -> "Click '${meta.text.take(22)}'"
            meta.contentDescription.isNotBlank() -> "Click '${meta.contentDescription.take(22)}'"
            meta.viewId.isNotBlank() -> "Click ${meta.viewId.substringAfterLast('/')}"
            !meta.bounds.isEmpty -> "Tap (${meta.bounds.centerX()}, ${meta.bounds.centerY()})"
            else -> return
          }
        recorder.recordStep(
          kind = kind,
          label = label,
          summary =
            if (!meta.hasNode) "No node exposed ($pkg) — fallback coords"
            else "UI click in $pkg",
          params = params,
          fieldType = if (detectedType == FieldType.CHECKBOX) FieldType.CHECKBOX.key else FieldType.UNKNOWN.key,
          viewId = meta.viewId,
          hint = meta.hint,
          contentDescription = meta.contentDescription,
          className = meta.className,
          editableIndex = meta.editableIndex,
          boundsHint = boundsEncoded,
          verified = verified,
          packageName = pkg,
        )
      }
      AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
        val meta = extractNodeSelectorMeta(event, pkg)
        val verified =
          meta.hasNode &&
            countSelectorMatches(
              root = rootInActiveWindow,
              viewId = meta.viewId,
              hint = meta.hint,
              className = meta.className,
              editableIndex = meta.editableIndex,
              targetText = meta.text,
              contentDesc = meta.contentDescription,
            ) == 1
        val params = mutableMapOf<String, String>()
        if (meta.text.isNotBlank()) params["targetText"] = meta.text
        if (!meta.bounds.isEmpty) {
          params["x"] = meta.bounds.centerX().toString()
          params["y"] = meta.bounds.centerY().toString()
          params["durationMs"] = "750"
        }
        val label =
          when {
            meta.text.isNotBlank() -> "Long press '${meta.text.take(20)}'"
            meta.viewId.isNotBlank() -> "Long press ${meta.viewId.substringAfterLast('/')}"
            !meta.bounds.isEmpty -> "Long Press (${meta.bounds.centerX()}, ${meta.bounds.centerY()})"
            else -> return
          }
        recorder.recordStep(
          kind = RecordedStepKind.LONG_PRESS,
          label = label,
          summary = if (!meta.hasNode) "No node exposed ($pkg)" else "Long press in $pkg",
          params = params,
          viewId = meta.viewId,
          hint = meta.hint,
          contentDescription = meta.contentDescription,
          className = meta.className,
          editableIndex = meta.editableIndex,
          boundsHint = RecordedStep.encodeBounds(meta.bounds),
          verified = verified,
          packageName = pkg,
        )
      }
      AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
        val meta = extractNodeSelectorMeta(event, pkg)
        val detectedType =
          FieldTypeMapper.classify(
            hint = meta.hint,
            contentDescription = meta.contentDescription,
            inputType = meta.inputType,
            viewId = meta.viewId,
            className = meta.className,
            isPasswordNode = meta.isPassword,
          )
        val isSecret = meta.isPassword || detectedType.isSecret
        val verified =
          meta.hasNode &&
            countSelectorMatches(
              root = rootInActiveWindow,
              viewId = meta.viewId,
              hint = meta.hint,
              className = meta.className,
              editableIndex = meta.editableIndex,
              targetText = "",
              contentDesc = meta.contentDescription,
            ) == 1

        // Record the element & field TYPE — never store typed password or profile sample text
        val label =
          when {
            isSecret -> "${if (detectedType != FieldType.UNKNOWN) detectedType.label else "Password"} field"
            detectedType != FieldType.UNKNOWN -> "Type ${detectedType.label}"
            meta.hint.isNotBlank() -> "Input '${meta.hint.take(20)}'"
            meta.viewId.isNotBlank() -> "Input ${meta.viewId.substringAfterLast('/')}"
            else -> "Input field${if (meta.editableIndex >= 0) " #${meta.editableIndex}" else ""}"
          }
        val params = mutableMapOf<String, String>()
        if (!meta.bounds.isEmpty) {
          params["x"] = meta.bounds.centerX().toString()
          params["y"] = meta.bounds.centerY().toString()
        }
        params["fieldType"] = detectedType.key
        if (isSecret) {
          params["isSecret"] = "true"
        }

        recorder.recordStep(
          kind = RecordedStepKind.INPUT_TEXT,
          label = label,
          summary =
            when {
              isSecret -> "Secret field — value supplied by Profile"
              detectedType != FieldType.UNKNOWN -> "Mapped to Profile: ${detectedType.label}"
              else -> "Tap 'Assign' to map this field"
            },
          params = params,
          fieldType = detectedType.key,
          viewId = meta.viewId,
          hint = meta.hint,
          contentDescription = meta.contentDescription,
          className = meta.className,
          editableIndex = meta.editableIndex,
          boundsHint = RecordedStep.encodeBounds(meta.bounds),
          verified = verified,
          isSecret = isSecret,
          packageName = pkg,
        )
      }
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        val currentTarget = recorder.targetPackage.value
        if (currentTarget.isNullOrBlank() || pkg == currentTarget) {
          // Only record initial app switch or switches between distinct apps
          val lastSwitch = recorder.recordedSteps.value.lastOrNull { it.kind == RecordedStepKind.APP_SWITCH }
          if (lastSwitch?.packageName != pkg) {
            recorder.recordStep(
              kind = RecordedStepKind.APP_SWITCH,
              label = "Open ${pkg.substringAfterLast('.')}",
              summary = "Package: $pkg",
              params = mapOf("packageName" to pkg),
              packageName = pkg,
              verified = true,
            )
          }
        }
      }
    }
  }

  private data class NodeSelectorMeta(
    val hasNode: Boolean,
    val viewId: String,
    val hint: String,
    val contentDescription: String,
    val className: String,
    val text: String,
    val inputType: Int,
    val isPassword: Boolean,
    val editableIndex: Int,
    val bounds: Rect,
  )

  private fun extractNodeSelectorMeta(event: AccessibilityEvent, pkg: String): NodeSelectorMeta {
    val source = event.source
    val bounds = Rect()
    source?.getBoundsInScreen(bounds)
    val viewId = source?.viewIdResourceName.orEmpty().ifBlank { findNearestViewId(source) }
    val hint =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        source?.hintText?.toString()?.trim().orEmpty()
      } else {
        ""
      }
    val contentDesc =
      source?.contentDescription?.toString()?.trim().orEmpty().ifBlank {
        event.contentDescription?.toString()?.trim().orEmpty()
      }
    val className = source?.className?.toString().orEmpty()
    val rawText =
      source?.text?.toString()?.trim().orEmpty().ifBlank {
        event.text.joinToString(" ").trim()
      }
    val isPassword = source?.isPassword == true || event.isPassword
    val inputType = source?.inputType ?: InputType.TYPE_NULL
    val editableIndex =
      if (source != null && source.isEditable) {
        computeEditableIndex(rootInActiveWindow, source, className)
      } else {
        -1
      }
    return NodeSelectorMeta(
      hasNode = source != null,
      viewId = viewId,
      hint = hint,
      contentDescription = contentDesc,
      className = className,
      text = if (isPassword) "" else rawText,
      inputType = inputType,
      isPassword = isPassword,
      editableIndex = editableIndex,
      bounds = bounds,
    )
  }

  private fun computeEditableIndex(
    root: AccessibilityNodeInfo?,
    target: AccessibilityNodeInfo,
    className: String,
  ): Int {
    if (root == null) return -1
    val targetBounds = Rect()
    target.getBoundsInScreen(targetBounds)
    val list = mutableListOf<AccessibilityNodeInfo>()
    collectEditableNodes(root, className, list)
    val idx =
      list.indexOfFirst { candidate ->
        val b = Rect()
        candidate.getBoundsInScreen(b)
        candidate == target || (!targetBounds.isEmpty && b == targetBounds)
      }
    return idx
  }

  private fun collectEditableNodes(
    node: AccessibilityNodeInfo?,
    className: String,
    out: MutableList<AccessibilityNodeInfo>,
  ) {
    if (node == null) return
    if (node.isEditable && (className.isBlank() || node.className?.toString() == className)) {
      out += node
    }
    for (i in 0 until node.childCount) {
      collectEditableNodes(node.getChild(i), className, out)
    }
  }

  private fun collectByHint(
    node: AccessibilityNodeInfo?,
    hint: String,
    out: MutableList<AccessibilityNodeInfo>,
  ) {
    if (node == null || hint.isBlank()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nodeHint = node.hintText?.toString().orEmpty()
      if (nodeHint.equals(hint, ignoreCase = true)) {
        out += node
      }
    }
    for (i in 0 until node.childCount) {
      collectByHint(node.getChild(i), hint, out)
    }
  }

  private fun collectByContentDescription(
    node: AccessibilityNodeInfo?,
    contentDesc: String,
    out: MutableList<AccessibilityNodeInfo>,
  ) {
    if (node == null || contentDesc.isBlank()) return
    val desc = node.contentDescription?.toString().orEmpty()
    if (desc.equals(contentDesc, ignoreCase = true)) {
      out += node
    }
    for (i in 0 until node.childCount) {
      collectByContentDescription(node.getChild(i), contentDesc, out)
    }
  }

  private fun findMatchingNodesForSelector(
    root: AccessibilityNodeInfo?,
    viewId: String,
    hint: String,
    className: String,
    editableIndex: Int,
    targetText: String,
    contentDesc: String,
  ): List<AccessibilityNodeInfo> {
    if (root == null) return emptyList()
    if (viewId.isNotBlank()) {
      val byId = root.findAccessibilityNodeInfosByViewId(viewId.trim())
      if (byId.isNotEmpty()) return byId
    }
    if (hint.isNotBlank()) {
      val byHint = mutableListOf<AccessibilityNodeInfo>()
      collectByHint(root, hint.trim(), byHint)
      if (byHint.isNotEmpty()) return byHint
    }
    if (className.isNotBlank() && editableIndex >= 0) {
      val byClass = mutableListOf<AccessibilityNodeInfo>()
      collectEditableNodes(root, className, byClass)
      if (editableIndex in byClass.indices) return listOf(byClass[editableIndex])
    }
    if (targetText.isNotBlank()) {
      val byText = root.findAccessibilityNodeInfosByText(targetText.trim())
      if (byText.isNotEmpty()) return byText
    }
    if (contentDesc.isNotBlank()) {
      val byDesc = mutableListOf<AccessibilityNodeInfo>()
      collectByContentDescription(root, contentDesc.trim(), byDesc)
      if (byDesc.isNotEmpty()) return byDesc
    }
    return emptyList()
  }

  private fun countSelectorMatches(
    root: AccessibilityNodeInfo?,
    viewId: String,
    hint: String,
    className: String,
    editableIndex: Int,
    targetText: String,
    contentDesc: String,
  ): Int =
    findMatchingNodesForSelector(
      root = root,
      viewId = viewId,
      hint = hint,
      className = className,
      editableIndex = editableIndex,
      targetText = targetText,
      contentDesc = contentDesc,
    ).size

  fun showRecordingHud() {
    hudOverlayManager?.showHud()
  }

  fun hideRecordingHud() {
    hudOverlayManager?.dismissAll()
  }

  /**
   * Launches [targetPackage] using this AccessibilityService context so background/scheduled
   * runs can reliably bring the target app forward after the HUD overlay is visible.
   */
  fun launchPackage(targetPackage: String): Boolean {
    val cleanPkg = targetPackage.trim()
    if (cleanPkg.isEmpty()) return false
    val launchIntent = packageManager.getLaunchIntentForPackage(cleanPkg) ?: return false
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    return runCatching {
        startActivity(launchIntent)
        true
      }
      .getOrDefault(false)
  }

  /**
   * Waits up to [timeoutMs] for [targetPackage] to become the active foreground window.
   */
  suspend fun waitForAppInForeground(
    targetPackage: String,
    timeoutMs: Long = 10_000L,
  ): Boolean {
    val cleanPkg = targetPackage.trim()
    if (cleanPkg.isEmpty()) return false
    val deadlineMs = System.currentTimeMillis() + timeoutMs.coerceIn(1_000L, 30_000L)
    while (System.currentTimeMillis() < deadlineMs) {
      val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
      val eventPkg = _currentForegroundPackage.value
      if (rootPkg == cleanPkg || eventPkg == cleanPkg) {
        return true
      }
      delay(150L)
    }
    val finalRootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
    return finalRootPkg == cleanPkg || _currentForegroundPackage.value == cleanPkg
  }

  fun highlightTargetBounds(rect: Rect?) {
    hudOverlayManager?.highlightBounds(rect)
  }

  fun screenContainsText(text: String): Boolean {
    val needle = text.trim()
    if (needle.isEmpty()) return false
    val root = rootInActiveWindow ?: return false
    if (root.findAccessibilityNodeInfosByText(needle).isNotEmpty()) return true
    return findNodeByContentDescription(root, needle) != null
  }

  suspend fun replayStepWithWait(
    step: RecordedStep,
    resolvedText: String?,
    onHighlightBounds: (Rect?) -> Unit,
    isPausedCheck: () -> Boolean,
  ): StepReplayResult {
    val deadlineMs = System.currentTimeMillis() + step.timeoutMs.coerceIn(1_000L, 60_000L)
    val targetText =
      if (step.kind == RecordedStepKind.WAIT_FOR_ELEMENT || step.kind == RecordedStepKind.IF_EXISTS_CLICK) {
        step.waitText.ifBlank { step.params["targetText"].orEmpty() }
      } else {
        step.params["targetText"].orEmpty()
      }
    val isSecret = step.isSecret || step.resolvedFieldType.isSecret

    // Wait for element to appear up to step.timeoutMs
    var matchedNode: AccessibilityNodeInfo? = null
    while (System.currentTimeMillis() < deadlineMs) {
      while (isPausedCheck()) {
        delay(150L)
      }
      val root = rootInActiveWindow
      if (root != null) {
        val activePkg = root.packageName?.toString().orEmpty()
        // Detect if the user closed the target app during replay
        if (
          step.packageName.isNotBlank() &&
            activePkg.isNotBlank() &&
            activePkg == packageName
        ) {
          onHighlightBounds(null)
          return StepReplayResult(
            succeeded = false,
            message = "Target app closed or moved to background",
          )
        }
        val candidates =
          findMatchingNodesForSelector(
            root = root,
            viewId = step.viewId,
            hint = step.hint,
            className = step.className,
            editableIndex = step.editableIndex,
            targetText = targetText,
            contentDesc = step.contentDescription,
          )
        if (candidates.isNotEmpty()) {
          matchedNode =
            if (step.kind == RecordedStepKind.INPUT_TEXT) {
              candidates.firstOrNull { it.isEditable } ?: candidates.first()
            } else {
              candidates.first()
            }
          break
        }
      }
      delay(250L)
    }

    if (matchedNode != null) {
      val bounds = Rect()
      matchedNode.getBoundsInScreen(bounds)
      if (!bounds.isEmpty) {
        onHighlightBounds(bounds)
        delay(220L)
      }

      return when (step.kind) {
        RecordedStepKind.WAIT_FOR_ELEMENT -> {
          onHighlightBounds(null)
          StepReplayResult(
            succeeded = true,
            message = "Element appeared: ${step.selectorSummary}",
          )
        }
        RecordedStepKind.INPUT_TEXT -> {
          val valueToType = resolvedText.orEmpty()
          if (valueToType.isEmpty()) {
            onHighlightBounds(null)
            return StepReplayResult(
              succeeded = false,
              message = "No value found for '${step.columnMapping.ifBlank { step.resolvedFieldType.label }}'",
            )
          }
          if (!matchedNode.isFocused) {
            matchedNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
          }
          val plainForTyping = SecretVault.decryptIfEncrypted(valueToType)
          if (plainForTyping.isEmpty()) {
            onHighlightBounds(null)
            return StepReplayResult(
              succeeded = false,
              message = "Unable to decrypt secret value for '${step.columnMapping.ifBlank { step.resolvedFieldType.label }}'",
            )
          }
          val args =
            Bundle().apply {
              putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, plainForTyping)
            }
          val ok = matchedNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
          val logVal = FieldTypeMapper.maskValue(valueToType, isSecret || SecretVault.isEncrypted(valueToType))
          onHighlightBounds(null)
          StepReplayResult(
            succeeded = ok,
            message =
              if (ok) "Set ${step.resolvedFieldType.label} = '$logVal'"
              else "Node rejected text input",
          )
        }
        RecordedStepKind.CLICK_TEXT, RecordedStepKind.TAP, RecordedStepKind.IF_EXISTS_CLICK -> {
          val ok =
            clickNodeOrClickableParent(matchedNode) ||
              (!bounds.isEmpty && performTap(bounds.centerX().toFloat(), bounds.centerY().toFloat(), 60L))
          onHighlightBounds(null)
          StepReplayResult(
            succeeded = if (step.kind == RecordedStepKind.IF_EXISTS_CLICK) true else ok,
            message =
              if (ok) "Clicked '${step.displayLabel}'"
              else if (step.kind == RecordedStepKind.IF_EXISTS_CLICK) "Optional element found but unclickable — skipped"
              else "Element could not be clicked",
          )
        }
        RecordedStepKind.LONG_PRESS -> {
          val dur = step.params["durationMs"]?.toLongOrNull() ?: 750L
          val ok = longClickNodeOrFallback(matchedNode, dur)
          onHighlightBounds(null)
          StepReplayResult(
            succeeded = ok,
            message = if (ok) "Long pressed '${step.displayLabel}'" else "Long press failed",
          )
        }
        RecordedStepKind.SWIPE -> {
          val sx = step.params["startX"]?.toFloatOrNull() ?: 540f
          val sy = step.params["startY"]?.toFloatOrNull() ?: 1400f
          val ex = step.params["endX"]?.toFloatOrNull() ?: 540f
          val ey = step.params["endY"]?.toFloatOrNull() ?: 600f
          val dur = step.params["durationMs"]?.toLongOrNull() ?: 320L
          val ok = performSwipe(sx, sy, ex, ey, dur)
          onHighlightBounds(null)
          StepReplayResult(
            succeeded = ok,
            usedFallbackCoords = true,
            message = if (ok) "Swiped screen" else "Swipe cancelled",
          )
        }
        RecordedStepKind.APP_SWITCH,
        RecordedStepKind.FIXED_DELAY,
        RecordedStepKind.PAUSE_FOR_USER,
        RecordedStepKind.SYSTEM_ACTION,
        RecordedStepKind.CLEAR_APP_DATA,
        RecordedStepKind.AIRPLANE_MODE,
        RecordedStepKind.WAIT_FOR_NETWORK,
        RecordedStepKind.WAIT_FOR_OTP -> {
          onHighlightBounds(null)
          StepReplayResult(succeeded = true, message = "${step.kind.title} handled")
        }
      }
    }

    // Optional step: do not block or fail when absent
    if (step.kind == RecordedStepKind.IF_EXISTS_CLICK) {
      onHighlightBounds(null)
      return StepReplayResult(
        succeeded = true,
        message = "Optional element absent — skipped",
      )
    }

    // Last-resort coordinate fallback when selector didn't match before timeout
    val fx = step.params["x"]?.toFloatOrNull()
    val fy = step.params["y"]?.toFloatOrNull()
    val fallbackRect = RecordedStep.decodeBounds(step.boundsHint)
    val tapX = fx ?: fallbackRect?.centerX()?.toFloat()
    val tapY = fy ?: fallbackRect?.centerY()?.toFloat()

    if (step.kind == RecordedStepKind.SWIPE) {
      val sx = step.params["startX"]?.toFloatOrNull() ?: 540f
      val sy = step.params["startY"]?.toFloatOrNull() ?: 1400f
      val ex = step.params["endX"]?.toFloatOrNull() ?: 540f
      val ey = step.params["endY"]?.toFloatOrNull() ?: 600f
      val dur = step.params["durationMs"]?.toLongOrNull() ?: 320L
      val ok = performSwipe(sx, sy, ex, ey, dur)
      onHighlightBounds(null)
      return StepReplayResult(
        succeeded = ok,
        usedFallbackCoords = true,
        message = if (ok) "Swiped via coordinates" else "Swipe cancelled",
      )
    }

    if (tapX != null && tapY != null) {
      if (fallbackRect != null) {
        onHighlightBounds(fallbackRect)
        delay(200L)
      }
      val ok =
        when (step.kind) {
          RecordedStepKind.LONG_PRESS ->
            performTap(tapX, tapY, step.params["durationMs"]?.toLongOrNull() ?: 750L)
          RecordedStepKind.TAP, RecordedStepKind.CLICK_TEXT ->
            performTap(tapX, tapY, 60L)
          RecordedStepKind.INPUT_TEXT -> {
            val tapped = performTap(tapX, tapY, 60L)
            if (tapped && !resolvedText.isNullOrEmpty()) {
              delay(250L)
              val plainForTyping = SecretVault.decryptIfEncrypted(resolvedText)
              val typed =
                if (plainForTyping.isNotEmpty()) inputTextIntoFocusedNode(plainForTyping) else false
              typed
            } else {
              false
            }
          }
          else -> false
        }
      onHighlightBounds(null)
      return StepReplayResult(
        succeeded = ok,
        usedFallbackCoords = true,
        message =
          if (ok) "Used fallback coords (${tapX.toInt()}, ${tapY.toInt()})"
          else "Selector not found within ${step.timeoutMs / 1000}s and fallback failed",
      )
    }

    onHighlightBounds(null)
    return StepReplayResult(
      succeeded = false,
      message = "Element not found within ${step.timeoutMs / 1000}s",
    )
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
    val capturedHint =
      runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
          source?.hintText?.toString()?.trim().orEmpty()
        } else {
          ""
        }
      }.getOrDefault("").ifBlank {
        runCatching {
          val lbl = source?.labeledBy
          (lbl?.text?.toString() ?: lbl?.contentDescription?.toString()).orEmpty().trim()
        }.getOrDefault("")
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
        ScreenCaptureMode.VIEW_ID -> viewId.isNotBlank() || text.isNotBlank() || capturedHint.isNotBlank() || !bounds.isEmpty
        ScreenCaptureMode.TEXT_CONTENT -> text.isNotBlank() || capturedHint.isNotBlank() || viewId.isNotBlank()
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
        hint = capturedHint,
      )
    _pendingCaptureMode.value = null
    _capturedTarget.value = target

    val summary =
      when (mode) {
        ScreenCaptureMode.IDENTIFY_IN_APP ->
          "$appLabel${if (text.isNotBlank()) " • $text" else ""}"
        ScreenCaptureMode.VIEW_ID ->
          viewId.ifBlank { capturedHint.ifBlank { text.ifBlank { "(${target.x}, ${target.y})" } } }
        ScreenCaptureMode.TEXT_CONTENT ->
          capturedHint.ifBlank { text.ifBlank { viewId.ifBlank { "(${target.x}, ${target.y})" } } }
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

  override fun onUnbind(intent: Intent?): Boolean {
    hudOverlayManager?.dismissAll()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    super.onDestroy()
    hudOverlayManager?.dismissAll()
    hudOverlayManager = null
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

  suspend fun performScroll(
    direction: String,
    distancePercent: Int = 55,
    durationMs: Long = 350L,
  ): Boolean {
    val metrics = resources.displayMetrics
    val w = metrics.widthPixels.toFloat().coerceAtLeast(360f)
    val h = metrics.heightPixels.toFloat().coerceAtLeast(640f)
    val frac = (distancePercent.coerceIn(15, 90) / 100f) / 2f
    val cx = w / 2f
    val cy = h / 2f
    val (sx, sy, ex, ey) =
      when (direction.uppercase()) {
        // Swipe finger down to scroll content up
        "UP" -> listOf(cx, (cy - h * frac).coerceAtLeast(80f), cx, (cy + h * frac).coerceAtMost(h - 80f))
        // Swipe finger right to scroll content left
        "LEFT" -> listOf((cx - w * frac).coerceAtLeast(40f), cy, (cx + w * frac).coerceAtMost(w - 40f), cy)
        // Swipe finger left to scroll content right
        "RIGHT" -> listOf((cx + w * frac).coerceAtMost(w - 40f), cy, (cx - w * frac).coerceAtLeast(40f), cy)
        // Default DOWN: swipe finger up to scroll content down
        else -> listOf(cx, (cy + h * frac).coerceAtMost(h - 80f), cx, (cy - h * frac).coerceAtLeast(80f))
      }
    return performSwipe(sx, sy, ex, ey, durationMs.coerceIn(100L, 3000L))
  }

  fun isTextVisible(needle: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val q = needle.trim()
    if (q.isEmpty()) return false
    if (root.findAccessibilityNodeInfosByText(q).isNotEmpty()) return true
    return findNodeByContentDescription(root, q) != null
  }

  fun getForegroundPackageName(): String = rootInActiveWindow?.packageName?.toString().orEmpty()

  fun collectAllVisibleText(maxChars: Int = 4_000): String {
    val root = rootInActiveWindow ?: return ""
    val sb = StringBuilder()
    fun walk(node: AccessibilityNodeInfo?) {
      if (node == null || sb.length >= maxChars) return
      val txt = node.text?.toString()?.trim()
      val desc = node.contentDescription?.toString()?.trim()
      if (!txt.isNullOrEmpty()) {
        if (sb.isNotEmpty()) sb.append('\n')
        sb.append(txt)
      } else if (!desc.isNullOrEmpty()) {
        if (sb.isNotEmpty()) sb.append('\n')
        sb.append(desc)
      }
      for (i in 0 until node.childCount) {
        walk(node.getChild(i))
      }
    }
    walk(root)
    return sb.toString().take(maxChars)
  }

  fun extractTextFromNode(query: String): String {
    val root = rootInActiveWindow ?: return ""
    val q = query.trim()
    if (q.isEmpty()) {
      val focused =
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
          ?: root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
      return focused?.text?.toString() ?: focused?.contentDescription?.toString().orEmpty()
    }
    val byId = runCatching { root.findAccessibilityNodeInfosByViewId(q) }.getOrDefault(emptyList())
    val match =
      byId.firstOrNull { !it.text.isNullOrBlank() || !it.contentDescription.isNullOrBlank() }
        ?: root.findAccessibilityNodeInfosByText(q).firstOrNull()
        ?: findNodeByContentDescription(root, q)
    return match?.text?.toString()?.takeIf { it.isNotBlank() }
      ?: match?.contentDescription?.toString().orEmpty()
  }

  fun selectAllInFocusedNode(): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused =
      root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        ?: root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        ?: return false
    val len = focused.text?.length ?: return false
    val args =
      android.os.Bundle().apply {
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
      }
    return focused.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
  }

  fun clearFocusedField(): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val args =
      android.os.Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
      }
    return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  fun dismissKeyboard(): Boolean {
    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
      softKeyboardController.showMode = SHOW_MODE_HIDDEN
      true
    } else {
      performGlobalAction(GLOBAL_ACTION_BACK)
    }
  }

  fun performBackspaceOrSpecialKey(keyName: String): Boolean {
    val root = rootInActiveWindow
    return when (keyName.uppercase()) {
      "ENTER" -> performPressEnter()
      "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
      "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
      "ESCAPE", "ESC" -> performGlobalAction(GLOBAL_ACTION_BACK)
      "TAB" -> {
        val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        focused.performAction(AccessibilityNodeInfo.ACTION_NEXT_HTML_ELEMENT) ||
          focused.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
      }
      "BACKSPACE", "DELETE" -> {
        val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val current = focused.text?.toString().orEmpty()
        if (current.isEmpty()) return true
        val args =
          android.os.Bundle().apply {
            putCharSequence(
              AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
              current.dropLast(1),
            )
          }
        focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
      }
      "SPACE" -> inputTextIntoFocusedNode(" ")
      "VOLUME_UP", "VOLUME_DOWN" -> {
        val am = getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val dir =
          if (keyName.equals("VOLUME_UP", ignoreCase = true)) android.media.AudioManager.ADJUST_RAISE
          else android.media.AudioManager.ADJUST_LOWER
        am.adjustVolume(dir, android.media.AudioManager.FLAG_SHOW_UI)
        true
      }
      else -> false
    }
  }

  suspend fun scrollUntilTextFound(
    targetText: String,
    direction: String = "DOWN",
    maxScrolls: Int = 8,
    clickWhenFound: Boolean = false,
  ): Pair<Boolean, String> {
    val q = targetText.trim()
    if (q.isEmpty()) return false to "Target text is empty"
    for (i in 0..maxScrolls.coerceIn(1, 30)) {
      if (isTextVisible(q)) {
        if (clickWhenFound) clickNodeByText(q)
        return true to
          if (clickWhenFound) "Found & clicked '$q' after $i scroll(s)"
          else "Found '$q' after $i scroll(s)"
      }
      if (i < maxScrolls) {
        performScroll(direction, distancePercent = 55, durationMs = 350L)
        delay(550L)
      }
    }
    return false to "'$q' not found after $maxScrolls scroll(s)"
  }

  suspend fun waitUntilTextGone(targetText: String, timeoutMs: Long = 10_000L): Boolean {
    val q = targetText.trim()
    if (q.isEmpty()) return true
    val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(1_000L, 120_000L)
    while (System.currentTimeMillis() < deadline) {
      if (!isTextVisible(q)) return true
      delay(300L)
    }
    return false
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

  /**
   * Finds an editable input field matching [placeholder] (hintText, contentDescription, labeledBy,
   * viewId tail, or rendered text) and injects [text].
   */
  fun inputTextByPlaceholder(placeholder: String, text: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val query = placeholder.trim()
    if (query.isEmpty()) return inputTextIntoFocusedNode(text)
    val qLower = query.lowercase()
    val editableNodes = mutableListOf<AccessibilityNodeInfo>()
    collectEditableNodes(root, editableNodes)
    if (editableNodes.isEmpty()) return false

    val scored =
      editableNodes.mapNotNull { node ->
        val candidates = readPlaceholderCandidates(node)
        val viewIdTail = node.viewIdResourceName?.substringAfterLast('/').orEmpty().lowercase()
        val score =
          when {
            candidates.any { it.equals(query, ignoreCase = true) } -> 100
            viewIdTail == qLower -> 90
            candidates.any { it.lowercase().contains(qLower) } -> 75
            candidates.any { it.isNotEmpty() && qLower.contains(it.lowercase()) } -> 60
            viewIdTail.isNotEmpty() && viewIdTail.contains(qLower) -> 50
            else -> 0
          }
        if (score > 0) node to score else null
      }.maxByOrNull { it.second }?.first ?: return false

    return setTextOnEditableNode(scored, text)
  }

  /**
   * Scans all editable inputs on the active screen and fills every one whose placeholder/hint
   * matches a column or field from My Data. Decrypts secrets strictly right before injection and
   * returns only matched labels (never secret values).
   */
  fun fillAllFieldsFromMyData(entries: List<MyDataFieldPair>): Pair<Int, List<String>> {
    val root = rootInActiveWindow ?: return 0 to emptyList()
    if (entries.isEmpty()) return 0 to emptyList()
    val editableNodes = mutableListOf<AccessibilityNodeInfo>()
    collectEditableNodes(root, editableNodes)
    if (editableNodes.isEmpty()) return 0 to emptyList()

    val filledLabels = mutableListOf<String>()
    val usedFieldKeys = mutableSetOf<String>()
    for (node in editableNodes) {
      val candidates = readPlaceholderCandidates(node)
      val viewId = node.viewIdResourceName.orEmpty()
      val match =
        MyDataFillHelper.matchFieldForPlaceholder(
          placeholderCandidates = candidates,
          fields = entries.filterNot { it.label in usedFieldKeys },
          viewId = viewId,
          isPasswordNode = node.isPassword,
        ) ?: continue
      val plain = SecretVault.decryptIfEncrypted(match.rawValue)
      if (setTextOnEditableNode(node, plain)) {
        filledLabels += match.label
        usedFieldKeys += match.label
      }
    }
    return filledLabels.size to filledLabels
  }

  private fun setTextOnEditableNode(node: AccessibilityNodeInfo, text: String): Boolean {
    if (!node.isFocused) {
      node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
      if (!node.isFocused) {
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
    }
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  private fun readPlaceholderCandidates(node: AccessibilityNodeInfo): List<String> {
    val hint =
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        node.hintText?.toString()?.trim().orEmpty()
      } else {
        ""
      }
    val desc = node.contentDescription?.toString()?.trim().orEmpty()
    val labeled =
      runCatching {
        val lbl = node.labeledBy
        (lbl?.text?.toString() ?: lbl?.contentDescription?.toString()).orEmpty().trim()
      }.getOrDefault("")
    val text = node.text?.toString()?.trim().orEmpty()
    return listOf(hint, desc, labeled, text).filter { it.isNotEmpty() }.distinct()
  }

  private fun collectEditableNodes(
    node: AccessibilityNodeInfo?,
    out: MutableList<AccessibilityNodeInfo>,
    depth: Int = 0,
  ) {
    if (node == null || depth > 24 || out.size >= 40) return
    val classLower = node.className?.toString().orEmpty().lowercase()
    val looksEditable =
      node.isEditable ||
        classLower.contains("edittext") ||
        classLower.contains("autocompletetextview")
    if (looksEditable) {
      out += node
      return
    }
    for (i in 0 until node.childCount) {
      collectEditableNodes(node.getChild(i), out, depth + 1)
    }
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

  suspend fun clearAppDataViaAccessibility(targetPackage: String): Pair<Boolean, String> {
    if (!ShizukuBridge.isValidPackageName(targetPackage)) {
      return false to "Invalid package name '$targetPackage'"
    }
    val intent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", targetPackage, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    val launched = runCatching { startActivity(intent) }.isSuccess
    if (!launched) return false to "Could not open App Info for $targetPackage"

    val storageLabels =
      listOf("Storage & cache", "Storage usage", "Storage", "Almacenamiento", "Stockage", "Speicher")
    val clearLabels =
      listOf(
        "Clear storage",
        "Clear data",
        "Clear all data",
        "Manage storage",
        "Manage space",
        "Borrar almacenamiento",
        "Borrar datos",
        "Effacer le stockage",
        "Daten löschen",
      )
    val confirmLabels =
      listOf("OK", "Delete", "Clear", "Confirm", "Yes", "Aceptar", "Eliminar", "Supprimer", "Löschen")

    delay(900L)
    val openedStorage = waitAndClickAnyLabel(storageLabels, timeoutMs = 4_000L)
    if (!openedStorage) {
      return false to "Could not find Storage section in App Info for $targetPackage"
    }
    delay(700L)
    val clickedClear = waitAndClickAnyLabel(clearLabels, timeoutMs = 4_000L)
    if (!clickedClear) {
      return false to "Could not find Clear storage/data button for $targetPackage"
    }
    delay(550L)
    waitAndClickAnyLabel(confirmLabels, timeoutMs = 3_000L)
    delay(700L)

    // Verify cleared state by checking for 0 B or disabled/absent Clear button
    val root = rootInActiveWindow
    val verifiedZero =
      root != null &&
        (root.findAccessibilityNodeInfosByText("0 B").isNotEmpty() ||
          root.findAccessibilityNodeInfosByText("0.00 B").isNotEmpty() ||
          root.findAccessibilityNodeInfosByText("0 KB").isNotEmpty())
    val clearStillEnabled =
      root != null &&
        clearLabels.any { lbl ->
          root.findAccessibilityNodeInfosByText(lbl).any { it.isEnabled && it.isClickable }
        }
    performGlobalAction(GLOBAL_ACTION_BACK)
    return if (verifiedZero || !clearStillEnabled) {
      true to "Cleared app data for $targetPackage via Settings"
    } else {
      false to "Clear data confirmation sent, but could not verify storage reset to 0 B"
    }
  }

  suspend fun toggleAirplaneModeViaQuickSettings(@Suppress("UNUSED_PARAMETER") enabled: Boolean): Pair<Boolean, String> {
    val opened = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
    if (!opened) return false to "Could not open Quick Settings panel"
    delay(650L)
    val tileLabels =
      listOf("Airplane mode", "Aeroplane mode", "Flight mode", "Modo avión", "Mode avion", "Flugmodus")
    val clicked = waitAndClickAnyLabel(tileLabels, timeoutMs = 3_500L)
    delay(300L)
    performGlobalAction(GLOBAL_ACTION_BACK)
    return if (clicked) {
      true to "Toggled Airplane mode tile"
    } else {
      false to "Airplane mode tile not found in Quick Settings"
    }
  }

  private suspend fun waitAndClickAnyLabel(labels: List<String>, timeoutMs: Long): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      val root = rootInActiveWindow
      if (root != null) {
        for (lbl in labels) {
          val matches = root.findAccessibilityNodeInfosByText(lbl)
          for (node in matches) {
            val nodeText = node.text?.toString().orEmpty()
            val nodeDesc = node.contentDescription?.toString().orEmpty()
            if (nodeText.contains(lbl, ignoreCase = true) || nodeDesc.contains(lbl, ignoreCase = true)) {
              if (clickNodeOrClickableParent(node) || node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
              }
            }
          }
          val byDesc = findNodeByContentDescription(root, lbl)
          if (byDesc != null && (clickNodeOrClickableParent(byDesc) || byDesc.performAction(AccessibilityNodeInfo.ACTION_CLICK))) {
            return true
          }
        }
      }
      delay(250L)
    }
    return false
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
    val hint: String = "",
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

    suspend fun waitForInstance(timeoutMs: Long = 10_000L): PulseAccessibilityService? {
      instance?.let { return it }
      val deadlineMs = System.currentTimeMillis() + timeoutMs.coerceIn(500L, 30_000L)
      while (System.currentTimeMillis() < deadlineMs) {
        instance?.let { return it }
        delay(200L)
      }
      return instance
    }

    fun launchAppAndRecord(
      context: Context,
      targetPackage: String,
      recorder: ActionRecorderEngine,
    ): Boolean {
      val service = instance ?: return false
      if (context.packageManager.getLaunchIntentForPackage(targetPackage) == null) return false
      recorder.startRecording(clearPrevious = false, targetPackage = targetPackage)
      service.showRecordingHud()
      return service.launchPackage(targetPackage)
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
