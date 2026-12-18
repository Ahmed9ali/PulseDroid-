package com.example.engine

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus(val label: String) {
  NOT_INSTALLED("Not Installed"),
  NOT_RUNNING("Not Running"),
  PERMISSION_NEEDED("Permission Needed"),
  READY("Running & Authorized"),
}

enum class ClearDataBackend(val label: String, val summary: String) {
  SHIZUKU("Shizuku", "Runs pm clear directly via Shizuku privileged shell"),
  ACCESSIBILITY_FALLBACK(
    "Accessibility Fallback",
    "Opens App Info → Storage → Clear data using UI automation",
  ),
  UNAVAILABLE(
    "Unavailable",
    "Enable Shizuku or PulseDroid Accessibility Service to clear app data",
  ),
}

data class ShizukuCommandResult(
  val succeeded: Boolean,
  val exitCode: Int = -1,
  val output: String = "",
  val error: String = "",
)

/**
 * Safe bridge around the Shizuku API (dev.rikka.shizuku:api).
 * Uses argument-array execution and strict package-name validation — no shell string interpolation.
 */
object ShizukuBridge {
  const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
  const val PERMISSION_REQUEST_CODE = 7401

  private val VALID_PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

  fun isValidPackageName(packageName: String): Boolean =
    VALID_PACKAGE_REGEX.matches(packageName.trim())

  fun isInstalled(context: Context): Boolean =
    runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
      }
      .getOrDefault(false)

  fun getStatus(context: Context): ShizukuStatus {
    val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    if (!binderAlive) {
      return if (isInstalled(context)) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
    }
    val granted =
      runCatching {
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)
    return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_NEEDED
  }

  fun isReady(): Boolean {
    return runCatching {
        Shizuku.pingBinder() &&
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
      }
      .getOrDefault(false)
  }

  fun activeClearBackend(context: Context): ClearDataBackend {
    if (getStatus(context) == ShizukuStatus.READY) return ClearDataBackend.SHIZUKU
    if (PulseAccessibilityService.isEnabledInSettings(context)) {
      return ClearDataBackend.ACCESSIBILITY_FALLBACK
    }
    return ClearDataBackend.UNAVAILABLE
  }

  fun requestPermission(onResult: ((Boolean) -> Unit)? = null): Boolean {
    return runCatching {
        if (!Shizuku.pingBinder()) return false
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
          onResult?.invoke(true)
          return true
        }
        if (onResult != null) {
          val listener =
            object : Shizuku.OnRequestPermissionResultListener {
              override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode == PERMISSION_REQUEST_CODE) {
                  runCatching { Shizuku.removeRequestPermissionResultListener(this) }
                  onResult(grantResult == PackageManager.PERMISSION_GRANTED)
                }
              }
            }
          Shizuku.addRequestPermissionResultListener(listener)
        }
        Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        true
      }
      .getOrDefault(false)
  }

  suspend fun clearAppData(packageName: String): ShizukuCommandResult {
    val cleanPkg = packageName.trim()
    if (!isValidPackageName(cleanPkg)) {
      return ShizukuCommandResult(
        succeeded = false,
        error = "Invalid package name '$cleanPkg'",
      )
    }
    return runArgs(arrayOf("pm", "clear", cleanPkg))
  }

  suspend fun setAirplaneMode(enabled: Boolean): ShizukuCommandResult {
    val arg = if (enabled) "enable" else "disable"
    return runArgs(arrayOf("cmd", "connectivity", "airplane-mode", arg))
  }

  suspend fun runArgs(
    command: Array<String>,
    timeoutMs: Long = 10_000L,
  ): ShizukuCommandResult =
    withContext(Dispatchers.IO) {
      if (!isReady()) {
        return@withContext ShizukuCommandResult(
          succeeded = false,
          error = "Shizuku is not running or permission is not granted",
        )
      }
      val result =
        withTimeoutOrNull(timeoutMs) {
          runCatching {
              val method =
                Shizuku::class.java.getDeclaredMethod(
                  "newProcess",
                  Array<String>::class.java,
                  Array<String>::class.java,
                  String::class.java,
                )
              method.isAccessible = true
              val process = method.invoke(null, command, null, null) as Process
              val stdout = process.inputStream.bufferedReader().use { it.readText().trim() }
              val stderr = process.errorStream.bufferedReader().use { it.readText().trim() }
              val code = process.waitFor()
              ShizukuCommandResult(
                succeeded = code == 0,
                exitCode = code,
                output = stdout,
                error = stderr,
              )
            }
            .getOrElse { err ->
              ShizukuCommandResult(
                succeeded = false,
                error = err.message ?: "Shizuku command failed",
              )
            }
        }
      result
        ?: ShizukuCommandResult(
          succeeded = false,
          error = "Shizuku command timed out after ${timeoutMs / 1000}s",
        )
    }
}
