package com.example.engine

import java.util.UUID

data class PulseScriptError(
  val lineNumber: Int, // 1-based
  val message: String,
)

sealed interface PulseScriptParseResult {
  data class Success(val steps: List<RecordedStep>) : PulseScriptParseResult

  data class Failure(val errors: List<PulseScriptError>) : PulseScriptParseResult
}

/**
 * Bidirectional serializer/parser between [RecordedStep] lists and readable PulseScript DSL.
 * Secret field values are NEVER serialized into script text.
 */
object RecorderPulseScriptCodec {

  fun serializeToPulseScript(steps: List<RecordedStep>): String {
    if (steps.isEmpty()) {
      return "// PulseScript Automation Flow\n// Add steps in Steps view or write commands here"
    }
    val lines = mutableListOf<String>()
    lines += "// PulseScript Automation Flow (${steps.size} steps)"
    steps.forEachIndexed { idx, step ->
      val parts = mutableListOf<String>()
      val isSecret = step.isSecret || step.resolvedFieldType.isSecret

      when (step.kind) {
        RecordedStepKind.APP_SWITCH -> {
          val pkg = step.packageName.ifBlank { step.params["packageName"].orEmpty() }.ifBlank { step.label }
          parts += "open ${quote(pkg)}"
        }
        RecordedStepKind.CLICK_TEXT -> {
          val targetText = step.params["targetText"].orEmpty()
          when {
            step.viewId.isNotBlank() -> parts += "click id=${quoteIfNeeded(step.viewId)}"
            targetText.isNotBlank() -> parts += "click ${quote(targetText)}"
            step.hint.isNotBlank() -> parts += "click hint=${quote(step.hint)}"
            else -> parts += "click ${quote(step.label)}"
          }
        }
        RecordedStepKind.TAP -> {
          val x = step.params["x"] ?: "540"
          val y = step.params["y"] ?: "1100"
          parts += "tap ($x, $y)"
          if (step.viewId.isNotBlank()) parts += "id=${quoteIfNeeded(step.viewId)}"
        }
        RecordedStepKind.LONG_PRESS -> {
          val targetText = step.params["targetText"].orEmpty()
          when {
            step.viewId.isNotBlank() -> parts += "longpress id=${quoteIfNeeded(step.viewId)}"
            targetText.isNotBlank() -> parts += "longpress ${quote(targetText)}"
            else -> {
              val x = step.params["x"] ?: "540"
              val y = step.params["y"] ?: "1100"
              parts += "longpress ($x, $y)"
            }
          }
        }
        RecordedStepKind.SWIPE -> {
          val sx = step.params["startX"] ?: "540"
          val sy = step.params["startY"] ?: "1450"
          val ex = step.params["endX"] ?: "540"
          val ey = step.params["endY"] ?: "650"
          val dur = step.params["durationMs"] ?: "320"
          parts += "swipe ($sx,$sy) -> ($ex,$ey) ${dur}ms"
        }
        RecordedStepKind.INPUT_TEXT -> {
          parts += "input"
          parts += "type=${step.resolvedFieldType.key}"
          if (step.columnMapping.isNotBlank()) {
            parts += "col=${quoteIfNeeded(step.columnMapping)}"
          }
          if (step.customFieldName.isNotBlank()) {
            parts += "name=${quote(step.customFieldName)}"
          }
          if (step.viewId.isNotBlank()) {
            parts += "id=${quoteIfNeeded(step.viewId)}"
          } else if (step.hint.isNotBlank()) {
            parts += "hint=${quote(step.hint)}"
          }
          val columnLooksSecret =
            step.columnMapping.isNotBlank() && SecretVault.isSecretLabel(step.columnMapping)
          val customLooksSecret =
            step.customFieldName.isNotBlank() && SecretVault.isSecretLabel(step.customFieldName)
          if (isSecret || columnLooksSecret || customLooksSecret || SecretVault.isEncrypted(step.fixedValue)) {
            parts += "secret"
          } else if (step.fixedValue.isNotBlank()) {
            parts += "fixed=${quote(step.fixedValue)}"
          }
        }
        RecordedStepKind.WAIT_FOR_ELEMENT -> {
          when {
            step.viewId.isNotBlank() -> parts += "wait id=${quoteIfNeeded(step.viewId)}"
            step.waitText.isNotBlank() -> parts += "wait ${quote(step.waitText)}"
            step.hint.isNotBlank() -> parts += "wait hint=${quote(step.hint)}"
            else -> parts += "wait ${quote(step.params["targetText"].orEmpty().ifBlank { "Element" })}"
          }
        }
        RecordedStepKind.FIXED_DELAY -> {
          parts += "delay ${step.fixedDelayMs}ms"
        }
        RecordedStepKind.PAUSE_FOR_USER -> {
          parts += "pause ${quote(step.pauseMessage)}"
          if (step.pauseTimeoutMs > 0L) {
            val sec = step.pauseTimeoutMs / 1000L
            parts += if (step.pauseTimeoutMs % 1000L == 0L) "timeout=${sec}s" else "timeout=${step.pauseTimeoutMs}ms"
            if (step.pauseOnTimeout.equals("SKIP", ignoreCase = true)) {
              parts += "ontimeout=skip"
            }
          }
        }
        RecordedStepKind.SYSTEM_ACTION -> {
          val sysName = step.systemActionType.ifBlank { step.params["systemActionType"].orEmpty() }.ifBlank { "HAPTIC_VIBRATE" }
          parts += "system $sysName"
        }
        RecordedStepKind.CLEAR_APP_DATA -> {
          val pkg = step.clearAppDataPackage.ifBlank { step.packageName }.ifBlank { step.params["packageName"].orEmpty() }
          parts += "clearappdata ${quote(pkg)}"
        }
        RecordedStepKind.IF_EXISTS_CLICK -> {
          val targetText = step.waitText.ifBlank { step.params["targetText"].orEmpty() }
          when {
            step.viewId.isNotBlank() -> parts += "ifexistsclick id=${quoteIfNeeded(step.viewId)}"
            targetText.isNotBlank() -> parts += "ifexistsclick ${quote(targetText)}"
            step.hint.isNotBlank() -> parts += "ifexistsclick hint=${quote(step.hint)}"
            else -> parts += "ifexistsclick ${quote(step.label)}"
          }
        }
        RecordedStepKind.AIRPLANE_MODE -> {
          parts += "airplanemode ${if (step.airplaneModeEnabled) "on" else "off"}"
        }
        RecordedStepKind.WAIT_FOR_NETWORK -> {
          val sec = step.timeoutMs / 1000L
          parts += "waitfornetwork ${if (step.timeoutMs % 1000L == 0L) "${sec}s" else "${step.timeoutMs}ms"}"
        }
        RecordedStepKind.WAIT_FOR_OTP -> {
          parts += "waitforotp"
          if (step.otpPackageFilter.isNotBlank()) parts += "pkg=${quote(step.otpPackageFilter)}"
          if (step.otpRegex.isNotBlank() && step.otpRegex != OtpExtractor.DEFAULT_OTP_REGEX) {
            parts += "regex=${quote(step.otpRegex)}"
          }
          if (step.viewId.isNotBlank()) parts += "id=${quoteIfNeeded(step.viewId)}"
          if (step.hint.isNotBlank()) parts += "hint=${quote(step.hint)}"
          // Never serialize OTP values!
        }
      }

      if (step.timeoutMs != RecordedStep.DEFAULT_STEP_TIMEOUT_MS &&
          step.kind != RecordedStepKind.FIXED_DELAY &&
          step.kind != RecordedStepKind.PAUSE_FOR_USER &&
          step.kind != RecordedStepKind.WAIT_FOR_NETWORK
      ) {
        val sec = step.timeoutMs / 1000L
        parts += if (step.timeoutMs % 1000L == 0L) "timeout=${sec}s" else "timeout=${step.timeoutMs}ms"
      }
      when (step.resolvedOnFail) {
        StepOnFail.STOP -> Unit
        StepOnFail.SKIP -> parts += "onfail=skip"
        StepOnFail.RETRY -> parts += "onfail=retry(${step.onFailRetryCount})"
        StepOnFail.JUMP ->
          parts += "onfail=jump(${(step.onFailJumpStepIndex + 1).coerceAtLeast(1)})"
      }
      if (!step.enabled) {
        parts += "disabled"
      }
      lines += parts.joinToString(" ")
      // Preserve step index marker strictly as comment only? No — keep it super clean & readable!
      @Suppress("UNUSED_EXPRESSION")
      idx
    }
    return lines.joinToString("\n")
  }

