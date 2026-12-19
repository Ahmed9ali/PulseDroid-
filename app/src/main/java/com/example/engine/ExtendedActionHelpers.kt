package com.example.engine

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

object ExtendedActionHelpers {

  private val varPattern = Regex("""\{\{([A-Za-z0-9_.-]+)\}\}""")

  /** Substitutes `{{varName}}` placeholders with live runtime or global variable values. */
  fun interpolateVariables(template: String, vars: Map<String, String>): String {
    if (vars.isEmpty() || !template.contains("{{")) return template
    return varPattern.replace(template) { match ->
      val key = match.groupValues[1]
      vars[key] ?: match.value
    }
  }

  /**
   * Computes a variable transformation for [SET_VARIABLE].
   * Supported [op]: `SET`, `ADD`, `SUB`, `MUL`, `DIV`, `APPEND`, `REPLACE`, `UPPER`, `LOWER`, `TRIM`, `REGEX`.
   */
  fun applyVariableOperation(
    currentValue: String,
    op: String,
    operandA: String,
    operandB: String = "",
  ): String {
    return when (op.uppercase()) {
      "ADD" -> formatNum((currentValue.toDoubleOrNull() ?: 0.0) + (operandA.toDoubleOrNull() ?: 0.0))
      "SUB" -> formatNum((currentValue.toDoubleOrNull() ?: 0.0) - (operandA.toDoubleOrNull() ?: 0.0))
      "MUL" -> formatNum((currentValue.toDoubleOrNull() ?: 0.0) * (operandA.toDoubleOrNull() ?: 1.0))
      "DIV" -> {
        val divisor = operandA.toDoubleOrNull() ?: 1.0
        if (divisor == 0.0) currentValue else formatNum((currentValue.toDoubleOrNull() ?: 0.0) / divisor)
      }
      "APPEND" -> currentValue + operandA
      "REPLACE" -> currentValue.replace(operandA, operandB)
      "UPPER" -> currentValue.uppercase()
      "LOWER" -> currentValue.lowercase()
      "TRIM" -> currentValue.trim()
      "REGEX" -> {
        runCatching {
          val m = Regex(operandA).find(currentValue)
          m?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: m?.value.orEmpty()
        }.getOrDefault("")
      }
      else -> operandA
    }
  }

