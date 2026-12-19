package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * On-device OCR helper backed by ML Kit Latin Text Recognition and AccessibilityService.takeScreenshot
 * (Android 11+ / API 30+). Falls back cleanly to Accessibility node text when screenshot capture is
 * unavailable or returns blank.
 */
object ScreenOcrHelper {

  private val screenshotExecutor = Executors.newSingleThreadExecutor()

  suspend fun readScreenText(
    service: PulseAccessibilityService,
    mode: String = "AUTO",
  ): Pair<String, String> {
    val forceAccessibilityOnly = mode.equals("ACCESSIBILITY", ignoreCase = true)
    if (!forceAccessibilityOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bitmap = captureScreenshotBitmap(service)
      if (bitmap != null) {
        try {
          val ocrText = runMlKitOcr(bitmap)
          if (ocrText.isNotBlank()) {
            return ocrText to "OCR"
          }
        } finally {
          runCatching { bitmap.recycle() }
        }
      }
    }
    val nodeText = service.collectAllVisibleText()
    return nodeText to "Accessibility"
  }

  private suspend fun captureScreenshotBitmap(service: PulseAccessibilityService): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    return withTimeoutOrNull(4_000L) {
      suspendCancellableCoroutine { cont ->
        runCatching {
          service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            screenshotExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
              override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                val hwBuffer = result.hardwareBuffer
                val bmp =
                  runCatching {
                    val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, result.colorSpace)
                    val soft = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                    wrapped?.recycle()
                    soft
                  }.getOrNull()
                runCatching { hwBuffer.close() }
                if (cont.isActive) cont.resume(bmp)
              }

              override fun onFailure(errorCode: Int) {
                if (cont.isActive) cont.resume(null)
              }
            },
          )
        }.onFailure {
          if (cont.isActive) cont.resume(null)
        }
      }
    }
  }

  private suspend fun runMlKitOcr(bitmap: Bitmap): String =
    withContext(Dispatchers.Default) {
      withTimeoutOrNull(6_000L) {
        suspendCancellableCoroutine { cont ->
          val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
          val image = InputImage.fromBitmap(bitmap, 0)
          recognizer
            .process(image)
            .addOnSuccessListener { result ->
              val text = result.text.trim()
              runCatching { recognizer.close() }
              if (cont.isActive) cont.resume(text)
            }
            .addOnFailureListener {
              runCatching { recognizer.close() }
              if (cont.isActive) cont.resume("")
            }
        }
      }.orEmpty()
    }
}
