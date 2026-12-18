package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.preferences.ThemeMode
import com.example.ui.components.AutomationHud
import com.example.ui.theme.PulseMacroTheme
import kotlin.math.roundToInt

/**
 * Manages the TYPE_ACCESSIBILITY_OVERLAY floating HUD window and the non-touchable
 * element-highlight box overlay hosted inside [PulseAccessibilityService].
 *
 * Sets [LifecycleOwner], [ViewModelStoreOwner], and [SavedStateRegistryOwner] manually
 * on the ComposeView so Compose runs safely inside an AccessibilityService context.
 */
class RecorderHudOverlayManager(
  private val service: AccessibilityService,
  private val recorder: ActionRecorderEngine,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val windowManager =
    service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

  private var hudComposeView: ComposeView? = null
  private var hudParams: WindowManager.LayoutParams? = null
  private var lifecycleOwner: OverlayComposeOwner? = null

  private var highlightView: HighlightBoxView? = null
  private var highlightParams: WindowManager.LayoutParams? = null

  private var isDockedTop by mutableStateOf(true)
  private var isCollapsed by mutableStateOf(false)

  fun showHud() {
    runOnMain {
      if (hudComposeView != null) return@runOnMain

      val owner = OverlayComposeOwner().also { it.start() }
      lifecycleOwner = owner

      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = if (isDockedTop) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
          x = 0
          y = dpToPx(if (isDockedTop) 44 else 28)
        }
      hudParams = params

      val view =
        ComposeView(service).apply {
          setViewTreeLifecycleOwner(owner)
          setViewTreeViewModelStoreOwner(owner)
          setViewTreeSavedStateRegistryOwner(owner)
          setContent {
            val phase by recorder.phase.collectAsStateWithLifecycle()
            val isPaused by recorder.isPaused.collectAsStateWithLifecycle()
            val steps by recorder.recordedSteps.collectAsStateWithLifecycle()
            val playbackCursor by recorder.playbackCursor.collectAsStateWithLifecycle()
            val replayFailure by recorder.replayFailure.collectAsStateWithLifecycle()
            val repickStepId by recorder.repickStepId.collectAsStateWithLifecycle()
            val rowProgressText by recorder.rowProgressText.collectAsStateWithLifecycle()
            val isWaitingForUser by recorder.isWaitingForUser.collectAsStateWithLifecycle()
            val userPauseMessage by recorder.userPauseMessage.collectAsStateWithLifecycle()

            PulseMacroTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
              AutomationHud(
                phase = phase,
                isPaused = isPaused,
                steps = steps,
                playbackCursor = playbackCursor,
                replayFailure = replayFailure,
                repickStepId = repickStepId,
                isDockedTop = isDockedTop,
                isCollapsed = isCollapsed,
                onToggleDockPosition = { toggleDockPosition() },
                onToggleCollapse = { toggleCollapse() },
                onCancel = {
                  recorder.cancelRecording()
                  hideHighlight()
                  hideHud()
                },
                onTogglePause = { recorder.togglePause() },
                onStopAndSave = {
                  recorder.beginSaving()
                  hideHighlight()
                  hideHud()
                  openPulseDroid()
                },
                onStopReplay = {
                  recorder.stopReplay()
                  hideHighlight()
                  hideHud()
                },
                onDeleteStep = { recorder.removeStep(it) },
                onAssignFieldType = { stepId, fieldType, customName, fixedVal ->
                  recorder.assignFieldType(stepId, fieldType, customName, fixedVal)
                },
                onRequestRepick = { stepId -> recorder.beginRepickStep(stepId) },
                onCancelRepick = { recorder.cancelRepickStep() },
                onDismissFailure = {
                  recorder.clearReplayFailure()
                  hideHighlight()
                  hideHud()
                },
                onOpenApp = {
                  hideHighlight()
                  hideHud()
                  openPulseDroid()
                },
                onDragDelta = { dx, dy -> dragBy(dx, dy) },
                onModalVisibilityChange = { modalOpen -> setFocusable(modalOpen) },
                rowProgressText = rowProgressText,
                isWaitingForUser = isWaitingForUser,
                userPauseMessage = userPauseMessage,
                onContinueUserPause = { recorder.continueFromUserPause() },
              )
            }
          }
        }

      hudComposeView = view
      runCatching {
        windowManager.addView(view, params)
      }.onFailure {
        owner.destroy()
        lifecycleOwner = null
        hudComposeView = null
        hudParams = null
      }
    }
  }

  fun hideHud() {
    runOnMain {
      val view = hudComposeView ?: return@runOnMain
      hudComposeView = null
      hudParams = null
      runCatching { windowManager.removeViewImmediate(view) }
      lifecycleOwner?.destroy()
      lifecycleOwner = null
    }
  }

  fun highlightBounds(rect: Rect?) {
    runOnMain {
      if (rect == null || rect.isEmpty) {
        hideHighlightInternal()
        return@runOnMain
      }
      if (highlightView == null) {
        val params =
          WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
              WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
              WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
              WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
          ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
          }
        val boxView = HighlightBoxView(service)
        highlightParams = params
        highlightView = boxView
        runCatching { windowManager.addView(boxView, params) }
      }
      highlightView?.setTargetRect(rect)
    }
  }

  fun hideHighlight() {
    runOnMain { hideHighlightInternal() }
  }

  private fun hideHighlightInternal() {
    val view = highlightView ?: return
    highlightView = null
    highlightParams = null
    runCatching { windowManager.removeViewImmediate(view) }
  }

  fun dismissAll() {
    hideHighlight()
    hideHud()
  }

  private fun toggleDockPosition() {
    isDockedTop = !isDockedTop
    val view = hudComposeView ?: return
    val params = hudParams ?: return
    params.gravity =
      if (isDockedTop) Gravity.TOP or Gravity.CENTER_HORIZONTAL
      else Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    params.x = 0
    params.y = dpToPx(if (isDockedTop) 44 else 28)
    runCatching { windowManager.updateViewLayout(view, params) }
  }

  private fun toggleCollapse() {
    isCollapsed = !isCollapsed
    val view = hudComposeView ?: return
    val params = hudParams ?: return
    if (isCollapsed) {
      params.width = WindowManager.LayoutParams.WRAP_CONTENT
      params.height = WindowManager.LayoutParams.WRAP_CONTENT
      params.gravity = Gravity.TOP or Gravity.END
      params.x = dpToPx(12)
      params.y = dpToPx(120)
    } else {
      params.width = WindowManager.LayoutParams.MATCH_PARENT
      params.height = WindowManager.LayoutParams.WRAP_CONTENT
      params.gravity =
        if (isDockedTop) Gravity.TOP or Gravity.CENTER_HORIZONTAL
        else Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
      params.x = 0
      params.y = dpToPx(if (isDockedTop) 44 else 28)
    }
    runCatching { windowManager.updateViewLayout(view, params) }
  }

  private fun dragBy(dx: Float, dy: Float) {
    val view = hudComposeView ?: return
    val params = hudParams ?: return
    val isRightGravity = (params.gravity and Gravity.END) == Gravity.END
    val isBottomGravity = (params.gravity and Gravity.BOTTOM) == Gravity.BOTTOM
    params.x += (if (isRightGravity) -dx else dx).roundToInt()
    params.y += (if (isBottomGravity) -dy else dy).roundToInt()
    params.y = params.y.coerceAtLeast(0)
    runCatching { windowManager.updateViewLayout(view, params) }
  }

  private fun setFocusable(focusable: Boolean) {
    val view = hudComposeView ?: return
    val params = hudParams ?: return
    params.flags =
      if (focusable) {
        params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
      } else {
        params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
      }
    runCatching { windowManager.updateViewLayout(view, params) }
  }

  private fun openPulseDroid() {
    val intent =
      Intent(service, MainActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
      }
    runCatching { service.startActivity(intent) }
  }

  private fun dpToPx(dp: Int): Int =
    (dp * service.resources.displayMetrics.density).roundToInt()

  private fun runOnMain(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) block()
    else mainHandler.post(block)
  }

  private class OverlayComposeOwner :
    LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
      get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
      get() = store

    override val savedStateRegistry: SavedStateRegistry
      get() = savedStateController.savedStateRegistry

    fun start() {
      savedStateController.performRestore(null)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
      store.clear()
    }
  }

  private class HighlightBoxView(context: Context) : View(context) {
    private val targetRect = RectF()
    private val strokePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * context.resources.displayMetrics.density
        color = Color.parseColor("#6750A4")
      }
    private val fillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2A6750A4")
      }
    private val cornerRadius = 10f * context.resources.displayMetrics.density

    fun setTargetRect(rect: Rect) {
      targetRect.set(rect)
      invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      if (!targetRect.isEmpty) {
        canvas.drawRoundRect(targetRect, cornerRadius, cornerRadius, fillPaint)
        canvas.drawRoundRect(targetRect, cornerRadius, cornerRadius, strokePaint)
      }
    }
  }
}