  private fun formatNum(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

  /**
   * Evaluates an [IF_CONDITION] predicate against screen state, system state, or variables.
   */
  fun evaluateCondition(
    conditionType: String,
    operandA: String,
    operandB: String,
    vars: Map<String, String>,
    executor: SystemActionExecutor,
  ): Boolean {
    val service = PulseAccessibilityService.instance
    val a = interpolateVariables(operandA, vars)
    val b = interpolateVariables(operandB, vars)
    return when (conditionType.uppercase()) {
      "TEXT_VISIBLE" -> service?.isTextVisible(a) == true
      "TEXT_NOT_VISIBLE" -> service?.isTextVisible(a) != true
      "APP_OPEN" -> {
        val fg = service?.getForegroundPackageName().orEmpty()
        a.isNotBlank() && fg.contains(a, ignoreCase = true)
      }
      "VAR_EQUALS" -> (vars[operandA] ?: "").equals(b, ignoreCase = true)
      "VAR_CONTAINS" -> (vars[operandA] ?: "").contains(b, ignoreCase = true)
      "VAR_GT" -> (vars[operandA]?.toDoubleOrNull() ?: 0.0) > (b.toDoubleOrNull() ?: 0.0)
      "VAR_LT" -> (vars[operandA]?.toDoubleOrNull() ?: 0.0) < (b.toDoubleOrNull() ?: 0.0)
      "WIFI_ON" -> executor.isNetworkConnected()
      "BATTERY_BELOW" -> executor.getBatteryPercent() <= (b.toIntOrNull() ?: a.toIntOrNull() ?: 20)
      "BATTERY_ABOVE" -> executor.getBatteryPercent() >= (b.toIntOrNull() ?: a.toIntOrNull() ?: 80)
      "CHARGING" -> executor.isCharging()
      else -> false
    }
  }

  /**
   * Resolves a safe file strictly inside `filesDir/macros/` to avoid broad storage permissions
   * and block directory traversal attempts.
   */
  fun resolveSafeMacroFile(filesDir: File, rawFileName: String): File? {
    val cleaned = rawFileName.trim().replace('\\', '/')
    if (cleaned.isEmpty() || cleaned.contains("..") || cleaned.startsWith("/")) return null
    val root = File(filesDir, "macros").apply { mkdirs() }
    val target = File(root, cleaned).canonicalFile
    return if (target.path.startsWith(root.canonicalPath + File.separator)) target else null
  }

  fun performFileOperation(
    context: Context,
    mode: String,
    fileName: String,
    content: String,
  ): Pair<Boolean, String> {
    val file = resolveSafeMacroFile(context.filesDir, fileName)
      ?: return false to "Invalid file name (must be relative, e.g. notes.txt)"
    return runCatching {
      file.parentFile?.mkdirs()
      when (mode.uppercase()) {
        "READ" -> {
          if (!file.exists()) return false to "File not found: ${file.name}"
          true to file.readText(Charsets.UTF_8)
        }
        "APPEND" -> {
          file.appendText(content, Charsets.UTF_8)
          true to "Appended ${content.length} chars to ${file.name}"
        }
        else -> {
          file.writeText(content, Charsets.UTF_8)
          true to "Wrote ${content.length} chars to ${file.name}"
        }
      }
    }.getOrElse { false to "File error: ${it.message}" }
  }

  suspend fun httpRequest(
    client: OkHttpClient,
    method: String,
    url: String,
    headersRaw: String,
    bodyText: String,
  ): Triple<Boolean, Int, String> =
    withContext(Dispatchers.IO) {
      val safeUrl = url.trim()
      if (!safeUrl.startsWith("http://") && !safeUrl.startsWith("https://")) {
        return@withContext Triple(false, 0, "Invalid URL (must start with http:// or https://)")
      }
      runCatching {
        val upperMethod = method.uppercase().ifBlank { "POST" }
        val builder = Request.Builder().url(safeUrl)
        var contentType = "application/json; charset=utf-8"
        headersRaw.lineSequence().forEach { line ->
          val idx = line.indexOf(':')
          if (idx > 0) {
            val k = line.substring(0, idx).trim()
            val v = line.substring(idx + 1).trim()
            if (k.isNotEmpty()) {
              builder.header(k, v)
              if (k.equals("Content-Type", ignoreCase = true)) contentType = v
            }
          }
        }
        val reqBody =
          if (upperMethod == "GET" || upperMethod == "HEAD") null
          else bodyText.toRequestBody(contentType.toMediaTypeOrNull())
        builder.method(upperMethod, reqBody)
        client.newCall(builder.build()).execute().use { resp ->
          val respText = resp.body?.string().orEmpty()
          Triple(resp.isSuccessful, resp.code, respText)
        }
      }.getOrElse { Triple(false, 0, "HTTP error: ${it.message}") }
    }

  fun dispatchMediaKey(context: Context, command: String): ActionOutcome {
    val keyCode =
      when (command.uppercase()) {
        "PLAY" -> KeyEvent.KEYCODE_MEDIA_PLAY
        "PAUSE" -> KeyEvent.KEYCODE_MEDIA_PAUSE
        "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
        "PREVIOUS", "PREV" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
        else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
      }
    return runCatching {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      val now = SystemClock.uptimeMillis()
      am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
      am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
      ActionOutcome(executed = true, message = "Media key: $command")
    }.getOrElse {
      ActionOutcome(executed = false, partialWarning = true, message = "Media control failed: ${it.message}")
    }
  }

  fun openUrlOrIntent(context: Context, rawUri: String): ActionOutcome {
    val trimmed = rawUri.trim()
    if (trimmed.isEmpty()) return ActionOutcome(executed = false, message = "URL / URI is empty")
    return runCatching {
      val intent =
        if (trimmed.startsWith("intent:", ignoreCase = true)) {
          Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            component = null
            selector = null
          }
        } else {
          Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
        }
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
      ActionOutcome(executed = true, message = "Opened $trimmed")
    }.getOrElse {
      ActionOutcome(executed = false, partialWarning = true, message = "Cannot open URI: ${it.message}")
    }
  }