  fun parseFromPulseScript(
    source: String,
    existingSteps: List<RecordedStep> = emptyList(),
  ): PulseScriptParseResult {
    val errors = mutableListOf<PulseScriptError>()
    val parsedSteps = mutableListOf<RecordedStep>()
    val rawLines = source.replace("\r\n", "\n").split('\n')

    var commandIndex = 0
    rawLines.forEachIndexed { zeroIdx, rawLine ->
      val lineNo = zeroIdx + 1
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.startsWith("#")) {
        return@forEachIndexed
      }

      val tokens = tokenize(trimmed)
      if (tokens == null) {
        errors += PulseScriptError(lineNo, "Unclosed quote in command")
        return@forEachIndexed
      }
      if (tokens.isEmpty()) return@forEachIndexed

      val verb = tokens.first().lowercase()
      val baseTemplate = existingSteps.getOrNull(commandIndex)
      val rest = tokens.drop(1)

      val stepResult = parseCommandLine(lineNo, verb, rest, baseTemplate)
      if (stepResult.error != null) {
        errors += PulseScriptError(lineNo, stepResult.error)
      } else if (stepResult.step != null) {
        parsedSteps += stepResult.step
      }
      commandIndex++
    }

    return if (errors.isNotEmpty()) {
      PulseScriptParseResult.Failure(errors)
    } else {
      PulseScriptParseResult.Success(parsedSteps)
    }
  }

  private data class LineParseOutcome(val step: RecordedStep? = null, val error: String? = null)

  private fun parseCommandLine(
    lineNo: Int,
    verb: String,
    args: List<String>,
    existing: RecordedStep?,
  ): LineParseOutcome {
    var timeoutMs = RecordedStep.DEFAULT_STEP_TIMEOUT_MS
    var onFail = StepOnFail.STOP
    var retryCount = 2
    var jumpIndex = -1
    var enabled = true
    var viewId = ""
    var hint = ""
    var col = ""
    var customName = ""
    var fixedValue = ""
    var fieldType = FieldType.UNKNOWN
    var isSecretFlag = false
    var hasExplicitTimeout = false
    var pkgFilter = ""
    var otpRegex = OtpExtractor.DEFAULT_OTP_REGEX
    var pauseOnTimeout = "STOP"
    val positional = mutableListOf<String>()

    var i = 0
    while (i < args.size) {
      val tok = args[i]
      val lower = tok.lowercase()
      when {
        lower == "disabled" -> enabled = false
        lower == "secret" -> isSecretFlag = true
        lower == "->" -> Unit
        lower.startsWith("timeout=") -> {
          val rawVal = tok.substringAfter('=')
          val parsed = parseDurationMs(rawVal)
          if (parsed == null) return LineParseOutcome(error = "Invalid timeout '$rawVal' (use e.g. 8s or 5000ms)")
          timeoutMs = parsed.coerceIn(500L, 600_000L)
          hasExplicitTimeout = true
        }
        lower.startsWith("ontimeout=") -> {
          val rawVal = tok.substringAfter('=').lowercase()
          when (rawVal) {
            "stop" -> pauseOnTimeout = "STOP"
            "skip" -> pauseOnTimeout = "SKIP"
            else -> return LineParseOutcome(error = "Invalid ontimeout '$rawVal' (use ontimeout=stop or ontimeout=skip)")
          }
        }
        lower.startsWith("pkg=") -> pkgFilter = unquote(tok.substringAfter('='))
        lower.startsWith("regex=") -> otpRegex = unquote(tok.substringAfter('='))
        lower.startsWith("onfail=") -> {
          val spec = tok.substringAfter('=').lowercase()
          when {
            spec == "stop" -> onFail = StepOnFail.STOP
            spec == "skip" -> onFail = StepOnFail.SKIP
            spec.startsWith("retry") -> {
              onFail = StepOnFail.RETRY
              val num = spec.substringAfter('(', "").substringBefore(')').toIntOrNull()
              retryCount = (num ?: 2).coerceIn(1, 10)
            }
            spec.startsWith("jump") -> {
              onFail = StepOnFail.JUMP
              val target1Based = spec.substringAfter('(', "").substringBefore(')').toIntOrNull()
              if (target1Based == null || target1Based < 1) {
                return LineParseOutcome(error = "Invalid jump target '$spec' (use onfail=jump(2))")
              }
              jumpIndex = target1Based - 1
            }
            else -> return LineParseOutcome(error = "Unknown onfail policy '$spec' (stop, skip, retry(N), jump(N))")
          }
        }
        lower.startsWith("id=") -> viewId = unquote(tok.substringAfter('='))
        lower.startsWith("hint=") -> hint = unquote(tok.substringAfter('='))
        lower.startsWith("col=") -> col = unquote(tok.substringAfter('='))
        lower.startsWith("name=") -> customName = unquote(tok.substringAfter('='))
        lower.startsWith("fixed=") -> fixedValue = unquote(tok.substringAfter('='))
        lower.startsWith("type=") -> {
          val key = unquote(tok.substringAfter('='))
          val ft = FieldType.fromKey(key)
          if (ft == FieldType.UNKNOWN && !key.equals("unknown", ignoreCase = true)) {
            return LineParseOutcome(error = "Unknown field type '$key'")
          }
          fieldType = ft
        }
        else -> positional += unquote(tok)
      }
      i++
    }

    val keepBase =
      existing != null &&
        ((verb == "open" && existing.kind == RecordedStepKind.APP_SWITCH) ||
          (verb == "click" && existing.kind == RecordedStepKind.CLICK_TEXT) ||
          (verb == "tap" && existing.kind == RecordedStepKind.TAP) ||
          (verb == "longpress" && existing.kind == RecordedStepKind.LONG_PRESS) ||
          (verb == "swipe" && existing.kind == RecordedStepKind.SWIPE) ||
          (verb == "input" && existing.kind == RecordedStepKind.INPUT_TEXT) ||
          (verb == "wait" && existing.kind == RecordedStepKind.WAIT_FOR_ELEMENT) ||
          (verb == "delay" && existing.kind == RecordedStepKind.FIXED_DELAY) ||
          (verb == "pause" && existing.kind == RecordedStepKind.PAUSE_FOR_USER) ||
          (verb == "system" && existing.kind == RecordedStepKind.SYSTEM_ACTION) ||
          (verb == "clearappdata" && existing.kind == RecordedStepKind.CLEAR_APP_DATA) ||
          (verb == "ifexistsclick" && existing.kind == RecordedStepKind.IF_EXISTS_CLICK) ||
          (verb == "airplanemode" && existing.kind == RecordedStepKind.AIRPLANE_MODE) ||
          (verb == "waitfornetwork" && existing.kind == RecordedStepKind.WAIT_FOR_NETWORK) ||
          (verb == "waitforotp" && existing.kind == RecordedStepKind.WAIT_FOR_OTP))

    val baseId = if (keepBase) existing!!.id else UUID.randomUUID().toString()
    val baseParams = if (keepBase) existing!!.params.toMutableMap() else mutableMapOf()
    val isSecret = isSecretFlag || fieldType.isSecret || (keepBase && existing!!.isSecret && verb == "input")

    val step =
      when (verb) {
        "open" -> {
          val pkg = positional.firstOrNull().orEmpty().trim()
          if (pkg.isBlank()) return LineParseOutcome(error = "open requires a package name, e.g. open \"com.android.settings\"")
          baseParams["packageName"] = pkg
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.APP_SWITCH,
            label = "Open ${pkg.substringAfterLast('.')}",
            summary = "Package: $pkg",
            packageName = pkg,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "click" -> {
          val targetText = positional.firstOrNull().orEmpty()
          if (viewId.isBlank() && targetText.isBlank() && hint.isBlank()) {
            return LineParseOutcome(error = "click requires text, id=..., or hint=...")
          }
          if (targetText.isNotBlank()) baseParams["targetText"] = targetText
          if (viewId.isNotBlank()) baseParams["viewId"] = viewId
          if (hint.isNotBlank()) baseParams["hint"] = hint
          val label =
            when {
              targetText.isNotBlank() -> "Click '${targetText.take(24)}'"
              viewId.isNotBlank() -> "Click ${viewId.substringAfterLast('/')}"
              else -> "Click '$hint'"
            }
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.CLICK_TEXT,
            label = label,
            summary = viewId.ifBlank { targetText.ifBlank { hint } },
            viewId = viewId.ifBlank { if (keepBase) existing!!.viewId else "" },
            hint = hint.ifBlank { if (keepBase) existing!!.hint else "" },
            contentDescription = if (keepBase) existing!!.contentDescription else "",
            className = if (keepBase) existing!!.className else "",
            editableIndex = if (keepBase) existing!!.editableIndex else -1,
            boundsHint = if (keepBase) existing!!.boundsHint else "",
            packageName = if (keepBase) existing!!.packageName else "",
            verified = if (keepBase) existing!!.verified else true,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "tap" -> {
          val coords = parsePoint(positional.joinToString(" "))
            ?: return LineParseOutcome(error = "tap requires coordinates like: tap (540, 1200)")
          baseParams["x"] = coords.first.toString()
          baseParams["y"] = coords.second.toString()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.TAP,
            label = "Tap (${coords.first}, ${coords.second})",
            summary = "Tap at coordinates",
            viewId = viewId,
            boundsHint = if (keepBase) existing!!.boundsHint else "",
            packageName = if (keepBase) existing!!.packageName else "",
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "longpress" -> {
          val targetText = positional.firstOrNull().orEmpty()
          val coords = parsePoint(targetText)
          if (coords != null) {
            baseParams["x"] = coords.first.toString()
            baseParams["y"] = coords.second.toString()
          } else if (targetText.isNotBlank()) {
            baseParams["targetText"] = targetText
          } else if (viewId.isBlank()) {
            return LineParseOutcome(error = "longpress requires text, id=..., or (x, y)")
          }
          val label =
            when {
              coords != null -> "Long press (${coords.first}, ${coords.second})"
              targetText.isNotBlank() -> "Long press '${targetText.take(20)}'"
              else -> "Long press ${viewId.substringAfterLast('/')}"
            }
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.LONG_PRESS,
            label = label,
            summary = viewId.ifBlank { targetText },
            viewId = viewId,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "swipe" -> {
          val joined = positional.joinToString(" ")
          val pointMatches = Regex("\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)").findAll(joined).toList()
          if (pointMatches.size < 2) {
            return LineParseOutcome(error = "swipe requires two points like: swipe (540,1450) -> (540,650) 320ms")
          }
          val sx = pointMatches[0].groupValues[1]
          val sy = pointMatches[0].groupValues[2]
          val ex = pointMatches[1].groupValues[1]
          val ey = pointMatches[1].groupValues[2]
          val durToken = positional.firstOrNull { it.lowercase().endsWith("ms") || it.lowercase().endsWith("s") }
          val durMs = durToken?.let { parseDurationMs(it) } ?: 320L
          baseParams["startX"] = sx
          baseParams["startY"] = sy
          baseParams["endX"] = ex
          baseParams["endY"] = ey
          baseParams["durationMs"] = durMs.toString()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.SWIPE,
            label = "Swipe ($sx,$sy) → ($ex,$ey)",
            summary = "Duration: ${durMs}ms",
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "input" -> {
          val label =
            when {
              isSecret -> "${if (fieldType != FieldType.UNKNOWN) fieldType.label else "Secret"} field"
              fieldType == FieldType.CUSTOM && customName.isNotBlank() -> "Type $customName"
              fieldType != FieldType.UNKNOWN -> "Type ${fieldType.label}"
              col.isNotBlank() -> "Type [$col]"
              else -> "Input field"
            }
          baseParams["fieldType"] = fieldType.key
          if (isSecret) {
            baseParams.remove("text")
            baseParams.remove("fixedValue")
            baseParams["isSecret"] = "true"
          } else if (fixedValue.isNotBlank()) {
            baseParams["fixedValue"] = fixedValue
          }
          if (col.isNotBlank()) baseParams["columnMapping"] = col
          if (viewId.isNotBlank()) baseParams["viewId"] = viewId
          if (hint.isNotBlank()) baseParams["hint"] = hint
          if (customName.isNotBlank()) baseParams["customFieldName"] = customName
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.INPUT_TEXT,
            label = label,
            summary = if (col.isNotBlank()) "Column: $col" else "Profile: ${fieldType.label}",
            fieldType = fieldType.key,
            customFieldName = customName,
            columnMapping = col,
            fixedValue = if (isSecret) "" else fixedValue,
            isSecret = isSecret,
            viewId = viewId.ifBlank { if (keepBase) existing!!.viewId else "" },
            hint = hint.ifBlank { if (keepBase) existing!!.hint else "" },
            contentDescription = if (keepBase) existing!!.contentDescription else "",
            className = if (keepBase) existing!!.className else "",
            editableIndex = if (keepBase) existing!!.editableIndex else -1,
            boundsHint = if (keepBase) existing!!.boundsHint else "",
            packageName = if (keepBase) existing!!.packageName else "",
            verified = if (keepBase) existing!!.verified else true,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "wait" -> {
          val waitTxt = positional.firstOrNull().orEmpty()
          if (viewId.isBlank() && waitTxt.isBlank() && hint.isBlank()) {
            return LineParseOutcome(error = "wait requires text, id=..., or hint=...")
          }
          if (waitTxt.isNotBlank()) baseParams["targetText"] = waitTxt
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.WAIT_FOR_ELEMENT,
            label = "Wait for ${waitTxt.ifBlank { viewId.substringAfterLast('/').ifBlank { hint } }}",
            summary = "Timeout ${timeoutMs / 1000}s",
            viewId = viewId,
            hint = hint,
            waitText = waitTxt,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "delay" -> {
          val raw = positional.firstOrNull()
            ?: return LineParseOutcome(error = "delay requires a duration like: delay 1500ms or delay 2s")
          val ms = parseDurationMs(raw)
            ?: return LineParseOutcome(error = "Invalid delay duration '$raw'")
          val safeMs = ms.coerceIn(50L, 120_000L)
          baseParams["delayMs"] = safeMs.toString()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.FIXED_DELAY,
            label = "Delay ${safeMs}ms",
            summary = "Fixed pause",
            fixedDelayMs = safeMs,
            params = baseParams,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "pause" -> {
          val msg = positional.firstOrNull().orEmpty().ifBlank { "Complete captcha/OTP, then tap Continue" }
          val pTimeout = if (hasExplicitTimeout) timeoutMs else 0L
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.PAUSE_FOR_USER,
            label = "Pause for User",
            summary = msg,
            pauseMessage = msg,
            pauseTimeoutMs = pTimeout,
            pauseOnTimeout = pauseOnTimeout,
            params = baseParams,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "clearappdata" -> {
          val pkg = positional.firstOrNull().orEmpty().trim()
          if (pkg.isBlank()) {
            return LineParseOutcome(error = "clearappdata requires a package name, e.g. clearappdata \"com.example.app\"")
          }
          if (!ShizukuBridge.isValidPackageName(pkg)) {
            return LineParseOutcome(error = "Invalid package name '$pkg'")
          }
          baseParams["packageName"] = pkg
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.CLEAR_APP_DATA,
            label = "Clear ${pkg.substringAfterLast('.')}",
            summary = pkg,
            clearAppDataPackage = pkg,
            packageName = pkg,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "ifexistsclick" -> {
          val targetText = positional.firstOrNull().orEmpty()
          if (viewId.isBlank() && targetText.isBlank() && hint.isBlank()) {
            return LineParseOutcome(error = "ifexistsclick requires text, id=..., or hint=...")
          }
          if (targetText.isNotBlank()) baseParams["targetText"] = targetText
          if (viewId.isNotBlank()) baseParams["viewId"] = viewId
          if (hint.isNotBlank()) baseParams["hint"] = hint
          val effectiveTimeout = if (hasExplicitTimeout) timeoutMs else 4_000L
          val lbl =
            when {
              targetText.isNotBlank() -> "If exists: '${targetText.take(20)}'"
              viewId.isNotBlank() -> "If exists: ${viewId.substringAfterLast('/')}"
              else -> "If exists: '$hint'"
            }
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.IF_EXISTS_CLICK,
            label = lbl,
            summary = viewId.ifBlank { targetText.ifBlank { hint } },
            viewId = viewId,
            hint = hint,
            waitText = targetText,
            params = baseParams,
            timeoutMs = effectiveTimeout,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "airplanemode" -> {
          val state = positional.firstOrNull().orEmpty().lowercase()
          val turnOn =
            when (state) {
              "on", "enable", "enabled", "true" -> true
              "off", "disable", "disabled", "false" -> false
              else -> return LineParseOutcome(error = "airplanemode requires 'on' or 'off', e.g. airplanemode on")
            }
          baseParams["airplaneModeEnabled"] = turnOn.toString()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.AIRPLANE_MODE,
            label = "Airplane Mode ${if (turnOn) "ON" else "OFF"}",
            summary = if (turnOn) "Turn airplane mode ON" else "Turn airplane mode OFF",
            airplaneModeEnabled = turnOn,
            params = baseParams,
            timeoutMs = timeoutMs,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "waitfornetwork" -> {
          val durRaw = positional.firstOrNull()
          val ms =
            when {
              hasExplicitTimeout -> timeoutMs
              durRaw != null -> parseDurationMs(durRaw)
                ?: return LineParseOutcome(error = "Invalid duration '$durRaw' (use e.g. waitfornetwork 15s)")
              else -> 15_000L
            }.coerceIn(1_000L, 120_000L)
          baseParams["delayMs"] = ms.toString()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.WAIT_FOR_NETWORK,
            label = "Wait for Network (${ms / 1000L}s)",
            summary = "Up to ${ms / 1000L}s",
            params = baseParams,
            timeoutMs = ms,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "waitforotp" -> {
          val effectiveTimeout = if (hasExplicitTimeout) timeoutMs else 60_000L
          baseParams["otpPackageFilter"] = pkgFilter
          baseParams["otpRegex"] = otpRegex
          baseParams["isSecret"] = "true"
          baseParams.remove("text")
          baseParams.remove("fixedValue")
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.WAIT_FOR_OTP,
            label = "Wait for OTP",
            summary = if (pkgFilter.isNotBlank()) "From $pkgFilter" else "From any notification",
            viewId = viewId,
            hint = hint,
            otpPackageFilter = pkgFilter,
            otpRegex = otpRegex,
            isSecret = true,
            fieldType = FieldType.OTP.key,
            params = baseParams,
            timeoutMs = effectiveTimeout,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        "system" -> {
          val actionName = positional.firstOrNull().orEmpty().trim()
          if (actionName.isBlank()) {
            return LineParseOutcome(error = "system requires an action type, e.g. system PRESS_ENTER")
          }
          baseParams["systemActionType"] = actionName.uppercase()
          RecordedStep(
            id = baseId,
            kind = RecordedStepKind.SYSTEM_ACTION,
            label = "System: ${actionName.uppercase()}",
            summary = actionName.uppercase(),
            systemActionType = actionName.uppercase(),
            params = baseParams,
            onFail = onFail.name,
            onFailRetryCount = retryCount,
            onFailJumpStepIndex = jumpIndex,
            enabled = enabled,
          )
        }
        else -> {
          return LineParseOutcome(
            error = "Unknown command '$verb' (use open, click, ifexistsclick, tap, longpress, swipe, input, wait, waitfornetwork, waitforotp, delay, pause, clearappdata, airplanemode, system)"
          )
        }
      }
    return LineParseOutcome(step = step)
  }

  private fun tokenize(line: String): List<String>? {
    val tokens = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val ch = line[i]
      when {
        inQuotes -> {
          if (ch == '\\' && i + 1 < line.length) {
            current.append(line[i + 1])
            i++
          } else if (ch == '"') {
            inQuotes = false
            current.append('"')
          } else {
            current.append(ch)
          }
        }
        ch == '"' -> {
          inQuotes = true
          current.append('"')
        }
        ch.isWhitespace() -> {
          if (current.isNotEmpty()) {
            tokens += current.toString()
            current.setLength(0)
          }
        }
        else -> current.append(ch)
      }
      i++
    }
    if (inQuotes) return null
    if (current.isNotEmpty()) tokens += current.toString()
    return tokens
  }

  private fun quote(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

  private fun quoteIfNeeded(value: String): String =
    if (value.any { it.isWhitespace() || it == '"' }) quote(value) else value

  private fun unquote(value: String): String {
    val t = value.trim()
    return if (t.length >= 2 && t.startsWith('"') && t.endsWith('"')) {
      t.substring(1, t.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
    } else t
  }

  private fun parseDurationMs(raw: String): Long? {
    val clean = raw.trim().lowercase()
    return when {
      clean.endsWith("ms") -> clean.removeSuffix("ms").toLongOrNull()
      clean.endsWith("s") -> clean.removeSuffix("s").toDoubleOrNull()?.let { (it * 1000.0).toLong() }
      else -> clean.toLongOrNull()
    }
  }

  private fun parsePoint(raw: String): Pair<Int, Int>? {
    val match = Regex("\\(?\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)?").find(raw) ?: return null
    val x = match.groupValues[1].toIntOrNull() ?: return null
    val y = match.groupValues[2].toIntOrNull() ?: return null
    return x to y
  }
}