  fun launchShareOrSend(
    context: Context,
    mode: String,
    target: String,
    subject: String,
    body: String,
  ): ActionOutcome =
    runCatching {
      val intent =
        when (mode.uppercase()) {
          "EMAIL" ->
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(target)}")).apply {
              putExtra(Intent.EXTRA_SUBJECT, subject)
              putExtra(Intent.EXTRA_TEXT, body)
            }
          "SMS" ->
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(target)}")).apply {
              putExtra("sms_body", body)
            }
          "DIAL" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(target)}"))
          else ->
            Intent.createChooser(
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body.ifBlank { target })
              },
              "Share",
            )
        }
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
      ActionOutcome(executed = true, message = "Launched $mode intent")
    }.getOrElse {
      ActionOutcome(executed = false, partialWarning = true, message = "Intent failed: ${it.message}")
    }

  suspend fun forceStopApp(context: Context, packageName: String): ActionOutcome {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return ActionOutcome(executed = false, message = "Package name is empty")
    if (!ShizukuBridge.isValidPackageName(pkg)) {
      return ActionOutcome(executed = false, message = "Invalid package name '$pkg'")
    }
    if (ShizukuBridge.getStatus(context) == ShizukuStatus.READY) {
      val res = ShizukuBridge.runArgs(arrayOf("am", "force-stop", pkg))
      if (res.succeeded) {
        return ActionOutcome(executed = true, message = "Force-stopped $pkg via Shizuku")
      }
    }
    return runCatching {
      val intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.parse("package:$pkg")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
      val service = PulseAccessibilityService.instance
      if (service != null) {
        kotlinx.coroutines.delay(500L)
        val clicked =
          listOf("Force stop", "Stop").any { service.clickNodeByText(it) }
        if (clicked) {
          kotlinx.coroutines.delay(350L)
          listOf("OK", "Force stop", "Confirm").any { service.clickNodeByText(it) }
          return ActionOutcome(executed = true, message = "Force-stopped $pkg via Accessibility")
        }
      }
      ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Opened App Info for $pkg — grant Shizuku or tap Force stop",
      )
    }.getOrElse {
      ActionOutcome(executed = false, partialWarning = true, message = "Force stop failed: ${it.message}")
    }
  }

  suspend fun toggleDeviceSetting(
    context: Context,
    toggle: String,
    enabled: Boolean,
  ): ActionOutcome {
    val upper = toggle.uppercase()
    val stateWord = if (enabled) "enable" else "disable"
    if (ShizukuBridge.getStatus(context) == ShizukuStatus.READY) {
      val args =
        when (upper) {
          "WIFI" -> arrayOf("svc", "wifi", stateWord)
          "MOBILE_DATA", "DATA" -> arrayOf("svc", "data", stateWord)
          "BLUETOOTH" -> arrayOf("svc", "bluetooth", stateWord)
          "LOCATION" -> arrayOf("settings", "put", "secure", "location_mode", if (enabled) "3" else "0")
          "DARK_MODE" -> arrayOf("cmd", "uimode", "night", if (enabled) "yes" else "no")
          else -> null
        }
      if (args != null) {
        val res = ShizukuBridge.runArgs(args)
        if (res.succeeded) {
          return ActionOutcome(executed = true, message = "$upper -> ${if (enabled) "ON" else "OFF"} (Shizuku)")
        }
      }
    }
    val settingsAction =
      when (upper) {
        "WIFI" -> Settings.ACTION_WIFI_SETTINGS
        "MOBILE_DATA", "DATA" -> Settings.ACTION_DATA_ROAMING_SETTINGS
        "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
        "LOCATION" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
        "DARK_MODE" -> Settings.ACTION_DISPLAY_SETTINGS
        else -> Settings.ACTION_SETTINGS
      }
    return runCatching {
      context.startActivity(Intent(settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      ActionOutcome(
        executed = false,
        partialWarning = true,
        message = "Opened $upper settings (grant Shizuku for silent toggling)",
      )
    }.getOrElse {
      ActionOutcome(executed = false, partialWarning = true, message = "Toggle $upper failed: ${it.message}")
    }
  }
}
